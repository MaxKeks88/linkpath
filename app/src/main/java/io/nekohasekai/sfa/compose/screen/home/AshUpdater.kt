package io.nekohasekai.sfa.compose.screen.home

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

    /** Разрешение на установку не запрашиваем: обновление идёт через браузер. */
    fun canInstall(context: Context): Boolean = true

    /** Больше не используется: LinkPath не просит право устанавливать APK. */
    fun openInstallPermission(context: Context): Boolean = false

    /**
     * Обновление без права «устанавливать неизвестные приложения»: после
     * скачивания открываем страницу релиза в браузере — там APK скачивается
     * и ставится системным установщиком.
     */
    fun launchInstaller(context: Context, file: File): Boolean {
        runCatching { file.delete() }
        val url = AshUpdateState.available?.releaseUrl.orEmpty()
        if (url.isBlank()) return false
        return runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            true
        }.getOrElse {
            Log.w(TAG, "cannot open release page: ${it.javaClass.simpleName}")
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
