package com.deepbible.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deepbible.data.Mark
import com.deepbible.data.Token
import com.deepbible.data.Verse
import com.deepbible.data.parseTagged

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(state: AppState) {
    val book = state.book ?: return
    val translation = state.translation ?: return
    val listState = rememberLazyListState()

    LaunchedEffect(state.openCount) {
        val focus = state.focusVerse
        val index = if (focus == null) 0 else state.verses.indexOfFirst { it.number == focus }.coerceAtLeast(0) + 1
        listState.scrollToItem((index - 1).coerceAtLeast(0))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    TextButton(onClick = { state.screen = Screen.Books }) {
                        Text(
                            "${book.name} ${state.chapter}",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Icon(Icons.Default.ArrowDropDown, null, tint = MaterialTheme.colorScheme.onSurface)
                    }
                },
                actions = {
                    TextButton(
                        onClick = { state.screen = Screen.Translations },
                        modifier = Modifier.padding(end = 4.dp),
                    ) {
                        Text(translation.shortName, fontWeight = FontWeight.Bold)
                        Icon(Icons.Default.ArrowDropDown, null)
                    }
                    IconButton(onClick = { state.screen = Screen.Search }) {
                        Icon(Icons.Default.Search, "Search")
                    }
                    MoreMenu(state)
                },
            )
        },
        bottomBar = {
            BottomAppBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                IconButton(onClick = state::prevChapter, enabled = state.hasPrev) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous chapter")
                }
                Text(
                    if (translation.hasStrongs) "Tap a word for the Greek / Hebrew"
                    else "Tap a verse for the Greek / Hebrew",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                )
                IconButton(onClick = state::nextChapter, enabled = state.hasNext) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next chapter")
                }
            }
        },
    ) { padding ->
        val dir = if (translation.rtl) LayoutDirection.Rtl else LayoutDirection.Ltr
        CompositionLocalProvider(LocalLayoutDirection provides dir) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    start = 20.dp, end = 20.dp,
                    top = padding.calculateTopPadding() + 8.dp,
                    bottom = padding.calculateBottomPadding() + 24.dp,
                ),
            ) {
                item {
                    Text(
                        if (state.chapter == 1) book.name else "Chapter ${state.chapter}",
                        style = MaterialTheme.typography.headlineSmall,
                        fontFamily = FontFamily.Serif,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                }
                if (state.verses.isEmpty()) {
                    item { Text("This chapter is empty in ${translation.shortName}.") }
                }
                itemsIndexed(state.verses, key = { _, v -> v.number }) { _, v ->
                    VerseText(
                        verse = v,
                        fontSize = state.fontSize,
                        highlighted = v.number == state.focusVerse,
                        mark = state.marks[v.number],
                        tagged = translation.hasStrongs,
                        onWord = { w -> state.sheet = Sheet.Word(w.text, w.strongs) },
                        onVerse = {
                            state.sheet = Sheet.VerseWords(book.id, book.name, state.chapter, v.number)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun MoreMenu(state: AppState) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.Default.MoreVert, "More") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text("Bookmarks & highlights") },
                leadingIcon = { Icon(Icons.Default.Star, null) },
                onClick = { open = false; state.screen = Screen.Bookmarks },
            )
            HorizontalDivider()
            DropdownMenuItem(text = { Text("Larger text") }, onClick = { state.changeFont(+2) })
            DropdownMenuItem(text = { Text("Smaller text") }, onClick = { state.changeFont(-2) })
            DropdownMenuItem(text = { Text("Text size: ${state.fontSize}") }, onClick = {}, enabled = false)
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text("About & credits") },
                leadingIcon = { Icon(Icons.Default.Info, null) },
                onClick = { open = false; state.screen = Screen.About },
            )
        }
    }
}

@Composable
private fun VerseText(
    verse: Verse,
    fontSize: Int,
    highlighted: Boolean,
    mark: Mark?,
    tagged: Boolean,
    onWord: (Token.Word) -> Unit,
    onVerse: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val wordStyles = TextLinkStyles(
        style = SpanStyle(color = colors.onSurface),
        pressedStyle = SpanStyle(background = colors.primaryContainer, color = colors.onPrimaryContainer),
        hoveredStyle = SpanStyle(background = colors.primaryContainer.copy(alpha = 0.6f)),
    )
    val text = buildAnnotatedString {
        withLink(LinkAnnotation.Clickable("verse", TextLinkStyles(SpanStyle(color = colors.primary))) { onVerse() }) {
            withStyle(
                SpanStyle(
                    color = colors.primary,
                    fontWeight = FontWeight.Bold,
                    fontSize = (fontSize * 0.62f).sp,
                    baselineShift = BaselineShift(0.35f),
                )
            ) { append("${verse.number} ") }
        }
        val t = verse.tagged
        if (tagged && t != null) {
            for (token in parseTagged(t)) when (token) {
                is Token.Text -> append(token.text)
                is Token.Word -> withLink(LinkAnnotation.Clickable("w", wordStyles) { onWord(token) }) {
                    append(token.text)
                }
            }
        } else {
            append(verse.text)
        }
        if (mark?.bookmarked == true) {
            withStyle(SpanStyle(color = colors.primary, fontSize = (fontSize * 0.8f).sp)) { append("  ★") }
        }
    }
    val highlightColor = mark?.highlight?.let { highlightColor(it) }
    val shape = RoundedCornerShape(6.dp)
    Text(
        text,
        style = TextStyle(
            fontFamily = FontFamily.Serif,
            fontSize = fontSize.sp,
            lineHeight = (fontSize * 1.65f).sp,
            color = colors.onSurface,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(shape)
            .then(if (highlightColor != null) Modifier.background(highlightColor) else Modifier)
            .then(if (highlighted) Modifier.background(colors.primaryContainer.copy(alpha = 0.5f)) else Modifier)
            .then(if (!tagged) Modifier.clickable(onClick = onVerse) else Modifier)
            .padding(horizontal = 4.dp, vertical = 2.dp),
    )
}
