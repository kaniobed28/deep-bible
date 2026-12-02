package com.deepbible.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.deepbible.data.Mark

/** Highlight colours (translucent so text stays readable in light and dark mode). */
val HIGHLIGHT_COLORS = listOf(
    Color(0x66F5D04C), // yellow
    Color(0x5582C77E), // green
    Color(0x557FB2E5), // blue
    Color(0x55E58FB4), // pink
)

fun highlightColor(index: Int): Color = HIGHLIGHT_COLORS.getOrElse(index) { HIGHLIGHT_COLORS[0] }

// ---- search -------------------------------------------------------------------

@Composable
fun SearchScreen(state: AppState) {
    val t = state.translation ?: return
    BackScaffold("Search ${t.shortName}", onBack = null) { modifier ->
        Column(modifier) {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = { state.searchQuery = it },
                placeholder = { Text("Word or phrase, e.g. born again") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, null) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { state.search() }),
                trailingIcon = {
                    IconButton(onClick = { state.search() }) { Text("Go", color = MaterialTheme.colorScheme.primary) }
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )
            val results = state.searchResults
            when {
                state.searching -> Box(Modifier.fillMaxWidth().padding(32.dp), Alignment.Center) {
                    CircularProgressIndicator()
                }
                results == null -> Text(
                    "Searches the whole Bible in ${t.shortName}.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(20.dp),
                )
                results.isEmpty() -> Text("No verses found.", Modifier.padding(20.dp))
                else -> {
                    Text(
                        if (state.searchCount > results.size) "${state.searchCount} verses (showing first ${results.size})"
                        else "${state.searchCount} verses",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                    )
                    val q = state.searchQuery.trim()
                    LazyColumn {
                        items(results) { r ->
                            Column(
                                Modifier.fillMaxWidth()
                                    .clickable { state.openRef(r.bookId, r.chapter, r.verse) }
                                    .padding(horizontal = 20.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    "${r.bookName} ${r.chapter}:${r.verse}",
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(highlightMatches(r.text, q), fontFamily = FontFamily.Serif)
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun highlightMatches(text: String, q: String) = buildAnnotatedString {
    if (q.isEmpty()) { append(text); return@buildAnnotatedString }
    val style = SpanStyle(background = HIGHLIGHT_COLORS[0], fontWeight = FontWeight.Bold)
    var i = 0
    while (i < text.length) {
        val j = text.indexOf(q, i, ignoreCase = true)
        if (j < 0) { append(text.substring(i)); break }
        append(text.substring(i, j))
        withStyle(style) { append(text.substring(j, j + q.length)) }
        i = j + q.length
    }
}

// ---- bookmarks + highlights ---------------------------------------------------

private data class MarkRow(val mark: Mark, val title: String, val text: String)

@Composable
fun BookmarksScreen(state: AppState) {
    val tId = state.translation?.id ?: return
    val rows by produceState<List<MarkRow>?>(null, tId, state.marksVersion) {
        state.marksVersion // reload when marks change
        value = state.repo.allMarks().map { m ->
            MarkRow(
                m,
                "${state.repo.bookName(tId, m.bookId)} ${m.chapter}:${m.verse}",
                state.repo.verseText(tId, m.bookId, m.chapter, m.verse) ?: "",
            )
        }
    }
    BackScaffold("Saved verses", onBack = null) { modifier ->
        val list = rows
        when {
            list == null -> Box(modifier, Alignment.Center) { CircularProgressIndicator() }
            list.isEmpty() -> Column(modifier.padding(24.dp)) {
                Text("Nothing saved yet.", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Tap a verse number while reading to bookmark or highlight it.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            else -> LazyColumn(modifier) {
                items(list) { r ->
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable { state.openRef(r.mark.bookId, r.mark.chapter, r.mark.verse) }
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            Modifier.padding(top = 4.dp).size(14.dp).background(
                                r.mark.highlight?.let { highlightColor(it).copy(alpha = 1f) }
                                    ?: MaterialTheme.colorScheme.surfaceContainer,
                                CircleShape,
                            )
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                r.title + if (r.mark.bookmarked) "  ★" else "",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(r.text, fontFamily = FontFamily.Serif, maxLines = 3)
                        }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

// ---- about ----------------------------------------------------------------------

@Composable
fun AboutScreen(state: AppState) {
    BackScaffold("About & credits", onBack = { state.back() }) { modifier ->
        Column(modifier.verticalScroll(rememberScrollState()).padding(20.dp)) {
            Text("Deep Bible", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
            Text("Read the Bible and see the Greek and Hebrew behind every word.")
            Credit(
                "King James Version with Strong's numbers",
                "Public domain. Text and word tagging from eBible.org (eng-kjv2006).",
            )
            Credit(
                "Strong's Greek & Hebrew dictionaries",
                "From James Strong's Exhaustive Concordance (1890). Digital edition © Open Scriptures " +
                    "(github.com/openscriptures/strongs), licensed CC BY-SA. Greek XML by Ulrik Petersen; " +
                    "Hebrew data by David Instone-Brewer and David Troidl.",
            )
            Credit(
                "Downloadable Bible versions",
                "Provided free by the Free Use Bible API (bible.helloao.org). Each version keeps its own " +
                    "license, shown in the download list. Some may be used for non-commercial purposes only.",
            )
            val uri = LocalUriHandler.current
            TextButton(onClick = { uri.openUri(PRIVACY_URL) }, modifier = Modifier.padding(top = 12.dp)) {
                Text("Privacy policy")
            }
            Credit(
                "Original words in other versions",
                "Other versions show the Greek and Hebrew matched through the KJV's Strong's tagging, " +
                    "so the alignment is by verse rather than exact word.",
            )
        }
    }
}

@Composable
private fun Credit(title: String, body: String) {
    Spacer(Modifier.height(20.dp))
    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
