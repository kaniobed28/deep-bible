package com.deepbible.platform

import androidx.compose.runtime.Composable
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import co.touchlab.sqliter.DatabaseConfiguration
import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDomainMask
import platform.Foundation.create
import platform.Foundation.writeToFile

private val dbDir: String by lazy {
    val base = NSSearchPathForDirectoriesInDomains(NSApplicationSupportDirectory, NSUserDomainMask, true)
        .first() as String
    val dir = "$base/databases"
    @OptIn(ExperimentalForeignApi::class)
    NSFileManager.defaultManager.createDirectoryAtPath(dir, withIntermediateDirectories = true, attributes = null, error = null)
    dir
}

actual fun createDriver(name: String, schema: Schema): SqlDriver =
    NativeSqliteDriver(
        schema = schema,
        name = name,
        onConfiguration = { it.copy(extendedConfig = DatabaseConfiguration.Extended(basePath = dbDir)) },
    )

actual fun databaseFilePath(name: String): String = "$dbDir/$name"

actual fun fileExists(path: String): Boolean = NSFileManager.defaultManager.fileExistsAtPath(path)

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
actual fun replaceDatabaseFile(path: String, bytes: ByteArray) {
    val fm = NSFileManager.defaultManager
    listOf("", "-wal", "-shm", "-journal").forEach { suffix ->
        if (fm.fileExistsAtPath(path + suffix)) fm.removeItemAtPath(path + suffix, error = null)
    }
    val data = bytes.usePinned { NSData.create(bytes = it.addressOf(0), length = bytes.size.toULong()) }
    data.writeToFile(path, atomically = true)
}

actual fun createHttpClient(): HttpClient = HttpClient(Darwin)

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {}

actual fun shareText(text: String) {
    val root = platform.UIKit.UIApplication.sharedApplication.keyWindow?.rootViewController ?: return
    val vc = platform.UIKit.UIActivityViewController(activityItems = listOf(text), applicationActivities = null)
    vc.popoverPresentationController?.sourceView = root.view // required on iPad
    root.presentViewController(vc, animated = true, completion = null)
}

@Composable
actual fun SystemBarsAppearance(darkTheme: Boolean) {}
