package com.kunzisoft.keepass.utils

import com.kunzisoft.keepass.database.element.Database
import com.kunzisoft.keepass.database.element.Entry
import com.kunzisoft.keepass.database.element.Group
import com.kunzisoft.keepass.database.element.node.NodeHandler
import android.content.Context
import java.security.MessageDigest

/**
 * QuackGuard: analise 100% offline da saude das senhas do cofre aberto.
 * Nenhuma senha sai da memoria nem e guardada, so um hash temporario para comparar repeticoes.
 */
object PasswordHealth {

    data class Report(
        val total: Int,
        val weak: List<String>,
        val repeated: List<String>,
        val empty: List<String>,
        val leaked: List<String> = emptyList(),
        /** (titulo, SHA-1 em maiusculas) para a checagem online opcional */
        val sha1: List<Pair<String, String>> = emptyList(),
        /** Uma linha por entrada com problema, para a lista "Precisam de atencao" */
        val issues: List<Issue> = emptyList()
    ) {
        val problemCount: Int
            get() = (weak + repeated + empty + leaked).toSet().size

        val score: Int
            get() = if (total == 0) 100
            else (100 - (100 * problemCount / total)).coerceIn(0, 100)
    }

    enum class Kind { LEAKED, REPEATED, WEAK, EMPTY }

    /** Problema de uma entrada; [detail] ja vem pronto para mostrar ("Senha fraca · 8 caracteres"). */
    data class Issue(val entry: Entry, val title: String, val kind: Kind, val detail: String)

    private var common: Set<String>? = null

    /** Lista offline das 10 mil senhas mais vazadas (assets/leaked_passwords.txt). */
    private fun commonList(context: Context): Set<String> {
        common?.let { return it }
        val set = try {
            context.assets.open("leaked_passwords.txt").bufferedReader().useLines { lines ->
                lines.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toHashSet()
            }
        } catch (e: Exception) {
            HashSet()
        }
        common = set
        return set
    }

    private fun sha1(password: CharArray): String =
        MessageDigest.getInstance("SHA-1").digest(String(password).toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02X".format(it) }

    fun analyze(context: Context, database: Database): Report {
        val common = commonList(context)
        val leaked = mutableListOf<String>()
        val sha1s = mutableListOf<Pair<String, String>>()
        var total = 0
        val weak = mutableListOf<String>()
        val empty = mutableListOf<String>()
        val byHash = HashMap<String, MutableList<String>>()
        val entryByHash = HashMap<String, MutableList<Entry>>()
        val issues = mutableListOf<Issue>()

        database.rootGroup?.doForEachChildAndForIt(
            object : NodeHandler<Entry>() {
                override fun operate(node: Entry): Boolean {
                    total++
                    val title = node.getVisualTitle()
                    val password = node.password
                    if (password.isEmpty()) {
                        empty.add(title)
                        issues.add(Issue(node, title, Kind.EMPTY, "Sem senha salva"))
                    } else {
                        val isLeaked = common.contains(String(password).lowercase())
                        val isWeakPassword = isWeak(password)
                        if (isWeakPassword) weak.add(title)
                        if (isLeaked) leaked.add(title)
                        when {
                            isLeaked -> issues.add(Issue(node, title, Kind.LEAKED,
                                "Senha em listas de vazamento"))
                            isWeakPassword -> issues.add(Issue(node, title, Kind.WEAK,
                                "Senha fraca · ${password.size} caracteres"))
                        }
                        sha1s.add(title to sha1(password))
                        val key = hash(password)
                        byHash.getOrPut(key) { mutableListOf() }.add(title)
                        entryByHash.getOrPut(key) { mutableListOf() }.add(node)
                    }
                    java.util.Arrays.fill(password, '\u0000')
                    return true
                }
            },
            object : NodeHandler<Group>() {
                override fun operate(node: Group): Boolean = true
            }
        )

        val repeated = byHash.values.filter { it.size > 1 }.flatten()
        entryByHash.values.filter { it.size > 1 }.forEach { group ->
            val names = group.map { it.getVisualTitle() }
            val label = if (names.size == 2) "${names[0]} e ${names[1]}"
            else "${names[0]} e mais ${names.size - 1}"
            // Uma linha so para o grupo, abrindo a primeira entrada que ainda nao tem outro problema
            val first = group.firstOrNull { e -> issues.none { it.entry.nodeId == e.nodeId } }
                ?: group.first()
            issues.add(Issue(first, label, Kind.REPEATED, "Mesma senha em ${names.size} contas"))
        }
        issues.sortBy { it.kind.ordinal }
        return Report(total, weak, repeated, empty, leaked, sha1s, issues)
    }

    /**
     * Forca de 0 a 4 para a barra do formulario (0 vazia, 1 fraca, 2 media, 3 forte, 4 excelente).
     * Nao guarda a senha.
     */
    fun strength(context: Context, password: CharSequence): Int {
        if (password.isEmpty()) return 0
        if (commonList(context).contains(password.toString().lowercase())) return 1
        var classes = 0
        if (password.any { it.isLowerCase() }) classes++
        if (password.any { it.isUpperCase() }) classes++
        if (password.any { it.isDigit() }) classes++
        if (password.any { !it.isLetterOrDigit() }) classes++
        return when {
            password.length >= 16 && classes >= 3 -> 4
            password.length >= 12 && classes >= 3 -> 3
            password.length >= 10 && classes >= 2 -> 2
            else -> 1
        }
    }

    fun isWeak(password: CharArray): Boolean {
        if (password.size < 12) return true
        var classes = 0
        if (password.any { it.isLowerCase() }) classes++
        if (password.any { it.isUpperCase() }) classes++
        if (password.any { it.isDigit() }) classes++
        if (password.any { !it.isLetterOrDigit() }) classes++
        return classes < 3
    }

    private fun hash(password: CharArray): String {
        val bytes = String(password).toByteArray(Charsets.UTF_8)
        return MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }
    }
}
