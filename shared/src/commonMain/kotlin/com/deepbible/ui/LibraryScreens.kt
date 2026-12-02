package com.deepbible.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.deepbible.data.Book
import com.deepbible.data.CatalogItem
import com.deepbible.data.TranslationInfo

private val NEW_TESTAMENT = setOf(
    "MAT", "MRK", "LUK", "JHN", "ACT", "ROM", "1CO", "2CO", "GAL", "EPH", "PHP", "COL", "1TH", "2TH",
    "1TI", "2TI", "TIT", "PHM", "HEB", "JAS", "1PE", "2PE", "1JN", "2JN", "3JN", "JUD", "REV",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BackScaffold(title: String, onBack: (() -> Unit)?, content: @Composable (Modifier) -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
            )
        },
        // Tab screens sit above the app's bottom bar, which already handles the navigation-bar inset.
        contentWindowInsets = if (onBack == null) WindowInsets.statusBars else ScaffoldDefaults.contentWindowInsets,
    ) { padding -> content(Modifier.padding(padding).fillMaxSize()) }
}

// ---- book + chapter picker ----------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BooksScreen(state: AppState) {
    var expanded by remember { mutableStateOf(state.book?.id) }
    val listState = rememberLazyListState()
    LaunchedEffect(Unit) {
        val i = state.books.indexOfFirst { it.id == state.book?.id }
        if (i > 2) listState.scrollToItem(i - 1)
    }
    BackScaffold("Books", onBack = { state.back() }) { modifier ->
        LazyColumn(modifier, state = listState) {
            var lastSection: String? = null
            for (b in state.books) {
                val section = when {
                    b.id in NEW_TESTAMENT -> "New Testament"
                    b.ord <= 39 -> "Old Testament"
                    else -> "Other books"
                }
                if (section != lastSection) {
                    lastSection = section
                    item(key = "h-$section") {
                        Text(
                            section.uppercase(),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(start = 20.dp, top = 20.dp, bottom = 6.dp),
                        )
                    }
                }
                item(key = b.id) {
                    BookRow(
                        book = b,
                        isCurrent = b.id == state.book?.id,
                        expanded = expanded == b.id,
                        currentChapter = state.chapter,
                        onToggle = { expanded = if (expanded == b.id) null else b.id },
                        onChapter = { ch ->
                            state.go(b, ch)
                            state.navigate(Screen.Reader)
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BookRow(
    book: Book,
    isCurrent: Boolean,
    expanded: Boolean,
    currentChapter: Int,
    onToggle: () -> Unit,
    onChapter: (Int) -> Unit,
) {
    Column {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                book.name,
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
            Text("${book.chapters}", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (expanded) {
            FlowRow(
                Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (ch in 1..book.chapters) {
                    val selected = isCurrent && ch == currentChapter
                    if (selected) {
                        Button(onClick = { onChapter(ch) }, modifier = Modifier.size(52.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) { Text("$ch") }
                    } else {
                        FilledTonalButton(onClick = { onChapter(ch) }, modifier = Modifier.size(52.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) { Text("$ch") }
                    }
                }
            }
        }
        HorizontalDivider()
    }
}

// ---- installed translations ---------------------------------------------------

@Composable
fun TranslationsScreen(state: AppState) {
    var confirmDelete by remember { mutableStateOf<TranslationInfo?>(null) }
    BackScaffold("Bible versions", onBack = { state.back() }) { modifier ->
        Column(modifier) {
            LazyColumn(Modifier.weight(1f)) {
                items(state.translations, key = { it.id }) { t ->
                    ListItem(
                        modifier = Modifier.clickable { state.choose(t) },
                        leadingContent = { RadioButton(selected = t.id == state.translation?.id, onClick = { state.choose(t) }) },
                        headlineContent = { Text(t.shortName, fontWeight = FontWeight.Bold) },
                        supportingContent = {
                            Text(
                                buildString {
                                    append(t.name)
                                    if (t.hasStrongs) append("\nTap any word for Greek / Hebrew")
                                    else append("\nTap a verse for Greek / Hebrew")
                                    if (t.builtin) append(" · built in")
                                }
                            )
                        },
                        trailingContent = {
                            if (!t.builtin) IconButton(onClick = { confirmDelete = t }) {
                                Icon(Icons.Default.Delete, "Remove ${t.shortName}")
                            }
                        },
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
                    )
                }
            }
            Button(
                onClick = { state.navigate(Screen.Catalog) },
                modifier = Modifier.fillMaxWidth().padding(16.dp),
            ) {
                Icon(Icons.Default.Add, null)
                Text("  Get more versions")
            }
        }
    }
    confirmDelete?.let { t ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Remove ${t.shortName}?") },
            text = { Text("${t.name} will be deleted from this device. You can download it again later.") },
            confirmButton = { TextButton(onClick = { state.delete(t); confirmDelete = null }) { Text("Remove") } },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Cancel") } },
        )
    }
}

// ---- downloadable catalog -----------------------------------------------------

@Composable
fun CatalogScreen(state: AppState) {
    LaunchedEffect(Unit) { state.loadCatalog() }
    var query by remember { mutableStateOf("") }
    val installedIds = state.translations.map { it.id }.toSet()

    BackScaffold("Get more versions", onBack = { state.back() }) { modifier ->
        Column(modifier) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                placeholder = { Text("Search by name or language") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )
            val all = state.catalog
            when {
                state.catalogError != null -> Column(Modifier.padding(24.dp)) {
                    Text("Couldn't load the list: ${state.catalogError}")
                    TextButton(onClick = state::retryCatalog) { Text("Try again") }
                }
                all == null -> Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                }
                else -> {
                    val q = query.trim()
                    val filtered = if (q.isEmpty()) all else all.filter {
                        it.englishName.contains(q, true) || it.name.contains(q, true) ||
                            it.shortName.contains(q, true) || it.language.contains(q, true)
                    }
                    Text(
                        "${filtered.size} versions · free from bible.helloao.org",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                    )
                    LazyColumn {
                        items(filtered, key = { it.id }) { item ->
                            CatalogRow(item, installed = item.id in installedIds, progress = state.installing[item.id]) {
                                state.install(item)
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
private fun CatalogRow(item: CatalogItem, installed: Boolean, progress: Float?, onInstall: () -> Unit) {
    ListItem(
        headlineContent = { Text(item.englishName, fontWeight = FontWeight.SemiBold) },
        supportingContent = {
            Text(
                listOfNotNull(
                    item.name.takeIf { it != item.englishName },
                    "${item.language} · ${item.shortName} · ${item.license}",
                ).joinToString("\n")
            )
        },
        trailingContent = {
            when {
                installed -> Text("Installed", color = MaterialTheme.colorScheme.secondary)
                progress != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                    if (progress < 1f) CircularProgressIndicator(progress = { progress }, modifier = Modifier.size(28.dp))
                    else CircularProgressIndicator(Modifier.size(28.dp))
                }
                else -> FilledTonalButton(onClick = onInstall) { Text("Install") }
            }
        },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
    )
}
