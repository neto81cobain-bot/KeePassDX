package com.kunzisoft.keepass.utils

import com.kunzisoft.keepass.database.element.Database
import com.kunzisoft.keepass.database.element.Entry
import com.kunzisoft.keepass.database.element.Group
import com.kunzisoft.keepass.database.element.node.NodeHandler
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
        val empty: List<String>
    ) {
        val problemCount: Int
            get() = (weak + repeated + empty).toSet().size

        val score: Int
            get() = if (total == 0) 100
            else (100 - (100 * problemCount / total)).coerceIn(0, 100)
    }

    fun analyze(database: Database): Report {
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
        return Report(total, weak, repeated, empty)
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
