package com.deepbible.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deepbible.data.LexEntry
import com.deepbible.platform.shareText

private data class DailyVerse(val ref: Ref, val title: String, val text: String)
private data class RecentMark(val ref: Ref, val title: String, val text: String)

@Composable
fun HomeScreen(state: AppState) {
    val t = state.translation ?: return
    val votd by produceState<DailyVerse?>(null, t.id) {
        val r = verseOfTheDay()
        value = DailyVerse(
            r, "${state.repo.bookName(t.id, r.bookId)} ${r.chapter}:${r.verse}",
            state.repo.verseText(t.id, r.bookId, r.chapter, r.verse) ?: "",
        )
    }
    val (wordStrong, wordEnglish) = wordOfTheDay()
    val word by produceState<LexEntry?>(null, wordStrong) { value = state.repo.lexicon(listOf(wordStrong))[wordStrong] }
    val recent by produceState<List<RecentMark>>(emptyList(), t.id, state.marksVersion) {
        value = state.repo.allMarks().take(3).map { m ->
            RecentMark(
                Ref(m.bookId, m.chapter, m.verse),
                "${state.repo.bookName(t.id, m.bookId)} ${m.chapter}:${m.verse}",
                state.repo.verseText(t.id, m.bookId, m.chapter, m.verse) ?: "",
            )
        }
    }

    LazyColumn(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(Modifier.padding(horizontal = 4.dp, vertical = 4.dp)) {
                Text(
                    "Deep Bible",
                    style = MaterialTheme.typography.headlineLarge,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    "Read deeper — in the original Greek and Hebrew",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Continue reading
        item {
            val b = state.book
            HomeCard(onClick = { state.navigate(Screen.Reader) }) {
                Label("Continue reading")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${b?.name ?: ""} ${state.chapter}",
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = FontFamily.Serif,
                        )
                        Text(t.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    FilledTonalButton(onClick = { state.navigate(Screen.Reader) }) {
                        Text("Read")
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
                    }
                }
            }
        }

        // Verse of the day
        item {
            val v = votd
            HomeCard(
                container = MaterialTheme.colorScheme.primaryContainer,
                onClick = v?.let { { state.goToRef(it.ref.bookId, it.ref.chapter, it.ref.verse) } },
            ) {
                Label("Verse of the day", MaterialTheme.colorScheme.onPrimaryContainer)
                if (v != null) {
                    Text(
                        v.text,
                        fontFamily = FontFamily.Serif,
                        fontSize = 20.sp,
                        lineHeight = 30.sp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(vertical = 6.dp),
                    )
                    Text(
                        "— ${v.title} (${t.shortName})",
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = {
                            state.sheet = Sheet.VerseWords(v.ref.bookId, v.title.substringBeforeLast(' '), v.ref.chapter, v.ref.verse)
                        }) { Text("Original words") }
                        TextButton(onClick = { shareText("${v.text}\n— ${v.title} (${t.shortName})") }) {
                            Icon(Icons.Default.Share, null)
                            Text("  Share")
                        }
                    }
                }
            }
        }

        // Word of the day
        item {
            val w = word
            HomeCard(onClick = { state.sheet = Sheet.Word(wordEnglish, listOf(wordStrong)) }) {
                Label("Word of the day")
                if (w != null) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(w.lemma, fontSize = 36.sp, fontFamily = FontFamily.Serif, color = MaterialTheme.colorScheme.primary)
                        Text(
                            "  ${w.translit.orEmpty()}",
                            fontStyle = FontStyle.Italic,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(bottom = 6.dp),
                        )
                    }
                    Text(
                        "${w.language} · ${w.strong} · often “$wordEnglish”",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    w.definition?.let {
                        Text(
                            it.trim().replaceFirstChar { c -> c.uppercase() },
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    Text(
                        "Tap to explore →",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }

        // Shortcuts
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = { state.navigate(Screen.Books) }, label = { Text("Books") })
                AssistChip(onClick = { state.navigate(Screen.Search) }, label = { Text("Search") })
                AssistChip(onClick = { state.navigate(Screen.Translations) }, label = { Text("Versions") })
            }
        }

        // Recently saved
        if (recent.isNotEmpty()) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Label("Recently saved", modifier = Modifier.weight(1f).padding(start = 4.dp))
                    TextButton(onClick = { state.navigate(Screen.Bookmarks) }) { Text("See all") }
                }
            }
            items(recent) { r ->
                HomeCard(onClick = { state.goToRef(r.ref.bookId, r.ref.chapter, r.ref.verse) }) {
                    Text(r.title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text(r.text, fontFamily = FontFamily.Serif, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun Label(
    text: String,
    color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.secondary,
    modifier: Modifier = Modifier,
) = Text(
    text.uppercase(),
    style = MaterialTheme.typography.labelMedium,
    fontWeight = FontWeight.Bold,
    letterSpacing = 1.2.sp,
    color = color,
    modifier = modifier.padding(bottom = 6.dp),
)

@Composable
private fun HomeCard(
    container: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.surfaceContainer,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = container),
        modifier = Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        Column(Modifier.padding(18.dp)) { content() }
    }
    Spacer(Modifier.height(0.dp))
}
