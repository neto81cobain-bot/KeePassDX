package com.kunzisoft.keepass.utils

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import com.kunzisoft.keepass.database.element.Database
import com.kunzisoft.keepass.database.element.Entry
import com.kunzisoft.keepass.database.element.EntryId
import com.kunzisoft.keepass.database.element.Group
import com.kunzisoft.keepass.database.element.node.NodeHandler
import java.security.SecureRandom

/**
 * QuackGuard: ferramentas extras (100% offline).
 */
object QuackGuardTools {

    // ---------------------------------------------------------------- Categorias

    private val CATEGORIES: List<Pair<String, List<String>>> = listOf(
        "Cripto e carteiras" to listOf("bitcoin", "btc", "binance", "coinbase", "metamask", "ledger",
            "trezor", "wallet", "carteira", "cripto", "crypto", "blockchain", "kraken", "exodus",
            "bitso", "mercado bitcoin", "ethereum", "seed", "phantom", "trust wallet"),
        "Bancos e pagamentos" to listOf("nubank", "itau", "itaú", "bradesco", "santander", "caixa",
            "banco", "banc", "inter.co", "c6", "bb.com", "sicredi", "sicoob", "mercadopago",
            "mercado pago", "picpay", "paypal", "wise", "pix", "bank", "cartao", "cartão", "neon",
            "pagbank", "pagseguro", "revolut", "xp investimentos", "btg", "investimento"),
        "Redes sociais" to listOf("instagram", "facebook", "tiktok", "twitter", "x.com", "linkedin",
            "youtube", "whatsapp", "telegram", "discord", "snapchat", "pinterest", "reddit",
            "threads", "kwai", "twitch", "tumblr", "bluesky", "fb.com"),
        "E-mail" to listOf("gmail", "outlook", "hotmail", "yahoo", "proton", "icloud", "e-mail",
            "email", "zoho", "mail"),
        "Compras e streaming" to listOf("amazon", "mercadolivre", "mercado livre", "shopee",
            "aliexpress", "netflix", "spotify", "disney", "prime video", "hbo", "max.com", "magalu",
            "americanas", "ifood", "uber", "99app", "shein", "olx", "deezer", "globoplay", "youtube premium"),
        "Viagem" to listOf("airbnb", "booking", "latam", "voegol", "azul", "decolar", "kiwi",
            "skyscanner", "hotel", "passagem", "voo", "wise", "visto"),
        "Governo e documentos" to listOf("gov.br", "receita", "inss", "detran", "cpf", "cnh",
            "esocial", "fgts", "prefeitura", "tse", "enem", "crq"),
        "Jogos" to listOf("steam", "epic", "roblox", "playstation", "psn", "xbox", "riot",
            "nintendo", "garena", "ea.com", "battle.net", "minecraft"),
        "Trabalho e desenvolvimento" to listOf("github", "gitlab", "cloudflare", "google cloud",
            "gcp", "aws", "azure", "slack", "teams", "zoom", "notion", "trello", "expo",
            "firebase", "vercel", "npm", "docker", "office", "mrn")
    )

    const val OTHERS = "Outros"

    data class Item(val entry: Entry, val title: String)

    /** Classifica cada entrada pelo titulo e site. A ordem da lista acima decide empates. */
    fun categorize(database: Database): LinkedHashMap<String, MutableList<Item>> {
        val result = LinkedHashMap<String, MutableList<Item>>()
        CATEGORIES.forEach { result[it.first] = mutableListOf() }
        result[OTHERS] = mutableListOf()

        database.rootGroup?.doForEachChildAndForIt(
            object : NodeHandler<Entry>() {
                override fun operate(node: Entry): Boolean {
                    val title = node.getVisualTitle()
                    val category = categoryOf(title + " " + node.url)
                    result.getValue(category).add(Item(node, title))
                    return true
                }
            },
            object : NodeHandler<Group>() {
                override fun operate(node: Group): Boolean = true
            }
        )
        return result
    }

    /** Cor do ponto de cada categoria (tela Categorias e avatares do formulario). */
    fun categoryColor(category: String): Int = Color.parseColor(
        when (category) {
            "Redes sociais" -> "#8B7CF6"
            "Bancos e pagamentos" -> "#C084FC"
            "Cripto e carteiras" -> "#F5B83D"
            "Trabalho e desenvolvimento" -> "#3DDC97"
            "Compras e streaming" -> "#FF6B8B"
            "E-mail" -> "#60A5FA"
            "Viagem" -> "#2DD4BF"
            "Governo e documentos" -> "#FB923C"
            "Jogos" -> "#A3E635"
            else -> "#8A93A6"
        }
    )

    /** Porcentagem de senhas fortes (nem vazias nem fracas) de uma lista de entradas. */
    fun strongPercent(items: List<Item>): Int {
        if (items.isEmpty()) return 0
        val strong = items.count { item ->
            val password = item.entry.password
            val ok = password.isNotEmpty() && !PasswordHealth.isWeak(password)
            java.util.Arrays.fill(password, '\u0000')
            ok
        }
        return 100 * strong / items.size
    }

    /** Mostra as categorias e, ao tocar numa, a lista de entradas dela. */
    fun showCategories(activity: Activity, database: Database, openEntry: (Entry) -> Unit) {
        val map = categorize(database)
        val names = map.filter { it.value.isNotEmpty() }.keys.toList()
        if (names.isEmpty()) {
            Toast.makeText(activity, "O cofre ainda está vazio.", Toast.LENGTH_SHORT).show()
            return
        }
        val labels = names.map { "$it  (${map.getValue(it).size})" }.toTypedArray()
        AlertDialog.Builder(activity)
            .setTitle("Categorias")
            .setItems(labels) { _, which ->
                val items = map.getValue(names[which]).sortedBy { it.title.lowercase() }
                AlertDialog.Builder(activity)
                    .setTitle(names[which])
                    .setItems(items.map { it.title }.toTypedArray()) { _, i ->
                        openEntry(items[i].entry)
                    }
                    .setNegativeButton(android.R.string.cancel, null)
                    .show()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }


    /** Plano para "Organizar em pastas": categoria -> entradas que ainda nao estao na pasta dela. */
    fun planOrganization(database: Database): List<Pair<String, List<EntryId>>> {
        return categorize(database)
            .filterKeys { it != OTHERS }
            .mapNotNull { (name, items) ->
                val ids = items
                    .filter { it.entry.parent?.title != name }
                    .map { it.entry.nodeId }
                if (ids.isEmpty()) null else name to ids
            }
    }

    // ---------------------------------------------------------------- CSV

    data class CsvRow(
        val title: String,
        val url: String,
        val username: String,
        val password: String,
        val note: String
    )

    /** Leitor de CSV simples (aspas, virgulas e quebras de linha dentro de campos). */
    fun parseCsv(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        val src = text.removePrefix("\uFEFF")
        while (i < src.length) {
            val c = src[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < src.length && src[i + 1] == '"') {
                        field.append('"'); i++
                    } else inQuotes = false
                } else field.append(c)
            } else when (c) {
                '"' -> inQuotes = true
                ',' -> { row.add(field.toString()); field.setLength(0) }
                '\r' -> {}
                '\n' -> {
                    row.add(field.toString()); field.setLength(0)
                    rows.add(row); row = mutableListOf()
                }
                else -> field.append(c)
            }
            i++
        }
        if (field.isNotEmpty() || row.isNotEmpty()) {
            row.add(field.toString()); rows.add(row)
        }
        return rows.filter { r -> r.any { it.isNotBlank() } }
    }

    fun csvToRows(text: String): List<CsvRow> {
        val table = parseCsv(text)
        if (table.size < 2) return emptyList()
        val header = table[0].map { it.trim().lowercase() }
        fun col(vararg names: String): Int = header.indexOfFirst { it in names }
        val iTitle = col("name", "title", "nome", "titulo")
        val iUrl = col("url", "website", "login_uri", "site")
        val iUser = col("username", "login_username", "user", "usuario", "login")
        val iPass = col("password", "login_password", "senha")
        val iNote = col("note", "notes", "observacoes", "notas")
        if (iPass < 0) return emptyList()
        fun cell(r: List<String>, i: Int) = if (i in r.indices) r[i] else ""
        return table.drop(1).map { r ->
            val url = cell(r, iUrl)
            val title = cell(r, iTitle).ifBlank { url.ifBlank { "Sem nome" } }
            CsvRow(title, url, cell(r, iUser), cell(r, iPass), cell(r, iNote))
        }.filter { it.password.isNotEmpty() || it.username.isNotEmpty() }
    }


    // ---------------------------------------------------------------- Agora (tela inicial)

    fun showAgora(
        activity: Activity,
        database: Database,
        onCategories: () -> Unit,
        onHealth: () -> Unit
    ) {
        val report = PasswordHealth.analyze(activity, database)
        val cats = categorize(database).filter { it.value.isNotEmpty() }
        val d = activity.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        fun rounded(color: String, radius: Int) = GradientDrawable().apply {
            setColor(Color.parseColor(color))
            cornerRadius = dp(radius).toFloat()
        }

        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        val greeting = when {
            hour < 5 -> "Boa madrugada"
            hour < 12 -> "Bom dia"
            hour < 18 -> "Boa tarde"
            else -> "Boa noite"
        }

        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(20), dp(24), dp(8))
        }
        root.addView(ImageView(activity).apply {
            setImageResource(
                when {
                    report.total == 0 -> com.kunzisoft.keepass.R.drawable.duck_guard_sleep
                    report.problemCount == 0 -> com.kunzisoft.keepass.R.drawable.duck_guard_ok
                    else -> com.kunzisoft.keepass.R.drawable.duck_guard_alert
                }
            )
            layoutParams = LinearLayout.LayoutParams(dp(96), dp(96))
        })
        root.addView(TextView(activity).apply {
            text = greeting
            textSize = 30f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(8), 0, dp(4))
        })
        root.addView(TextView(activity).apply {
            text = if (report.total == 0) "Cofre vazio. Importe suas senhas pra começar."
            else "${report.total} senhas protegidas, só neste celular."
            textSize = 15f
            alpha = 0.7f
            setPadding(0, 0, 0, dp(16))
        })

        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded("#141821", 20)
            setPadding(dp(20), dp(16), dp(20), dp(16))
        }
        card.addView(TextView(activity).apply {
            text = "Saúde do cofre"
            textSize = 13f
            alpha = 0.7f
        })
        card.addView(TextView(activity).apply {
            text = "${report.score}/100"
            textSize = 36f
            setTypeface(typeface, Typeface.BOLD)
        })
        card.addView(TextView(activity).apply {
            text = when {
                report.total == 0 -> "Nada para analisar ainda."
                report.problemCount == 0 -> "Tudo certo, nenhuma senha fraca ou repetida."
                else -> "${report.repeated.size} repetidas · ${report.weak.size} fracas · " +
                        "${report.empty.size} sem senha"
            }
            textSize = 14f
        })
        root.addView(card)

        if (cats.isNotEmpty()) {
            root.addView(TextView(activity).apply {
                text = "Suas categorias"
                textSize = 13f
                alpha = 0.7f
                setPadding(0, dp(16), 0, dp(8))
            })
            val sorted = cats.entries.sortedByDescending { it.value.size }.take(6)
            sorted.chunked(2).forEach { pair ->
                val line = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.START
                }
                pair.forEach { e ->
                    line.addView(TextView(activity).apply {
                        text = "${e.key} · ${e.value.size}"
                        textSize = 13f
                        background = rounded("#1A1F2B", 20)
                        setPadding(dp(14), dp(8), dp(14), dp(8))
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { setMargins(0, 0, dp(8), dp(8)) }
                    })
                }
                root.addView(line)
            }
        }

        val scroll = ScrollView(activity).apply { addView(root) }
        AlertDialog.Builder(activity)
            .setView(scroll)
            .setPositiveButton("Saúde") { _, _ -> onHealth() }
            .setNeutralButton("Categorias") { _, _ -> onCategories() }
            .setNegativeButton("Fechar", null)
            .show()
    }


    // ---------------------------------------------------------------- Adicionar por plataforma

    data class Platform(val name: String, val url: String)

    val PLATFORMS: List<Platform> = listOf(
        Platform("Discord", "https://discord.com"),
        Platform("Instagram", "https://instagram.com"),
        Platform("Facebook", "https://facebook.com"),
        Platform("TikTok", "https://tiktok.com"),
        Platform("X (Twitter)", "https://x.com"),
        Platform("LinkedIn", "https://linkedin.com"),
        Platform("YouTube", "https://youtube.com"),
        Platform("WhatsApp", "https://web.whatsapp.com"),
        Platform("Telegram", "https://web.telegram.org"),
        Platform("Gmail", "https://mail.google.com"),
        Platform("Outlook", "https://outlook.com"),
        Platform("Nubank", "https://nubank.com.br"),
        Platform("Itaú", "https://itau.com.br"),
        Platform("Bradesco", "https://bradesco.com.br"),
        Platform("Santander", "https://santander.com.br"),
        Platform("Caixa", "https://caixa.gov.br"),
        Platform("Banco do Brasil", "https://bb.com.br"),
        Platform("Inter", "https://inter.co"),
        Platform("C6 Bank", "https://c6bank.com.br"),
        Platform("Mercado Pago", "https://mercadopago.com.br"),
        Platform("PicPay", "https://picpay.com"),
        Platform("PayPal", "https://paypal.com"),
        Platform("Binance", "https://binance.com"),
        Platform("Coinbase", "https://coinbase.com"),
        Platform("MetaMask (carteira)", ""),
        Platform("Mercado Bitcoin", "https://mercadobitcoin.com.br"),
        Platform("Steam", "https://store.steampowered.com"),
        Platform("Epic Games", "https://epicgames.com"),
        Platform("Roblox", "https://roblox.com"),
        Platform("PlayStation", "https://playstation.com"),
        Platform("Xbox", "https://xbox.com"),
        Platform("Netflix", "https://netflix.com"),
        Platform("Spotify", "https://spotify.com"),
        Platform("Amazon", "https://amazon.com.br"),
        Platform("Mercado Livre", "https://mercadolivre.com.br"),
        Platform("Shopee", "https://shopee.com.br"),
        Platform("iFood", "https://ifood.com.br"),
        Platform("Uber", "https://uber.com"),
        Platform("Airbnb", "https://airbnb.com.br"),
        Platform("Booking", "https://booking.com"),
        Platform("GitHub", "https://github.com"),
        Platform("Cloudflare", "https://dash.cloudflare.com"),
        Platform("Notion", "https://notion.so"),
        Platform("Gov.br", "https://gov.br")
    )

    /** Categoria de um texto (nome + site), usada para escolher a pasta certa. */
    fun categoryOf(text: String): String {
        val haystack = text.lowercase()
        return CATEGORIES.firstOrNull { (_, keys) -> keys.any { haystack.contains(it) } }?.first
            ?: OTHERS
    }

    /** Senha forte aleatoria (sem caracteres ambiguos). */
    fun generatePassword(length: Int = 20): String {
        val letters = "abcdefghijkmnopqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ"
        val digits = "23456789"
        val symbols = "!@#\$%&*?-_+="
        val all = letters + digits + symbols
        val chars = mutableListOf(
            letters[random.nextInt(letters.length)],
            digits[random.nextInt(digits.length)],
            symbols[random.nextInt(symbols.length)]
        )
        while (chars.size < length) chars.add(all[random.nextInt(all.length)])
        chars.shuffle(random)
        return chars.joinToString("")
    }

    // ---------------------------------------------------------------- Frases

    private val WORDS: List<String> = (
        "pato ferro lua sol rio mata onca boto lago pedra fogo vento chuva nuvem trovao raio estrela cometa planeta monte vale serra praia ilha mar onda areia barco remo vela porto ponte rua casa porta janela telhado muro jardim flor folha raiz galho arvore fruta manga caju acai cacau milho arroz feijao pao leite queijo mel sal pimenta cafe cha suco agua gelo brasa carvao panela colher garfo faca prato copo jarra mesa cadeira cama rede tapete livro caneta lapis papel carta mapa bussola relogio sino tambor viola flauta cantiga danca festa jogo bola pipa peao carro moto trem aviao navio canoa trilha caminho estrada tunel torre castelo escudo espada arco flecha lanca capa chapeu bota luva anel colar coroa tesouro bau chave cadeado cofre sombra brilho cor azul verde rosa roxo preto branco cinza dourado prata bronze cobre jade rubi opala perola coral concha peixe tartaruga jacare sapo cobra arara tucano coruja falcao aguia gaviao beija lobo raposa urso tigre leao zebra girafa macaco preguica tatu anta capivara cutia paca veado coelho esquilo morcego aranha formiga abelha borboleta grilo vaga lume vulcao geleira deserto floresta savana tundra pantano cachoeira nascente poco fonte igarape furo parana campo pasto roca sitio fazenda aldeia cidade vila bairro praca mercado feira loja escola igreja museu teatro cinema radio tela foto video som eco silencio segredo enigma mistero lenda mito conto sonho dia noite aurora tarde manha hoje ontem agora sempre nunca forte rapido calmo bravo esperto valente firme leve pesado alto baixo largo fundo claro escuro quente frio doce amargo"
        ).split(" ")

    private val random = SecureRandom()

    fun generatePassphrase(words: Int = 6): String {
        val parts = (1..words).map { WORDS[random.nextInt(WORDS.size)] }.toMutableList()
        val position = random.nextInt(parts.size)
        parts[position] = parts[position].replaceFirstChar { it.uppercase() }
        return parts.joinToString("-") + "-" + (10 + random.nextInt(90))
    }

    fun showPassphraseGenerator(activity: Activity) {
        var current = generatePassphrase()
        val dialog = AlertDialog.Builder(activity)
            .setTitle("Gerador de frases")
            .setMessage(current + "\n\nFácil de digitar na TV, no PC e no Wi-Fi.")
            .setPositiveButton("Copiar", null)
            .setNeutralButton("Outra", null)
            .setNegativeButton(android.R.string.cancel, null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                current = generatePassphrase()
                dialog.setMessage(current + "\n\nFácil de digitar na TV, no PC e no Wi-Fi.")
            }
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val clipboard = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("frase", current))
                Toast.makeText(activity, "Copiado", Toast.LENGTH_SHORT).show()
            }
        }
        dialog.show()
    }

    // ---------------------------------------------------------------- Importacao

    fun showImportGuide(activity: Activity, onPickCsv: () -> Unit) {
        val text = "1. No Chrome do PC, abra passwords.google.com > Configurações > Exportar senhas. " +
                "Na Samsung Pass, use Configurações > Exportar dados.\n\n" +
                "2. Mande o arquivo CSV para o celular.\n\n" +
                "3. Toque em \"Escolher CSV\": o QuackGuard cria a pasta Importadas com tudo.\n\n" +
                "4. Depois APAGUE o CSV (ele fica sem proteção) e esvazie a lixeira. " +
                "Use Organizar em pastas e Saúde das senhas em seguida."
        AlertDialog.Builder(activity)
            .setTitle("Importar senhas")
            .setMessage(text)
            .setPositiveButton("Escolher CSV") { _, _ -> onPickCsv() }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}
