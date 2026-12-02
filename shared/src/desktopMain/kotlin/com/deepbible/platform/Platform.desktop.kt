package com.deepbible.platform

import androidx.compose.runtime.Composable
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import java.io.File
import java.util.Properties

private val dataDir: File by lazy {
    File(System.getProperty("user.home"), ".deepbible").apply { mkdirs() }
}

actual fun createDriver(name: String, schema: Schema): SqlDriver =
    JdbcSqliteDriver("jdbc:sqlite:${databaseFilePath(name)}", Properties(), schema)

actual fun databaseFilePath(name: String): String = File(dataDir, name).absolutePath

actual fun fileExists(path: String): Boolean = File(path).exists()

actual fun replaceDatabaseFile(path: String, bytes: ByteArray) {
    val f = File(path)
    f.parentFile?.mkdirs()
    listOf("-wal", "-shm", "-journal").forEach { File(path + it).delete() }
    f.writeBytes(bytes)
}

actual fun createHttpClient(): HttpClient = HttpClient(OkHttp)

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {}

actual fun shareText(text: String) {
    java.awt.Toolkit.getDefaultToolkit().systemClipboard
        .setContents(java.awt.datatransfer.StringSelection(text), null)
}

@Composable
actual fun SystemBarsAppearance(darkTheme: Boolean) {}
