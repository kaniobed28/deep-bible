package com.deepbible.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.deepbible.data.BibleRepository
import com.deepbible.data.Book
import com.deepbible.data.CORE_TRANSLATION
import com.deepbible.data.CatalogItem
import com.deepbible.data.Mark
import com.deepbible.data.Occurrence
import com.deepbible.data.TranslationInfo
import com.deepbible.data.Verse
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed interface Screen {
    data object Reader : Screen
    data object Books : Screen
    data object Translations : Screen
    data object Catalog : Screen
    data object Search : Screen
    data object Bookmarks : Screen
    data object About : Screen
}

/** What the bottom sheet is showing. */
sealed interface Sheet {
    /** One tapped word: its Strong's numbers. */
    data class Word(val english: String, val strongs: List<String>) : Sheet
    /** All original-language words of a verse. */
    data class VerseWords(val bookId: String, val bookName: String, val chapter: Int, val verse: Int) : Sheet
    /** Every verse where a Strong's number is used. */
    data class Occurrences(val strong: String) : Sheet
}

class AppState(val repo: BibleRepository, private val scope: CoroutineScope) {
    var screen by mutableStateOf<Screen>(Screen.Reader)
    var sheet by mutableStateOf<Sheet?>(null)

    var translations by mutableStateOf<List<TranslationInfo>>(emptyList())
        private set
    var translation by mutableStateOf<TranslationInfo?>(null)
        private set
    var books by mutableStateOf<List<Book>>(emptyList())
        private set
    var book by mutableStateOf<Book?>(null)
        private set
    var chapter by mutableStateOf(1)
        private set
    var verses by mutableStateOf<List<Verse>>(emptyList())
        private set
    /** Increments on every navigation so the reader re-scrolls even to the same chapter. */
    var openCount by mutableStateOf(0)
        private set
    /** Verse to scroll to and highlight after navigating (e.g. from an occurrence list). */
    var focusVerse by mutableStateOf<Int?>(null)

    /** Bookmarks/highlights of the open chapter, by verse number. */
    var marks by mutableStateOf<Map<Int, Mark>>(emptyMap())
        private set

    // search
    var searchQuery by mutableStateOf("")
    var searchResults by mutableStateOf<List<Occurrence>?>(null)
        private set
    var searchCount by mutableStateOf(0L)
        private set
    var searching by mutableStateOf(false)
        private set

    var fontSize by mutableStateOf(repo.setting("font_size")?.toIntOrNull() ?: 18)
        private set

    // catalog
    var catalog by mutableStateOf<List<CatalogItem>?>(null)
        private set
    var catalogError by mutableStateOf<String?>(null)
        private set
    /** translation id -> download progress 0..1 */
    val installing = mutableStateMapOf<String, Float>()
    var message by mutableStateOf<String?>(null)

    suspend fun init() {
        translations = repo.translations()
        val tId = repo.setting("translation") ?: CORE_TRANSLATION
        val t = translations.firstOrNull { it.id == tId } ?: translations.first { it.id == CORE_TRANSLATION }
        selectTranslation(
            t,
            bookId = repo.setting("book") ?: "GEN",
            chapter = repo.setting("chapter")?.toIntOrNull() ?: 1,
        )
    }

    suspend fun selectTranslation(t: TranslationInfo, bookId: String? = book?.id, chapter: Int = this.chapter) {
        translation = t
        books = repo.books(t.id)
        val b = books.firstOrNull { it.id == bookId } ?: books.first()
        open(b, chapter.coerceIn(1, b.chapters))
        repo.putSetting("translation", t.id)
    }

    suspend fun open(b: Book, ch: Int, verse: Int? = null) {
        val t = translation ?: return
        book = b
        chapter = ch
        verses = repo.chapter(t.id, b.id, ch)
        marks = repo.marks(b.id, ch)
        focusVerse = verse
        openCount++
        repo.putSetting("book", b.id)
        repo.putSetting("chapter", ch.toString())
    }

    fun go(b: Book, ch: Int, verse: Int? = null) = scope.launch { open(b, ch, verse) }

    /** Jump to a reference coming from the KJV (occurrence list) within the current translation. */
    fun goToRef(bookId: String, ch: Int, verse: Int) = scope.launch {
        val b = books.firstOrNull { it.id == bookId }
        if (b == null) {
            message = "This book is not in ${translation?.shortName}"
            return@launch
        }
        sheet = null
        screen = Screen.Reader
        open(b, ch.coerceIn(1, b.chapters), verse)
    }

    fun nextChapter() {
        val b = book ?: return
        if (chapter < b.chapters) go(b, chapter + 1)
        else books.getOrNull(books.indexOf(b) + 1)?.let { go(it, 1) }
    }

    fun prevChapter() {
        val b = book ?: return
        if (chapter > 1) go(b, chapter - 1)
        else books.getOrNull(books.indexOf(b) - 1)?.let { go(it, it.chapters) }
    }

    val hasNext get() = book?.let { chapter < it.chapters || books.lastOrNull() != it } ?: false
    val hasPrev get() = book?.let { chapter > 1 || books.firstOrNull() != it } ?: false

    fun search() {
        val t = translation ?: return
        val q = searchQuery.trim()
        if (q.length < 2) return
        searching = true
        scope.launch {
            try {
                val (count, list) = repo.search(t.id, q)
                searchCount = count
                searchResults = list
            } finally {
                searching = false
            }
        }
    }

    fun clearSearchResults() {
        searchResults = null
        searchCount = 0
    }

    fun markOf(verse: Int): Mark? = marks[verse]

    private val markLock = Mutex()

    private fun updateMark(verse: Int, change: (Mark) -> Mark) = scope.launch {
        // Serialized so quick taps (bookmark + colour) never overwrite each other.
        markLock.withLock {
            val b = book ?: return@withLock
            val old = marks[verse] ?: Mark(b.id, chapter, verse, null, false)
            repo.saveMark(change(old))
            marks = repo.marks(b.id, chapter)
        }
    }

    fun toggleBookmark(verse: Int) = updateMark(verse) { it.copy(bookmarked = !it.bookmarked) }
    fun setHighlight(verse: Int, color: Int?) = updateMark(verse) { it.copy(highlight = color) }

    /** Open a bookmark or search result in the current translation. */
    fun openRef(bookId: String, ch: Int, verse: Int) = goToRef(bookId, ch, verse)

    fun changeFont(delta: Int) {
        fontSize = (fontSize + delta).coerceIn(12, 34)
        repo.putSetting("font_size", fontSize.toString())
    }

    fun choose(t: TranslationInfo) = scope.launch {
        selectTranslation(t)
        screen = Screen.Reader
    }

    fun delete(t: TranslationInfo) = scope.launch {
        repo.deleteTranslation(t.id)
        translations = repo.translations()
        if (translation?.id == t.id) selectTranslation(translations.first { it.id == CORE_TRANSLATION })
    }

    fun loadCatalog() {
        if (catalog != null) return
        catalogError = null
        scope.launch {
            try {
                catalog = repo.catalog().sortedWith(
                    compareBy<CatalogItem> { it.language != "English" }.thenBy { it.language }.thenBy { it.englishName }
                )
            } catch (e: Throwable) {
                catalogError = e.message ?: "Could not load the list of versions"
            }
        }
    }

    fun retryCatalog() {
        catalog = null
        loadCatalog()
    }

    fun install(item: CatalogItem) {
        if (installing.containsKey(item.id)) return
        installing[item.id] = 0f
        scope.launch {
            try {
                repo.install(item) { p -> installing[item.id] = p }
                translations = repo.translations()
                message = "${item.shortName} installed"
            } catch (e: Throwable) {
                message = "Could not install ${item.shortName}: ${e.message}"
            } finally {
                installing.remove(item.id)
            }
        }
    }
}
