package com.kunzisoft.keepass.utils

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import com.kunzisoft.keepass.database.element.Database
import com.kunzisoft.keepass.database.element.Entry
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

    private const val OTHERS = "Outros"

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
                    val haystack = (title + " " + node.url).lowercase()
                    val category = CATEGORIES.firstOrNull { (_, keys) ->
                        keys.any { haystack.contains(it) }
                    }?.first ?: OTHERS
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

    fun showImportGuide(activity: Activity) {
        val text = "1. No Chrome do PC, abra passwords.google.com > Configurações > Exportar senhas. " +
                "Na Samsung Pass, use Configurações > Exportar dados.\n\n" +
                "2. No PC, abra o KeePassXC > Banco de dados > Importar > Arquivo CSV, " +
                "e salve como um arquivo .kdbx.\n\n" +
                "3. Mande o .kdbx para o celular e abra no QuackGuard.\n\n" +
                "4. APAGUE o CSV (ele fica sem proteção) e esvazie a lixeira.\n\n" +
                "Depois use Categorias e Saúde das senhas para organizar e corrigir."
        AlertDialog.Builder(activity)
            .setTitle("Importar senhas")
            .setMessage(text)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }
}
