package com.deepbible

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.deepbible.data.BibleRepository
import com.deepbible.platform.PlatformBackHandler
import com.deepbible.ui.AppState
import com.deepbible.ui.AboutScreen
import com.deepbible.ui.BookmarksScreen
import com.deepbible.ui.BooksScreen
import com.deepbible.ui.SearchScreen
import com.deepbible.ui.CatalogScreen
import com.deepbible.ui.ReaderScreen
import com.deepbible.ui.Screen
import com.deepbible.ui.StudySheet
import com.deepbible.ui.TranslationsScreen

private val Light = lightColorScheme(
    primary = Color(0xFF7A4B1E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF3DFC6),
    onPrimaryContainer = Color(0xFF2C1600),
    secondary = Color(0xFF5E6B3A),
    secondaryContainer = Color(0xFFEADFCF),
    onSecondaryContainer = Color(0xFF3B2A16),
    background = Color(0xFFFBF7F0),
    surface = Color(0xFFFBF7F0),
    surfaceContainer = Color(0xFFF3EDE3),
    surfaceContainerLow = Color(0xFFF7F2EA),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFE9BE8C),
    onPrimary = Color(0xFF452B0B),
    primaryContainer = Color(0xFF5E3D19),
    onPrimaryContainer = Color(0xFFFFDDB8),
    secondary = Color(0xFFC3CF9A),
    secondaryContainer = Color(0xFF3D3226),
    onSecondaryContainer = Color(0xFFF1E0C8),
    background = Color(0xFF17130F),
    surface = Color(0xFF17130F),
    surfaceContainer = Color(0xFF231E19),
    surfaceContainerLow = Color(0xFF1D1914),
)

@Composable
fun App() = AppRoot()

/** [onReady] lets tests drive the app state; [dark] defaults to the system setting. */
@Composable
internal fun AppRoot(dark: Boolean = isSystemInDarkTheme(), onReady: (AppState) -> Unit = {}) {
    MaterialTheme(colorScheme = if (dark) Dark else Light) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            val scope = rememberCoroutineScope()
            var state by remember { mutableStateOf<AppState?>(null) }
            var error by remember { mutableStateOf<String?>(null) }

            LaunchedEffect(Unit) {
                try {
                    val s = AppState(BibleRepository.open(), scope)
                    s.init()
                    state = s
                    onReady(s)
                } catch (e: Throwable) {
                    e.printStackTrace()
                    error = e.message ?: e.toString()
                }
            }

            val s = state
            when {
                s != null -> Main(s)
                error != null -> Centered { Text("Could not open the Bible database:\n$error") }
                else -> Centered {
                    CircularProgressIndicator()
                    Text("Preparing your Bible…", Modifier.padding(top = 16.dp))
                }
            }
        }
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) = Box(Modifier.fillMaxSize(), Alignment.Center) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) { content() }
}

@Composable
private fun Main(state: AppState) {
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            state.message = null
        }
    }

    PlatformBackHandler(enabled = state.sheet != null || state.screen != Screen.Reader) {
        when {
            state.sheet != null -> state.sheet = null
            state.screen == Screen.Catalog -> state.screen = Screen.Translations
            else -> state.screen = Screen.Reader
        }
    }

    Box(Modifier.fillMaxSize()) {
        when (state.screen) {
            Screen.Reader -> ReaderScreen(state)
            Screen.Books -> BooksScreen(state)
            Screen.Translations -> TranslationsScreen(state)
            Screen.Catalog -> CatalogScreen(state)
            Screen.Search -> SearchScreen(state)
            Screen.Bookmarks -> BookmarksScreen(state)
            Screen.About -> AboutScreen(state)
        }
        state.sheet?.let { StudySheet(state, it) }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 72.dp))
    }
}
