package com.deepbible

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.ui.graphics.vector.ImageVector
import com.deepbible.platform.SystemBarsAppearance
import com.deepbible.ui.BookIcon
import com.deepbible.ui.HomeScreen
import com.deepbible.ui.SettingsScreen
import com.deepbible.ui.ThemeMode
import com.deepbible.ui.isTab
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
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

/** [onReady] lets tests drive the app state; [forceDark] overrides the theme (tests). */
@Composable
internal fun AppRoot(forceDark: Boolean? = null, onReady: (AppState) -> Unit = {}) {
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

    val systemDark = isSystemInDarkTheme()
    val dark = forceDark ?: when (state?.theme) {
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
        else -> systemDark
    }
    SystemBarsAppearance(dark)

    MaterialTheme(colorScheme = if (dark) Dark else Light) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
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

private data class Tab(val screen: Screen, val label: String, val icon: ImageVector)

private val tabItems = listOf(
    Tab(Screen.Home, "Home", Icons.Default.Home),
    Tab(Screen.Reader, "Bible", BookIcon),
    Tab(Screen.Search, "Search", Icons.Default.Search),
    Tab(Screen.Bookmarks, "Saved", Icons.Default.Star),
    Tab(Screen.Settings, "Settings", Icons.Default.Settings),
)

@Composable
private fun Main(state: AppState) {
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            state.message = null
        }
    }

    PlatformBackHandler(enabled = state.sheet != null || state.canGoBack) {
        if (state.sheet != null) state.sheet = null else state.back()
    }

    Scaffold(
        bottomBar = {
            if (state.screen.isTab) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    for (tab in tabItems) {
                        NavigationBarItem(
                            selected = state.screen == tab.screen,
                            onClick = { state.navigate(tab.screen) },
                            icon = { Icon(tab.icon, tab.label) },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())) {
            when (state.screen) {
                Screen.Home -> HomeScreen(state)
                Screen.Reader -> ReaderScreen(state)
                Screen.Books -> BooksScreen(state)
                Screen.Translations -> TranslationsScreen(state)
                Screen.Catalog -> CatalogScreen(state)
                Screen.Search -> SearchScreen(state)
                Screen.Bookmarks -> BookmarksScreen(state)
                Screen.Settings -> SettingsScreen(state)
                Screen.About -> AboutScreen(state)
            }
        }
    }
    state.sheet?.let { StudySheet(state, it) }
}
