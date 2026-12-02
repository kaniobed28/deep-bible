package com.deepbible.platform

import androidx.compose.runtime.Composable
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlSchema
import io.ktor.client.HttpClient

typealias Schema = SqlSchema<QueryResult.Value<Unit>>

/** Opens (and creates if needed) the database file [name] in the app's database folder. */
expect fun createDriver(name: String, schema: Schema): SqlDriver

/** Absolute path where [createDriver] keeps the file called [name]. */
expect fun databaseFilePath(name: String): String

expect fun fileExists(path: String): Boolean

/** Writes [bytes] to [path], replacing any existing file (and stale -wal/-shm journals). */
expect fun replaceDatabaseFile(path: String, bytes: ByteArray)

expect fun createHttpClient(): HttpClient

/** System back button (Android). No-op on other platforms. */
@Composable
expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit)

/** Opens the system share sheet (Android/iOS); copies to the clipboard on desktop. */
expect fun shareText(text: String)

/** Makes status/navigation bar icons readable on the app's (possibly non-system) theme. */
@Composable
expect fun SystemBarsAppearance(darkTheme: Boolean)
