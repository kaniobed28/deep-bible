package com.deepbible.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

data class Ref(val bookId: String, val chapter: Int, val verse: Int)

/** Well-known verses, one per day in rotation. */
val VERSES_OF_THE_DAY = listOf(
    Ref("JHN", 3, 16), Ref("PSA", 23, 1), Ref("PRO", 3, 5), Ref("ISA", 40, 31), Ref("ROM", 8, 28),
    Ref("PHP", 4, 13), Ref("JER", 29, 11), Ref("MAT", 11, 28), Ref("PSA", 46, 1), Ref("JOS", 1, 9),
    Ref("ROM", 12, 2), Ref("GAL", 2, 20), Ref("EPH", 2, 8), Ref("HEB", 11, 1), Ref("1CO", 13, 4),
    Ref("2TI", 1, 7), Ref("PSA", 119, 105), Ref("ISA", 41, 10), Ref("MAT", 6, 33), Ref("JHN", 14, 6),
    Ref("ROM", 5, 8), Ref("1JN", 4, 19), Ref("PSA", 27, 1), Ref("LAM", 3, 22), Ref("MIC", 6, 8),
    Ref("JHN", 1, 1), Ref("GEN", 1, 1), Ref("PSA", 37, 4), Ref("PRO", 18, 10), Ref("ISA", 26, 3),
    Ref("MAT", 5, 9), Ref("JHN", 15, 13), Ref("ROM", 10, 9), Ref("2CO", 5, 17), Ref("PHP", 4, 6),
    Ref("COL", 3, 23), Ref("1TH", 5, 16), Ref("JAS", 1, 5), Ref("1PE", 5, 7), Ref("REV", 21, 4),
    Ref("PSA", 34, 8), Ref("DEU", 31, 8), Ref("NUM", 6, 24), Ref("ZEP", 3, 17), Ref("HAB", 3, 19),
    Ref("JHN", 8, 32), Ref("JHN", 11, 25), Ref("ROM", 15, 13), Ref("HEB", 13, 8), Ref("PSA", 121, 1),
    Ref("ISA", 53, 5), Ref("MAT", 28, 20), Ref("2CO", 12, 9), Ref("EPH", 3, 20), Ref("1JN", 1, 9),
    Ref("PSA", 51, 10), Ref("PRO", 16, 3), Ref("ECC", 3, 1), Ref("JOL", 2, 25), Ref("MRK", 10, 27),
)

/** Rich Greek/Hebrew words to explore, with the English they usually stand behind. */
val WORDS_OF_THE_DAY = listOf(
    "G26" to "love", "H2617" to "lovingkindness", "G5485" to "grace", "H7965" to "peace",
    "G4102" to "faith", "H7307" to "spirit", "G1680" to "hope", "H530" to "faithfulness",
    "G3056" to "word", "H8085" to "hear", "G1515" to "peace", "H1285" to "covenant",
    "G3340" to "repent", "H1288" to "bless", "G2222" to "life", "H571" to "truth",
    "G1391" to "glory", "H3519" to "glory", "G2098" to "gospel", "H3444" to "salvation",
    "G1343" to "righteousness", "H6664" to "righteousness", "G859" to "forgiveness", "H5315" to "soul",
    "G3875" to "Comforter", "H3820" to "heart", "G5463" to "rejoice", "H8451" to "law",
    "G40" to "holy", "H6944" to "holiness", "G4991" to "salvation", "H7725" to "return",
    "G1577" to "church", "H157" to "love", "G3824" to "regeneration", "H2580" to "grace",
)

@OptIn(ExperimentalTime::class)
fun dayIndex(): Int = (Clock.System.now().toEpochMilliseconds() / 86_400_000L).toInt()

fun verseOfTheDay(): Ref = VERSES_OF_THE_DAY[dayIndex().mod(VERSES_OF_THE_DAY.size)]
fun wordOfTheDay(): Pair<String, String> = WORDS_OF_THE_DAY[dayIndex().mod(WORDS_OF_THE_DAY.size)]

/** Open-book outline used for the Bible tab (not in material-icons-core). */
val BookIcon: ImageVector by lazy {
    ImageVector.Builder("Book", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = SolidColor(Color.Black)) {
            // left page
            moveTo(11f, 6.2f)
            curveTo(9.3f, 5.1f, 6.9f, 4.5f, 3f, 4.5f)
            lineTo(2f, 4.5f)
            lineTo(2f, 18.5f)
            lineTo(3f, 18.5f)
            curveTo(6.6f, 18.5f, 9.1f, 19.1f, 11f, 20.3f)
            close()
            // right page
            moveTo(13f, 6.2f)
            curveTo(14.7f, 5.1f, 17.1f, 4.5f, 21f, 4.5f)
            lineTo(22f, 4.5f)
            lineTo(22f, 18.5f)
            lineTo(21f, 18.5f)
            curveTo(17.4f, 18.5f, 14.9f, 19.1f, 13f, 20.3f)
            close()
        }
    }.build()
}
