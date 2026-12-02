package com.deepbible.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(state: AppState) {
    BackScaffold("Settings", onBack = null) { modifier ->
        Column(modifier.verticalScroll(rememberScrollState())) {
            Section("Appearance")
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                ThemeMode.entries.forEachIndexed { i, mode ->
                    SegmentedButton(
                        selected = state.theme == mode,
                        onClick = { state.changeTheme(mode) },
                        shape = SegmentedButtonDefaults.itemShape(i, ThemeMode.entries.size),
                    ) { Text(mode.name) }
                }
            }

            Section("Text size")
            Row(Modifier.padding(horizontal = 20.dp)) {
                Text("A", fontSize = 14.sp, modifier = Modifier.padding(top = 12.dp, end = 12.dp))
                Slider(
                    value = state.fontSize.toFloat(),
                    onValueChange = { state.setFont(it.roundToInt()) },
                    valueRange = 12f..34f,
                    steps = 10,
                    modifier = Modifier.weight(1f),
                )
                Text("A", fontSize = 26.sp, modifier = Modifier.padding(start = 12.dp, top = 4.dp))
            }
            Text(
                "In the beginning was the Word, and the Word was with God, and the Word was God.",
                fontFamily = FontFamily.Serif,
                fontSize = state.fontSize.sp,
                lineHeight = (state.fontSize * 1.6f).sp,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )

            Section("Library")
            Link("Bible versions", "${state.translations.size} installed · reading ${state.translation?.shortName}") {
                state.navigate(Screen.Translations)
            }
            Link("Get more versions", "1,500+ free translations in many languages") { state.navigate(Screen.Catalog) }

            Section("About")
            Link("About & credits", "Sources and licenses") { state.navigate(Screen.About) }
            val uri = LocalUriHandler.current
            Link("Privacy policy", "No account, no ads, no tracking") { uri.openUri(PRIVACY_URL) }
            Text(
                "Deep Bible 1.1 (3)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(20.dp),
            )
        }
    }
}

@Composable
private fun Section(title: String) {
    Text(
        title.uppercase(),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.secondary,
        modifier = Modifier.padding(start = 20.dp, top = 24.dp, bottom = 10.dp),
    )
}

@Composable
private fun Link(title: String, subtitle: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null) },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
        modifier = Modifier.clickable(onClick = onClick),
    )
    HorizontalDivider(Modifier.padding(horizontal = 16.dp))
}

const val PRIVACY_URL = "https://kaniobed28.github.io/deep-bible/privacy.html"
