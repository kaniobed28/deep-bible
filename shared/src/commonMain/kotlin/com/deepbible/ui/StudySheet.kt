package com.deepbible.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.TextButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deepbible.data.LexEntry
import com.deepbible.data.Mark
import com.deepbible.platform.shareText
import com.deepbible.data.Occurrence
import com.deepbible.data.Token
import com.deepbible.data.Verse
import com.deepbible.data.parseTagged

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudySheet(state: AppState, sheet: Sheet) {
    ModalBottomSheet(
        onDismissRequest = { state.sheet = null },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = sheet is Sheet.Occurrences),
    ) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            when (sheet) {
                is Sheet.Word -> WordContent(state, sheet)
                is Sheet.VerseWords -> VerseWordsContent(state, sheet)
                is Sheet.Occurrences -> OccurrencesContent(state, sheet)
            }
        }
    }
}

// ---- one word ---------------------------------------------------------------

@Composable
private fun WordContent(state: AppState, sheet: Sheet.Word) {
    val entries by produceState<Map<String, LexEntry>?>(null, sheet) { value = state.repo.lexicon(sheet.strongs) }
    Text("“${sheet.english}”", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(8.dp))
    val map = entries ?: return Loading()
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items(sheet.strongs) { s ->
            val e = map[s]
            if (e == null) Text("No dictionary entry for $s") else LexCard(state, e)
        }
    }
}

@Composable
private fun LexCard(state: AppState, e: LexEntry) {
    val count by produceState<Long?>(null, e.strong) { value = state.repo.occurrenceCount(e.strong) }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    e.lemma,
                    fontSize = 34.sp,
                    fontFamily = FontFamily.Serif,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "${e.language} · ${e.strong}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            val sound = listOfNotNull(e.translit, e.pronunciation?.let { "($it)" }).joinToString("  ")
            if (sound.isNotBlank()) Text(sound, fontStyle = FontStyle.Italic, style = MaterialTheme.typography.titleMedium)

            Field("Meaning", e.definition)
            Field("KJV translates it as", e.kjvUsage)
            Field("Origin", e.derivation)

            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = { state.sheet = Sheet.Occurrences(e.strong) }, enabled = (count ?: 0) > 0) {
                Text(count?.let { "Show all $it verses with this word" } ?: "Counting verses…")
            }
        }
    }
}

@Composable
private fun Field(label: String, value: String?) {
    if (value.isNullOrBlank()) return
    Spacer(Modifier.height(10.dp))
    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(value.trim(), style = MaterialTheme.typography.bodyMedium)
}

// ---- whole verse ------------------------------------------------------------

private data class VerseWordsData(val verse: Verse?, val lex: Map<String, LexEntry>)

@Composable
private fun VerseWordsContent(state: AppState, sheet: Sheet.VerseWords) {
    val data by produceState<VerseWordsData?>(null, sheet) {
        val v = state.repo.taggedVerse(sheet.bookId, sheet.chapter, sheet.verse)
        val strongs = v?.tagged?.let { t -> parseTagged(t).filterIsInstance<Token.Word>().flatMap { it.strongs } }.orEmpty()
        value = VerseWordsData(v, state.repo.lexicon(strongs.toSet()))
    }
    Text(
        "${sheet.bookName} ${sheet.chapter}:${sheet.verse}",
        style = MaterialTheme.typography.titleLarge,
    )
    VerseActions(state, sheet)
    HorizontalDivider()
    Spacer(Modifier.height(12.dp))
    Text(
        "Original-language words",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.secondary,
    )
    Spacer(Modifier.height(8.dp))
    val d = data ?: return Loading()
    val tagged = d.verse?.tagged
    if (tagged == null) {
        Text("Greek / Hebrew data isn't available for this verse (only the 66 books of the Protestant canon are tagged).")
        return
    }
    val words = parseTagged(tagged).filterIsInstance<Token.Word>()
    if (state.translation?.hasStrongs != true) {
        Text(
            "Matched through the KJV, which is tagged word-by-word with Strong's numbers:",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(d.verse.text, fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, modifier = Modifier.padding(vertical = 6.dp))
    }
    LazyColumn(Modifier.heightIn(max = 560.dp)) {
        items(words) { w ->
            Row(
                Modifier.fillMaxWidth()
                    .clickable { state.sheet = Sheet.Word(w.text, w.strongs) }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(w.text, Modifier.weight(0.32f), fontWeight = FontWeight.SemiBold)
                Column(Modifier.weight(0.68f)) {
                    for (s in w.strongs) {
                        val e = d.lex[s] ?: continue
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(e.lemma, fontSize = 22.sp, fontFamily = FontFamily.Serif, color = MaterialTheme.colorScheme.primary)
                            Text(
                                "  ${e.translit.orEmpty()}",
                                fontStyle = FontStyle.Italic,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        Text(
                            "${e.strong} · ${e.gloss}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            HorizontalDivider()
        }
    }
}

@Composable
private fun VerseActions(state: AppState, sheet: Sheet.VerseWords) {
    val mark by produceState<Mark?>(null, sheet, state.marksVersion) {
        value = state.repo.marks(sheet.bookId, sheet.chapter)[sheet.verse]
    }
    val text by produceState<String?>(null, sheet, state.translation) {
        value = state.translation?.let { state.repo.verseText(it.id, sheet.bookId, sheet.chapter, sheet.verse) }
    }
    val shareable = text?.let { "$it\n— ${sheet.bookName} ${sheet.chapter}:${sheet.verse} (${state.translation?.shortName})" }
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    Row(
        Modifier.fillMaxWidth().padding(top = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        FilterChip(
            selected = mark?.bookmarked == true,
            onClick = { state.toggleBookmark(sheet.bookId, sheet.chapter, sheet.verse) },
            label = { Text(if (mark?.bookmarked == true) "★ Saved" else "☆ Save") },
        )
        HIGHLIGHT_COLORS.forEachIndexed { i, c ->
            val selected = mark?.highlight == i
            Box(
                Modifier.size(30.dp)
                    .clip(CircleShape)
                    .background(c.copy(alpha = 1f))
                    .then(
                        if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                        else Modifier
                    )
                    .clickable {
                        state.setHighlight(sheet.bookId, sheet.chapter, sheet.verse, if (selected) null else i)
                    }
            )
        }
    }
    Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
        TextButton(onClick = { state.goToRef(sheet.bookId, sheet.chapter, sheet.verse) }) { Text("Open") }
        TextButton(enabled = shareable != null, onClick = {
            clipboard.setText(AnnotatedString(shareable!!))
            state.message = "Verse copied"
        }) { Text("Copy") }
        TextButton(enabled = shareable != null, onClick = { shareText(shareable!!) }) { Text("Share") }
    }
}

// ---- occurrences ------------------------------------------------------------

@Composable
private fun OccurrencesContent(state: AppState, sheet: Sheet.Occurrences) {
    val lex by produceState<LexEntry?>(null, sheet) { value = state.repo.lexicon(listOf(sheet.strong))[sheet.strong] }
    val list by produceState<List<Occurrence>?>(null, sheet) { value = state.repo.occurrences(sheet.strong) }
    val count by produceState<Long?>(null, sheet) { value = state.repo.occurrenceCount(sheet.strong) }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(lex?.lemma ?: sheet.strong, fontSize = 28.sp, fontFamily = FontFamily.Serif, color = MaterialTheme.colorScheme.primary)
        Text("  ${lex?.translit.orEmpty()}  ·  ${sheet.strong}", style = MaterialTheme.typography.titleSmall)
    }
    Text(
        count?.let { c -> if (c > 300) "$c verses (showing first 300)" else "$c verses" } ?: "",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.secondary,
    )
    Spacer(Modifier.height(8.dp))
    val items = list ?: return Loading()
    LazyColumn {
        items(items) { o ->
            Column(
                Modifier.fillMaxWidth()
                    .clickable { state.goToRef(o.bookId, o.chapter, o.verse) }
                    .padding(vertical = 10.dp)
            ) {
                Text("${o.bookName} ${o.chapter}:${o.verse}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text(o.text, fontFamily = FontFamily.Serif, style = MaterialTheme.typography.bodyMedium)
            }
            HorizontalDivider()
        }
    }
}

@Composable
private fun Loading() = Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    CircularProgressIndicator()
}
