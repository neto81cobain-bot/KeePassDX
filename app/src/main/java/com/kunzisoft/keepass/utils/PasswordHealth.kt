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
        val sha1: List<Pair<String, String>> = emptyList()
    ) {
        val problemCount: Int
            get() = (weak + repeated + empty + leaked).toSet().size

        val score: Int
            get() = if (total == 0) 100
            else (100 - (100 * problemCount / total)).coerceIn(0, 100)
    }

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

        database.rootGroup?.doForEachChildAndForIt(
            object : NodeHandler<Entry>() {
                override fun operate(node: Entry): Boolean {
                    total++
                    val title = node.getVisualTitle()
                    val password = node.password
                    if (password.isEmpty()) {
                        empty.add(title)
                    } else {
                        if (isWeak(password)) weak.add(title)
                        if (common.contains(String(password).lowercase())) leaked.add(title)
                        sha1s.add(title to sha1(password))
                        byHash.getOrPut(hash(password)) { mutableListOf() }.add(title)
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
        return Report(total, weak, repeated, empty, leaked, sha1s)
    }

    private fun isWeak(password: CharArray): Boolean {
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
