package com.kunzisoft.keepass.utils

import java.net.HttpURLConnection
import java.net.URL

/**
 * Versao PC (com internet): confere no Have I Been Pwned usando k-anonymity.
 * So os 5 primeiros caracteres do SHA-1 saem do celular; a senha e o hash completo nunca.
 * Chamar fora da thread principal.
 */
object LeakCheck {
    const val available = true

    fun check(hashes: List<Pair<String, String>>): List<String> {
        val byPrefix = hashes.groupBy { it.second.substring(0, 5) }
        val found = mutableListOf<String>()
        for ((prefix, items) in byPrefix) {
            val suffixes = HashSet<String>()
            val conn = URL("https://api.pwnedpasswords.com/range/$prefix").openConnection() as HttpURLConnection
            try {
                conn.connectTimeout = 8000
                conn.readTimeout = 8000
                conn.setRequestProperty("Add-Padding", "true")
                conn.inputStream.bufferedReader().useLines { lines ->
                    lines.forEach { line ->
                        val parts = line.trim().split(":")
                        if (parts.size == 2 && (parts[1].toIntOrNull() ?: 0) > 0) suffixes.add(parts[0])
                    }
                }
            } finally {
                conn.disconnect()
            }
            items.filter { suffixes.contains(it.second.substring(5)) }.forEach { found.add(it.first) }
        }
        return found.distinct()
    }
}
