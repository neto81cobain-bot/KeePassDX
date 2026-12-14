package com.kunzisoft.keepass.pcbridge

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.kunzisoft.keepass.database.ContextualDatabase
import com.kunzisoft.keepass.database.element.Entry
import com.kunzisoft.keepass.database.element.Group
import com.kunzisoft.keepass.database.element.node.NodeHandler
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.security.SecureRandom
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * QuackGuard PC: ponte pela rede local (Wi-Fi) entre o celular e a extensao do Chrome.
 *
 * - Vem no build debug (o unico app do QuackGuard); o build release nao tem permissao de internet.
 * - Tudo vai criptografado (AES-256-GCM, chave derivada do codigo de pareamento via HKDF).
 * - Cada preenchimento exige biometria no celular e envia UMA senha, nunca a lista.
 * - O servidor so liga quando voce pede e desliga sozinho em 5 minutos.
 */
object PcBridge {

    private const val PREFS = "quackguard_pc"
    private const val KEY_SECRET = "secret"
    private const val PORT = 47213
    private const val SESSION_MS = 5 * 60 * 1000L
    private const val INFO = "quackguard-pc-v1"
    private const val B32 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    private val random = SecureRandom()
    private val handler = Handler(Looper.getMainLooper())
    private var server: ServerSocket? = null
    private var stopRunnable: Runnable? = null
    private val seenNonces = LinkedHashSet<String>()
    private val busy = AtomicBoolean(false)

    @Volatile private var failures = 0
    @Volatile private var activity: FragmentActivity? = null
    @Volatile private var database: ContextualDatabase? = null

    // ------------------------------------------------------------ tela do celular

    fun show(activity: FragmentActivity, database: ContextualDatabase) {
        this.activity = activity
        this.database = database
        failures = 0
        val port = startServer()
        if (port == null) {
            Toast.makeText(activity, "Não consegui ligar o servidor.", Toast.LENGTH_LONG).show()
            return
        }
        scheduleStop()
        showInfo(activity, port)
    }

    private fun showInfo(activity: FragmentActivity, port: Int) {
        val ip = localIp()
        val code = base32(getSecret(activity, false))
        val message = if (ip == null) {
            "Sem Wi-Fi. Conecte o celular na mesma rede do PC."
        } else {
            "Na extensão QuackGuard do Chrome, digite uma vez:\n\n" +
                    "Endereço:\n$ip:$port\n\nCódigo:\n$code\n\n" +
                    "Cada preenchimento pede sua digital. Desliga sozinho em 5 minutos."
        }
        AlertDialog.Builder(activity)
            .setTitle("Conectar ao PC")
            .setMessage(message)
            .setPositiveButton("Fechar", null)
            .setNeutralButton("Novo código") { _, _ ->
                getSecret(activity, true)
                showInfo(activity, port)
            }
            .setNegativeButton("Parar") { _, _ ->
                stopServer()
                Toast.makeText(activity, "Servidor desligado.", Toast.LENGTH_SHORT).show()
            }
            .show()
    }

    private fun scheduleStop() {
        stopRunnable?.let { handler.removeCallbacks(it) }
        val r = Runnable { stopServer() }
        stopRunnable = r
        handler.postDelayed(r, SESSION_MS)
    }

    private fun stopServer() {
        try { server?.close() } catch (e: Exception) { }
        server = null
        activity = null
        database = null
        stopRunnable?.let { handler.removeCallbacks(it) }
        stopRunnable = null
        busy.set(false)
    }

    private fun localIp(): String? = try {
        NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { it.inetAddresses.toList() }
            .filterIsInstance<Inet4Address>()
            .firstOrNull { it.isSiteLocalAddress }
            ?.hostAddress
    } catch (e: Exception) {
        null
    }

    // ------------------------------------------------------------ segredo e criptografia

    private fun getSecret(context: Context, renew: Boolean): ByteArray {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val stored = prefs.getString(KEY_SECRET, null)
        if (!renew && stored != null) return Base64.decode(stored, Base64.NO_WRAP)
        val secret = ByteArray(16).also { random.nextBytes(it) }
        prefs.edit().putString(KEY_SECRET, Base64.encodeToString(secret, Base64.NO_WRAP)).apply()
        return secret
    }

    private fun base32(bytes: ByteArray): String {
        val sb = StringBuilder()
        var buffer = 0
        var bits = 0
        for (b in bytes) {
            buffer = (buffer shl 8) or (b.toInt() and 0xFF)
            bits += 8
            while (bits >= 5) {
                sb.append(B32[(buffer shr (bits - 5)) and 31])
                bits -= 5
            }
            buffer = buffer and ((1 shl bits) - 1)
        }
        if (bits > 0) sb.append(B32[(buffer shl (5 - bits)) and 31])
        return sb.toString().chunked(4).joinToString("-")
    }

    /** HKDF-SHA256 (sal zerado) -> chave AES-256. A extensao deriva igual com WebCrypto. */
    private fun deriveKey(secret: ByteArray): SecretKeySpec {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(ByteArray(32), "HmacSHA256"))
        val prk = mac.doFinal(secret)
        mac.init(SecretKeySpec(prk, "HmacSHA256"))
        mac.update(INFO.toByteArray(Charsets.UTF_8))
        mac.update(byteArrayOf(1))
        return SecretKeySpec(mac.doFinal(), "AES")
    }

    private fun encrypt(key: SecretKeySpec, plain: String, aad: String): String {
        val iv = ByteArray(12).also { random.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        cipher.updateAAD(aad.toByteArray(Charsets.UTF_8))
        val ct = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(iv + ct, Base64.NO_WRAP)
    }

    private fun decrypt(key: SecretKeySpec, b64: String, aad: String): String {
        val all = Base64.decode(b64, Base64.NO_WRAP)
        require(all.size > 28)
        val iv = all.copyOfRange(0, 12)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        cipher.updateAAD(aad.toByteArray(Charsets.UTF_8))
        return String(cipher.doFinal(all, 12, all.size - 12), Charsets.UTF_8)
    }

    // ------------------------------------------------------------ servidor HTTP minimo

    private fun startServer(): Int? {
        stopServerSocketOnly()
        val ss = try {
            ServerSocket(PORT)
        } catch (e: Exception) {
            try { ServerSocket(0) } catch (e2: Exception) { return null }
        }
        server = ss
        Thread {
            while (!ss.isClosed) {
                try {
                    val socket = ss.accept()
                    Thread { handle(socket) }.also { it.isDaemon = true }.start()
                } catch (e: Exception) {
                    break
                }
            }
        }.also { it.isDaemon = true }.start()
        return ss.localPort
    }

    private fun stopServerSocketOnly() {
        try { server?.close() } catch (e: Exception) { }
        server = null
    }

    private fun readLine(input: BufferedInputStream): String? {
        val sb = StringBuilder()
        while (sb.length < 8192) {
            val c = input.read()
            if (c < 0) return if (sb.isEmpty()) null else sb.toString()
            if (c == '\n'.code) return sb.toString().trimEnd('\r')
            sb.append(c.toChar())
        }
        return null
    }

    private fun respond(out: OutputStream, code: Int, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val head = "HTTP/1.1 $code OK\r\n" +
                "Content-Type: application/json\r\n" +
                "Content-Length: ${bytes.size}\r\n" +
                "Access-Control-Allow-Origin: *\r\n" +
                "Access-Control-Allow-Headers: content-type\r\n" +
                "Access-Control-Allow-Methods: POST, OPTIONS\r\n" +
                "Connection: close\r\n\r\n"
        out.write(head.toByteArray(Charsets.UTF_8))
        out.write(bytes)
        out.flush()
    }

    private fun handle(socket: Socket) {
        try {
            socket.soTimeout = 70000
            val input = BufferedInputStream(socket.getInputStream())
            val out = socket.getOutputStream()
            val requestLine = readLine(input) ?: return
            var length = 0
            while (true) {
                val line = readLine(input) ?: return
                if (line.isEmpty()) break
                if (line.startsWith("content-length:", ignoreCase = true)) {
                    length = line.substring(15).trim().toIntOrNull() ?: 0
                }
            }
            if (requestLine.startsWith("OPTIONS")) {
                respond(out, 204, "")
                return
            }
            if (!requestLine.startsWith("POST /v1/request") || length !in 1..4096) {
                respond(out, 400, "{}")
                return
            }
            val body = ByteArray(length)
            var read = 0
            while (read < length) {
                val n = input.read(body, read, length - read)
                if (n < 0) return
                read += n
            }
            respond(out, 200, process(String(body, Charsets.UTF_8)))
        } catch (e: Exception) {
            // conexao ruim: ignora
        } finally {
            try { socket.close() } catch (e: Exception) { }
        }
    }

    // ------------------------------------------------------------ pedido da extensao

    private fun answerJson(ok: Boolean, reason: String = "", user: String = "", pass: String = ""): String =
        JSONObject().put("ok", ok).put("reason", reason).put("user", user).put("pass", pass).toString()

    private fun registerFailure() {
        failures++
        if (failures >= 5) {
            handler.post {
                val a = activity
                stopServer()
                if (a != null) {
                    Toast.makeText(a, "Muitas tentativas inválidas. Servidor desligado.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun process(body: String): String {
        val ctx = activity ?: return "{\"e\":\"desligado\"}"
        val key = deriveKey(getSecret(ctx, false))
        val request = try {
            val d = JSONObject(body).getString("d")
            JSONObject(decrypt(key, d, "qg-req"))
        } catch (e: Exception) {
            registerFailure()
            return "{\"e\":\"invalido\"}"
        }
        val nonce = request.optString("n")
        val host = request.optString("host").lowercase()
        val age = Math.abs(System.currentTimeMillis() - request.optLong("t"))
        val fresh = age <= 30000 && nonce.length >= 8 &&
                synchronized(seenNonces) {
                    val isNew = seenNonces.add(nonce)
                    if (seenNonces.size > 200) seenNonces.remove(seenNonces.first())
                    isNew
                }
        if (!fresh || host.isEmpty()) {
            registerFailure()
            return "{\"e\":\"invalido\"}"
        }
        failures = 0

        fun reply(json: String) = JSONObject()
            .put("d", encrypt(key, json, "qg-res:$nonce")).toString()

        if (!busy.compareAndSet(false, true)) {
            return reply(answerJson(false, "O celular está atendendo outro pedido."))
        }
        val queue = LinkedBlockingQueue<String>(1)
        handler.post { askUser(host, queue) }
        val answer = queue.poll(60, TimeUnit.SECONDS)
            ?: answerJson(false, "Tempo esgotado no celular.")
        busy.set(false)
        return reply(answer)
    }

    // ------------------------------------------------------------ confirmacao no celular

    private fun hostLabel(host: String): String {
        val parts = host.removePrefix("www.").split(".")
        return if (parts.size >= 2) parts[parts.size - 2] else parts[0]
    }

    private fun findEntries(db: ContextualDatabase, host: String): List<Entry> {
        val clean = host.removePrefix("www.")
        val label = hostLabel(host)
        val found = mutableListOf<Entry>()
        db.rootGroup?.doForEachChildAndForIt(
            object : NodeHandler<Entry>() {
                override fun operate(node: Entry): Boolean {
                    val url = node.url.lowercase()
                    val title = node.getVisualTitle().lowercase()
                    if (url.contains(clean) || (label.length >= 3 && (url.contains(label) || title.contains(label)))) {
                        found.add(node)
                    }
                    return true
                }
            },
            object : NodeHandler<Group>() {
                override fun operate(node: Group): Boolean = true
            }
        )
        return found
    }

    private fun entryAnswer(entry: Entry): String {
        val chars = entry.password
        val pass = String(chars)
        java.util.Arrays.fill(chars, '\u0000')
        return answerJson(true, "", entry.username, pass)
    }

    private fun askUser(host: String, queue: LinkedBlockingQueue<String>) {
        val act = activity
        val db = database
        val denied = answerJson(false, "Negado no celular.")
        if (act == null || db == null || !db.loaded || act.isFinishing) {
            queue.offer(answerJson(false, "Cofre fechado no celular."))
            return
        }
        val matches = findEntries(db, host)
        if (matches.isEmpty()) {
            queue.offer(answerJson(false, "Nenhuma senha encontrada para $host."))
            return
        }
        fun confirm(entry: Entry) {
            authenticate(act, "Enviar login de $host ao PC?") { ok ->
                queue.offer(if (ok) entryAnswer(entry) else denied)
            }
        }
        if (matches.size == 1) {
            confirm(matches[0])
        } else {
            val titles = matches.map { it.getVisualTitle() + " (" + it.username + ")" }.toTypedArray()
            AlertDialog.Builder(act)
                .setTitle("PC pede login de $host")
                .setItems(titles) { _, i -> confirm(matches[i]) }
                .setNegativeButton("Negar") { _, _ -> queue.offer(denied) }
                .setOnCancelListener { queue.offer(denied) }
                .show()
        }
    }

    private fun authenticate(act: FragmentActivity, title: String, onResult: (Boolean) -> Unit) {
        val can = BiometricManager.from(act)
            .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)
        if (can != BiometricManager.BIOMETRIC_SUCCESS) {
            AlertDialog.Builder(act)
                .setTitle(title)
                .setMessage("Biometria indisponível neste celular. Enviar mesmo assim?")
                .setPositiveButton("Enviar") { _, _ -> onResult(true) }
                .setNegativeButton("Negar") { _, _ -> onResult(false) }
                .setOnCancelListener { onResult(false) }
                .show()
            return
        }
        val prompt = BiometricPrompt(
            act,
            ContextCompat.getMainExecutor(act),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onResult(true)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    onResult(false)
                }
            }
        )
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle("QuackGuard")
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                .setNegativeButtonText("Negar")
                .build()
        )
    }
}
