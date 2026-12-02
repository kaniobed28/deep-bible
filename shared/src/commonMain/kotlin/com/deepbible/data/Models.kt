package com.deepbible.data

data class TranslationInfo(
    val id: String,
    val name: String,
    val shortName: String,
    val language: String,
    val rtl: Boolean,
    val hasStrongs: Boolean,
    val license: String?,
    /** Shipped inside the app (cannot be removed). */
    val builtin: Boolean,
)

data class Book(val id: String, val ord: Int, val name: String, val chapters: Int)

data class Verse(val number: Int, val text: String, val tagged: String?)

data class LexEntry(
    val strong: String,
    val lemma: String,
    val translit: String?,
    val pronunciation: String?,
    val derivation: String?,
    val definition: String?,
    val kjvUsage: String?,
) {
    val isHebrew get() = strong.startsWith("H")
    val language get() = if (isHebrew) "Hebrew" else "Greek"
    /** First few words of the KJV usage list, used as a short gloss. */
    val gloss: String
        get() = splitTopLevel((kjvUsage ?: definition ?: "").replace(Regex("\\[idiom]|\\bX "), ""))
            .map { it.trim().trimEnd('.') }
            .filter { it.isNotEmpty() }
            .take(3)
            .joinToString(", ")
}

/** Splits on ',' and ';' that are not inside parentheses: "God (gods) (-dess, -ly), judges" -> 2 parts. */
private fun splitTopLevel(s: String): List<String> {
    val parts = mutableListOf<String>()
    var depth = 0
    val cur = StringBuilder()
    for (c in s) {
        when {
            c == '(' -> { depth++; cur.append(c) }
            c == ')' -> { depth = (depth - 1).coerceAtLeast(0); cur.append(c) }
            (c == ',' || c == ';') && depth == 0 -> { parts += cur.toString(); cur.clear() }
            else -> cur.append(c)
        }
    }
    parts += cur.toString()
    return parts
}

/** Bookmark and/or highlight on a verse. [highlight] indexes HIGHLIGHT_COLORS in the UI. */
data class Mark(val bookId: String, val chapter: Int, val verse: Int, val highlight: Int?, val bookmarked: Boolean)

data class Occurrence(val bookId: String, val bookName: String, val chapter: Int, val verse: Int, val text: String)

data class CatalogItem(
    val id: String,
    val name: String,
    val englishName: String,
    val shortName: String,
    val language: String,
    val rtl: Boolean,
    val license: String,
)

/** A piece of a Strong's-tagged verse: plain text, or a word linked to one or more Strong's numbers. */
sealed interface Token {
    data class Text(val text: String) : Token
    data class Word(val text: String, val strongs: List<String>) : Token
}

private val TAG = Regex("""\{([^|}]*)\|([^}]*)\}""")

fun parseTagged(tagged: String): List<Token> {
    val out = mutableListOf<Token>()
    var last = 0
    for (m in TAG.findAll(tagged)) {
        if (m.range.first > last) out += Token.Text(tagged.substring(last, m.range.first))
        out += Token.Word(m.groupValues[1], m.groupValues[2].split('+'))
        last = m.range.last + 1
    }
    if (last < tagged.length) out += Token.Text(tagged.substring(last))
    return out
}
