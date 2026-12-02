package com.deepbible.data

import com.deepbible.db.BibleDatabase
import com.deepbible.platform.createDriver
import com.deepbible.platform.createHttpClient
import com.deepbible.platform.databaseFilePath
import com.deepbible.platform.fileExists
import com.deepbible.platform.replaceDatabaseFile
import com.deepbible.resources.Res
import io.ktor.client.call.body
import io.ktor.client.plugins.onDownload
import io.ktor.client.request.get
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.jetbrains.compose.resources.ExperimentalResourceApi
import com.deepbible.db.Book as BookRow
import com.deepbible.db.Mark as MarkRow
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import com.deepbible.db.Translation as TranslationRow
import com.deepbible.db.Verse as VerseRow

/** The Strong's-tagged translation that ships in core.db. */
const val CORE_TRANSLATION = "KJV"

/** Bump whenever tools/build_core_db.py output changes, so installed apps refresh core.db. */
private const val CORE_VERSION = "2"

private const val API = "https://bible.helloao.org/api"

class BibleRepository private constructor(
    private val core: BibleDatabase,
    private val user: BibleDatabase,
) {
    private val http = createHttpClient()
    private val json = Json { ignoreUnknownKeys = true }
    private val coreQ get() = core.bibleQueries
    private val userQ get() = user.bibleQueries

    companion object {
        @OptIn(ExperimentalResourceApi::class)
        suspend fun open(): BibleRepository = withContext(Dispatchers.IO) {
            val user = BibleDatabase(createDriver("user.db", BibleDatabase.Schema))
            val corePath = databaseFilePath("core.db")
            val stored = user.bibleQueries.getSetting("core_version").executeAsOneOrNull()
            if (!fileExists(corePath) || stored != CORE_VERSION) {
                replaceDatabaseFile(corePath, Res.readBytes("files/core.db"))
                user.bibleQueries.putSetting("core_version", CORE_VERSION)
            }
            val core = BibleDatabase(createDriver("core.db", BibleDatabase.Schema))
            BibleRepository(core, user)
        }
    }

    private fun dbFor(translationId: String) = if (translationId == CORE_TRANSLATION) coreQ else userQ

    // ---- translations -------------------------------------------------------

    suspend fun translations(): List<TranslationInfo> = withContext(Dispatchers.IO) {
        coreQ.allTranslations().executeAsList().map { it.toInfo(builtin = true) } +
            userQ.allTranslations().executeAsList().map { it.toInfo(builtin = false) }
    }

    private fun TranslationRow.toInfo(builtin: Boolean) = TranslationInfo(
        id = id, name = name, shortName = short_name, language = language,
        rtl = direction == "rtl", hasStrongs = has_strongs != 0L, license = license, builtin = builtin,
    )

    suspend fun deleteTranslation(id: String) = withContext(Dispatchers.IO) {
        if (id == CORE_TRANSLATION) return@withContext
        user.transaction {
            userQ.deleteVerses(id)
            userQ.deleteBooks(id)
            userQ.deleteTranslation(id)
        }
    }

    // ---- reading ------------------------------------------------------------

    suspend fun books(translationId: String): List<Book> = withContext(Dispatchers.IO) {
        dbFor(translationId).booksFor(translationId).executeAsList()
            .map { Book(it.book_id, it.ord.toInt(), it.name, it.chapters.toInt()) }
    }

    suspend fun chapter(translationId: String, bookId: String, chapter: Int): List<Verse> =
        withContext(Dispatchers.IO) {
            dbFor(translationId).chapter(translationId, bookId, chapter.toLong()).executeAsList()
                .map { Verse(it.verse.toInt(), it.text, it.tagged) }
        }

    /** The KJV verse with Strong's tags, used to show the Greek/Hebrew behind any translation. */
    suspend fun taggedVerse(bookId: String, chapter: Int, verse: Int): Verse? = withContext(Dispatchers.IO) {
        coreQ.oneVerse(CORE_TRANSLATION, bookId, chapter.toLong(), verse.toLong()).executeAsOneOrNull()
            ?.let { Verse(it.verse.toInt(), it.text, it.tagged) }
    }

    // ---- original languages -------------------------------------------------

    suspend fun lexicon(strongs: Collection<String>): Map<String, LexEntry> = withContext(Dispatchers.IO) {
        if (strongs.isEmpty()) return@withContext emptyMap()
        coreQ.lexiconEntries(strongs).executeAsList().associate {
            it.strong to LexEntry(
                it.strong, it.lemma, it.translit, it.pronunciation, it.derivation, it.definition, it.kjv_usage,
            )
        }
    }

    private fun patterns(s: String) = listOf("%|$s}%", "%|$s+%", "%+$s}%", "%+$s+%")

    suspend fun occurrenceCount(strong: String): Long = withContext(Dispatchers.IO) {
        val p = patterns(strong)
        coreQ.countOccurrences(CORE_TRANSLATION, p[0], p[1], p[2], p[3]).executeAsOne()
    }

    suspend fun occurrences(strong: String, limit: Int = 300): List<Occurrence> = withContext(Dispatchers.IO) {
        val p = patterns(strong)
        coreQ.occurrences(CORE_TRANSLATION, p[0], p[1], p[2], p[3], limit.toLong()).executeAsList()
            .map { Occurrence(it.book_id, it.name, it.chapter.toInt(), it.verse.toInt(), it.text) }
    }

    // ---- search -------------------------------------------------------------

    /** Case-insensitive (for Latin letters) phrase search in one translation. */
    suspend fun search(translationId: String, query: String, limit: Int = 500): Pair<Long, List<Occurrence>> =
        withContext(Dispatchers.IO) {
            val q = query.replace("%", "").replace("_", "").trim()
            if (q.length < 2) return@withContext 0L to emptyList()
            val pattern = "%$q%"
            val db = dbFor(translationId)
            db.countSearch(translationId, pattern).executeAsOne() to
                db.search(translationId, pattern, limit.toLong()).executeAsList()
                    .map { Occurrence(it.book_id, it.name, it.chapter.toInt(), it.verse.toInt(), it.text) }
        }

    // ---- bookmarks + highlights ---------------------------------------------

    suspend fun marks(bookId: String, chapter: Int): Map<Int, Mark> = withContext(Dispatchers.IO) {
        userQ.marksForChapter(bookId, chapter.toLong()).executeAsList().associate { it.verse.toInt() to it.toMark() }
    }

    suspend fun allMarks(): List<Mark> = withContext(Dispatchers.IO) {
        userQ.allMarks().executeAsList().map { it.toMark() }
    }

    @OptIn(ExperimentalTime::class)
    suspend fun saveMark(m: Mark) = withContext(Dispatchers.IO) {
        if (m.highlight == null && !m.bookmarked) {
            userQ.deleteMark(m.bookId, m.chapter.toLong(), m.verse.toLong())
        } else {
            userQ.upsertMark(
                MarkRow(
                    m.bookId, m.chapter.toLong(), m.verse.toLong(), m.highlight?.toLong(),
                    if (m.bookmarked) 1L else 0L, Clock.System.now().toEpochMilliseconds(),
                )
            )
        }
    }

    /** Text of a verse in [translationId], falling back to the KJV. */
    suspend fun verseText(translationId: String, bookId: String, chapter: Int, verse: Int): String? =
        withContext(Dispatchers.IO) {
            dbFor(translationId).oneVerse(translationId, bookId, chapter.toLong(), verse.toLong())
                .executeAsOneOrNull()?.text
                ?: coreQ.oneVerse(CORE_TRANSLATION, bookId, chapter.toLong(), verse.toLong()).executeAsOneOrNull()?.text
        }

    /** Book name in [translationId] (or KJV) for a book id. */
    suspend fun bookName(translationId: String, bookId: String): String = withContext(Dispatchers.IO) {
        (dbFor(translationId).booksFor(translationId).executeAsList().firstOrNull { it.book_id == bookId }
            ?: coreQ.booksFor(CORE_TRANSLATION).executeAsList().firstOrNull { it.book_id == bookId })?.name ?: bookId
    }

    private fun MarkRow.toMark() = Mark(book_id, chapter.toInt(), verse.toInt(), highlight?.toInt(), bookmarked != 0L)

    // ---- settings -----------------------------------------------------------

    fun setting(key: String): String? = userQ.getSetting(key).executeAsOneOrNull()
    fun putSetting(key: String, value: String) = userQ.putSetting(key, value)

    // ---- catalog + install (bible.helloao.org, free, no key) ----------------

    suspend fun catalog(): List<CatalogItem> = withContext(Dispatchers.IO) {
        val root = json.parseToJsonElement(http.get("$API/available_translations.json").bodyAsText())
        root.jsonObject["translations"]!!.jsonArray.map { el ->
            val o = el.jsonObject
            val lic = o["license"] as? JsonObject
            val license = when {
                lic?.get("publicDomain")?.jsonPrimitive?.booleanOrNull == true -> "Public domain"
                lic?.get("commercialUse")?.jsonPrimitive?.contentOrNull == "allowed" -> "Free to use"
                lic != null -> "Free for non-commercial use"
                else -> "See license"
            }
            CatalogItem(
                id = o.str("id")!!,
                name = o.str("name") ?: o.str("id")!!,
                englishName = o.str("englishName") ?: o.str("name") ?: "",
                shortName = o.str("shortName") ?: o.str("id")!!,
                language = o.str("languageEnglishName") ?: o.str("language") ?: "",
                rtl = o.str("textDirection") == "rtl",
                license = license,
            )
        }
    }

    /**
     * Downloads a whole translation (one JSON file, typically 3-10 MB) and stores it in user.db.
     * [onProgress] receives 0..1 for the download, then the import runs.
     */
    suspend fun install(item: CatalogItem, onProgress: (Float) -> Unit) = withContext(Dispatchers.IO) {
        val response: HttpResponse = http.get("$API/${item.id}/complete.json") {
            onDownload { sent, total -> if (total != null && total > 0) onProgress(sent.toFloat() / total) }
        }
        check(response.status.isSuccess()) { "Download failed: HTTP ${response.status.value}" }
        val bytes: ByteArray = response.body()
        onProgress(1f)
        val root = json.parseToJsonElement(bytes.decodeToString()).jsonObject

        user.transaction {
            userQ.deleteVerses(item.id)
            userQ.deleteBooks(item.id)
            userQ.insertTranslation(
                TranslationRow(
                    id = item.id, name = item.name, short_name = item.shortName, language = item.language,
                    direction = if (item.rtl) "rtl" else "ltr", has_strongs = 0, license = item.license,
                )
            )
            root["books"]!!.jsonArray.forEachIndexed { index, bookEl ->
                val b = bookEl.jsonObject
                val bookId = b.str("id")!!
                val chapters = b["chapters"]?.jsonArray ?: JsonArray(emptyList())
                userQ.insertBook(
                    BookRow(
                        translation_id = item.id, book_id = bookId,
                        ord = (b["order"]?.jsonPrimitive?.intOrNull ?: (index + 1)).toLong(),
                        name = b.str("name") ?: b.str("commonName") ?: bookId,
                        chapters = chapters.size.toLong(),
                    )
                )
                for (chEl in chapters) {
                    val ch = chEl.jsonObject["chapter"]?.jsonObject ?: continue
                    val chNum = ch["number"]?.jsonPrimitive?.intOrNull ?: continue
                    val verses = linkedMapOf<Int, StringBuilder>()
                    for (item2 in ch["content"]?.jsonArray ?: continue) {
                        val o = item2 as? JsonObject ?: continue
                        if (o.str("type") != "verse") continue
                        val n = o["number"]?.jsonPrimitive?.intOrNull ?: continue
                        val sb = verses.getOrPut(n) { StringBuilder() }
                        flattenVerse(o["content"], sb)
                    }
                    for ((n, sb) in verses) {
                        userQ.insertVerse(
                            VerseRow(item.id, bookId, chNum.toLong(), n.toLong(), tidy(sb.toString()), null)
                        )
                    }
                }
            }
        }
    }

    private fun flattenVerse(el: JsonElement?, sb: StringBuilder) {
        when (el) {
            is JsonArray -> el.forEach { flattenVerse(it, sb) }
            is JsonPrimitive -> if (el.isString) sb.append(el.content).append(' ')
            is JsonObject -> {
                el["text"]?.let { flattenVerse(it, sb) }
                if (el.containsKey("lineBreak")) sb.append(' ')
            }
            else -> {}
        }
    }

    private fun tidy(s: String) = s.replace(Regex("\\s+"), " ").replace(Regex(" ([,.;:!?’”)])"), "$1").trim()

    private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
}
