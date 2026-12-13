package com.kunzisoft.keepass.utils

/** Versao normal (sem internet): so a lista offline vale. */
object LeakCheck {
    const val available = false
    fun check(hashes: List<Pair<String, String>>): List<String> = emptyList()
}
