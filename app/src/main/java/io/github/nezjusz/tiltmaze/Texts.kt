package io.github.nezjusz.tiltmaze

import android.content.Context
import android.icu.text.PluralRules
import org.json.JSONObject
import java.util.Locale

/**
 * Every text in the app, from assets/languages. Each file is named after its language, such as pl.json or
 * pt-BR.json, and new files are found by themselves. Texts missing from a file are shown in English.
 */
object Texts {
    private var english = emptyMap<String, Map<String, String>>()
    private var chosen = english

    /** The language shown, for month names and plurals. */
    var locale: Locale = Locale.ENGLISH
        private set

    /** Picks the first of the phone's languages that has a file. */
    fun load(context: Context) {
        val files = context.assets.list("languages").orEmpty().toSet()
        fun read(name: String) = context.assets.open("languages/$name.json").bufferedReader().use { parseTexts(it.readText()) }
        val wanted = context.resources.configuration.locales
        val match = (0 until wanted.size()).map { wanted[it] }.firstNotNullOfOrNull { l ->
            listOf("${l.language}-${l.country}", l.language).firstOrNull { "$it.json" in files }?.let { it to l }
        }
        english = read("en")
        chosen = match?.let { read(it.first) } ?: english
        locale = match?.second ?: Locale.ENGLISH
    }

    fun get(key: String, count: Int?): String {
        fun Map<String, Map<String, String>>.find(l: Locale) = this[key]?.let { forms ->
            count?.let { forms[PluralRules.forLocale(l).select(it.toDouble())] } ?: forms["other"]
        }
        return chosen.find(locale) ?: english.find(Locale.ENGLISH) ?: key
    }
}

/** A text is either plain or has plural forms: one, few, many, other. A plain text counts as "other". */
fun parseTexts(json: String): Map<String, Map<String, String>> {
    val all = JSONObject(json)
    return all.keys().asSequence().associateWith { key ->
        when (val text = all.get(key)) {
            is JSONObject -> text.keys().asSequence().associateWith { text.getString(it) }
            else -> mapOf("other" to text as String)
        }
    }
}

/** The text for [key], with {name} replaced by its value. */
fun t(key: String, vararg values: Pair<String, Any>) = fill(Texts.get(key, null), *values)

/** Like [t], in the plural form that fits [n]. */
fun counted(key: String, n: Int) = fill(Texts.get(key, n), "n" to n)

fun days(count: Int) = counted("days", count)

private fun fill(text: String, vararg values: Pair<String, Any>) =
    values.fold(text) { filled, (name, value) -> filled.replace("{$name}", "$value") }
