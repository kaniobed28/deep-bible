package com.deepbible

import com.deepbible.data.BibleRepository
import com.deepbible.data.Token
import com.deepbible.data.parseTagged
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RepositoryTest {
    @Test
    fun endToEnd() = runBlocking {
        val repo = BibleRepository.open()
        val ts = repo.translations()
        println("translations: ${ts.map { it.id }}")
        assertTrue(ts.any { it.id == "KJV" && it.hasStrongs })

        val kjvBooks = repo.books("KJV")
        assertEquals(66, kjvBooks.size)

        val gen1 = repo.chapter("KJV", "GEN", 1)
        assertEquals(31, gen1.size)
        val words = parseTagged(gen1[0].tagged!!).filterIsInstance<Token.Word>()
        println("GEN 1:1 words: ${words.map { "${it.text}=${it.strongs}" }}")

        val lex = repo.lexicon(words.flatMap { it.strongs }.toSet())
        lex.values.forEach { println("  ${it.strong} ${it.lemma} ${it.translit} — ${it.gloss}") }
        assertTrue(lex.containsKey("H430"))

        val agape = repo.occurrenceCount("G26")
        val occ = repo.occurrences("G26", 5)
        println("G26 occurs in $agape verses; first: ${occ.map { "${it.bookName} ${it.chapter}:${it.verse}" }}")
        assertTrue(agape in 100..130)

        val cat = repo.catalog()
        println("catalog size ${cat.size}")
        val bsb = cat.first { it.id == "BSB" }
        var last = 0f
        val t0 = System.currentTimeMillis()
        repo.install(bsb) { last = it }
        println("installed BSB in ${System.currentTimeMillis() - t0} ms, progress=$last")
        val john3 = repo.chapter("BSB", "JHN", 3)
        println("BSB John 3:16: ${john3.first { it.number == 16 }.text}")
        println("BSB Gen 1:3: ${repo.chapter("BSB", "GEN", 1)[2].text}")
        println("BSB Ps 23:1: ${repo.chapter("BSB", "PSA", 23)[0].text}")
        assertEquals(66, repo.books("BSB").size)

        repo.deleteTranslation("BSB")
        assertTrue(repo.translations().none { it.id == "BSB" })
    }
}
