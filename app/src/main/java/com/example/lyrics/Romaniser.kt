package com.example.lyrics

import android.icu.text.Transliterator
import android.os.Build

/**
 * On-device romaniser for non-Latin lyrics (Korean Hangul RR + Android ICU transliteration
 * for Bengali, Devanagari, Japanese, Cyrillic, Arabic, Greek, Chinese, etc.).
 */
object Romaniser {
    private val icu: Transliterator? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { Transliterator.getInstance("Any-Latin; Latin-ASCII") }.getOrNull()
        } else {
            null
        }
    }

    private val initials = arrayOf(
        "g", "kk", "n", "d", "tt", "r", "m", "b", "pp", "s", "ss", "", "j", "jj", "ch", "k", "t", "p", "h",
    )
    private val medials = arrayOf(
        "a", "ae", "ya", "yae", "eo", "e", "yeo", "ye", "o", "wa", "wae", "oe", "yo",
        "u", "wo", "we", "wi", "yu", "eu", "ui", "i",
    )
    private val finals = arrayOf(
        "", "k", "k", "k", "n", "n", "n", "t", "l", "l", "l", "l", "l", "l", "l", "l",
        "m", "p", "p", "t", "t", "ng", "t", "t", "k", "t", "p", "t",
    )

    fun needsRomanisation(text: String): Boolean =
        text.any { ch -> ch.code > 0x024F && Character.isLetter(ch) }

    fun romanise(text: String): String {
        if (!needsRomanisation(text)) return text
        val hangulPass = StringBuilder(text.length * 2)
        for (ch in text) {
            val code = ch.code
            if (code in 0xAC00..0xD7A3) {
                val base = code - 0xAC00
                val i = base / 588
                val m = (base % 588) / 28
                val f = base % 28
                hangulPass.append(initials[i]).append(medials[m]).append(finals[f])
            } else {
                hangulPass.append(ch)
            }
        }
        val intermediate = hangulPass.toString()
        if (!needsRomanisation(intermediate)) return intermediate
        return runCatching { icu?.transliterate(intermediate) ?: intermediate }.getOrDefault(intermediate)
    }
}
