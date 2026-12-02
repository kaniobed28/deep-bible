package com.deepbible.platform

import android.annotation.SuppressLint
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import java.io.File

@SuppressLint("StaticFieldLeak")
private lateinit var appContext: Context

fun initPlatform(context: Context) {
    appContext = context.applicationContext
}

actual fun createDriver(name: String, schema: Schema): SqlDriver =
    AndroidSqliteDriver(schema, appContext, name)

actual fun databaseFilePath(name: String): String = appContext.getDatabasePath(name).absolutePath

actual fun fileExists(path: String): Boolean = File(path).exists()

actual fun replaceDatabaseFile(path: String, bytes: ByteArray) {
    val f = File(path)
    f.parentFile?.mkdirs()
    listOf("-wal", "-shm", "-journal").forEach { File(path + it).delete() }
    val tmp = File("$path.tmp")
    tmp.writeBytes(bytes)
    if (f.exists()) f.delete()
    tmp.renameTo(f)
}

actual fun createHttpClient(): HttpClient = HttpClient(OkHttp)

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) = BackHandler(enabled, onBack)

actual fun shareText(text: String) {
    val send = android.content.Intent(android.content.Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(android.content.Intent.EXTRA_TEXT, text)
    appContext.startActivity(
        android.content.Intent.createChooser(send, null).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
    )
}

@Composable
actual fun SystemBarsAppearance(darkTheme: Boolean) {
    val view = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.SideEffect {
        val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
        val controller = androidx.core.view.WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = !darkTheme
        controller.isAppearanceLightNavigationBars = !darkTheme
    }
}
