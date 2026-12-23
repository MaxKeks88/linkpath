package io.nekohasekai.sfa.compose.screen.home

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import io.nekohasekai.sfa.BuildConfig
import java.io.File

/**
 * Общая часть обновления для главного экрана и «Настроек»: скачать APK,
 * проверить разрешение на установку и открыть системный установщик.
 */
object AshUpdater {
    private const val TAG = "AshUpdater"

    /** Скачать APK обновления в кеш и вернуть файл. */
    suspend fun download(
        context: Context,
        update: AshUpdate,
        onProgress: (Float?) -> Unit,
    ): File {
        val dir = File(context.cacheDir, "updates")
        return AshApkDownloader.download(
            urls = update.downloadUrls,
            token = BuildConfig.GITHUB_TOKEN,
            destination = File(dir, "update.apk"),
            sha256 = update.sha256,
        ) { onProgress(it) }
    }

    /** Можно ли открыть системный установщик (разрешение «Установка неизвестных приложений»). */
    fun canInstall(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    /** Открыть экран разрешения «Установка неизвестных приложений» для LinkPath. */
    fun openInstallPermission(context: Context): Boolean {
        val packageUri = Uri.parse("package:${context.packageName}")
        val intents = listOf(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, packageUri),
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri),
        )
        for (intent in intents) {
            val ok = runCatching {
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                true
            }.getOrDefault(false)
            if (ok) return true
        }
        return false
    }

    /** Открыть системный установщик для скачанного APK. */
    fun launchInstaller(context: Context, file: File): Boolean {
        if (!file.exists() || file.length() == 0L) return false
        return runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.cache", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                clipData = ClipData.newUri(context.contentResolver, "apk", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrElse {
            Log.w(TAG, "cannot launch installer: ${it.javaClass.simpleName}")
            false
        }
    }

    /** Страница релиза в браузере, если скачать не удалось. */
    fun openRelease(context: Context, url: String) {
        if (url.isBlank()) return
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
}
