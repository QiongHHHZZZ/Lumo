package eu.kanade.tachiyomi.extension.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import dev.zacsweers.metro.Inject
import eu.kanade.domain.base.BasePreferences
import eu.kanade.tachiyomi.extension.installer.Installer
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.extension.model.InstallStep
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.await
import eu.kanade.tachiyomi.util.storage.getUriCompat
import eu.kanade.tachiyomi.util.system.isPackageInstalled
import eu.kanade.tachiyomi.util.system.startActivityOrToast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import logcat.LogPriority
import mihon.core.metro.AppCoroutineScope
import okhttp3.OkHttpClient
import okhttp3.Request
import tachiyomi.core.common.util.system.logcat
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * The installer which installs, updates and uninstalls the extensions.
 *
 * @param context The application context.
 */
@Inject
class ExtensionInstaller(
    @AppCoroutineScope private val scope: CoroutineScope,
    private val context: Context,
    basePreferences: BasePreferences,
    networkHelper: NetworkHelper,
) {

    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val activeSteps = ConcurrentHashMap<Long, MutableStateFlow<InstallStep>>()
    private val extensionInstaller = basePreferences.extensionInstaller

    private val httpClient: OkHttpClient by lazy { networkHelper.client }

    /**
     * Adds the given extension to the downloads queue and returns an observable containing its
     * step in the installation process.
     *
     * @param extension The listing to install, whose apk must be signed with its store's key.
     * @param isUpdateForPrivatelyInstalled If this is an update for a privately installed extension
     */
    fun downloadAndInstall(
        extension: Extension.Available,
        isUpdateForPrivatelyInstalled: Boolean = false,
    ): Flow<InstallStep> {
        val downloadId = extension.pkgName.hashCode().toLong()
        cancelInstall(extension.pkgName)

        val step = MutableStateFlow<InstallStep>(InstallStep.Pending)
        activeSteps[downloadId] = step

        val job = scope.launch {
            val tmpFile = File(context.cacheDir, "extension_${extension.pkgName}.apk")
            try {
                step.value = InstallStep.Downloading
                val request = Request.Builder().url(extension.apkUrl).build()
                httpClient.newCall(request).await().use { response ->
                    if (!response.isSuccessful) {
                        throw Exception("下载失败，服务器返回 ${response.code}")
                    }
                    // Interruptible so cancelInstall stops the body read too
                    runInterruptible {
                        response.body.byteStream().use { input ->
                            tmpFile.outputStream().use { output ->
                                input.copyTo(output)
                            }
                        }
                    }
                }

                // The store's index names the apk, but nothing ties what's served there to the store's key
                val packageInfo = ExtensionLoader.getArchivePackageInfo(context, tmpFile)
                    ?.takeIf { extension.store.signingKey in ExtensionLoader.getSignatures(it).orEmpty() }
                if (packageInfo == null) {
                    tmpFile.delete()
                    throw Exception("插件的签名和 ${extension.store.name} 仓库对不上，可能下载到了损坏或不完整的文件")
                }

                ensureActive()
                step.value = InstallStep.Installing
                installApk(downloadId, tmpFile, packageInfo, isUpdateForPrivatelyInstalled)
            } catch (e: Exception) {
                if (e is CancellationException) {
                    // 用户点了取消：让流程发出 Idle 收个尾，否则收集方会一直等下去，
                    // 批量更新也会卡在这一项上，排后面的全都不动了。
                    step.value = InstallStep.Idle
                    throw e
                }
                logcat(LogPriority.INFO, e)
                // 把原因带到界面上。光记日志等于没有反馈：用户点完安装什么都没看到，
                // 分不清是网络问题、签名问题，还是按钮没生效。
                tmpFile.delete()
                step.value = InstallStep.Error(describeFailure(e))
            }
        }

        activeJobs[extension.pkgName] = job

        return step.asStateFlow()
            .onCompletion {
                // 只清理属于自己的那一份：同包名重新开始安装时，后者可能已经登记好了
                if (activeJobs[extension.pkgName] === job) activeJobs.remove(extension.pkgName)
                if (activeSteps[downloadId] === step) activeSteps.remove(downloadId)
                job.cancel()
            }
    }

    /** 把异常翻译成用户能看懂的一句话。 */
    private fun describeFailure(error: Throwable): String = when {
        error is java.net.UnknownHostException ->
            "连不上服务器（域名解析失败），可能是网络被挡或仓库地址失效"
        error is java.net.SocketTimeoutException ->
            "连接超时，服务器没响应"
        error is java.io.InterruptedIOException ->
            "连接中断，下载没完成"
        error is javax.net.ssl.SSLException ->
            "安全连接失败（证书问题），可能是网络中间有拦截"
        error is java.io.IOException ->
            error.message?.takeIf { it.isNotBlank() }?.let { "网络错误：$it" } ?: "网络错误"
        else ->
            error.message?.takeIf { it.isNotBlank() } ?: (error::class.simpleName ?: "未知错误")
    }

    /**
     * Starts an intent to install the extension at the given uri.
     *
     * @param tempFile The file of the extension to install. Delete after use.
     * @param packageInfo The package info already read from [tempFile].
     * @param isUpdateForPrivatelyInstalled If this install is an update for a privately installed extension
     */
    private fun installApk(
        downloadId: Long,
        tempFile: File,
        packageInfo: PackageInfo,
        isUpdateForPrivatelyInstalled: Boolean = false,
    ) {
        if (isUpdateForPrivatelyInstalled) {
            installApkPrivately(downloadId, tempFile, packageInfo)
            return
        }

        when (val installer = extensionInstaller.get()) {
            BasePreferences.ExtensionInstaller.LEGACY -> {
                val intent = Intent(context, ExtensionInstallActivity::class.java)
                    .setDataAndType(tempFile.getUriCompat(context), APK_MIME)
                    .putExtra(EXTRA_DOWNLOAD_ID, downloadId)
                    .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)

                context.startActivity(intent)
            }

            BasePreferences.ExtensionInstaller.PRIVATE -> {
                installApkPrivately(downloadId, tempFile, packageInfo)
            }

            else -> {
                val intent = ExtensionInstallService.getIntent(
                    context,
                    downloadId,
                    tempFile.getUriCompat(context),
                    installer,
                )
                ContextCompat.startForegroundService(context, intent)
            }
        }
    }

    private fun installApkPrivately(downloadId: Long, tempFile: File, packageInfo: PackageInfo) {
        try {
            ExtensionLoader.installPrivateExtensionFile(context, tempFile, packageInfo)
            updateInstallStep(downloadId, InstallStep.Installed)
        } catch (e: Exception) {
            logcat(LogPriority.INFO, e) { "Failed to install extension privately" }
            updateInstallStep(downloadId, InstallStep.Error(describeFailure(e)))
        }

        tempFile.delete()
    }

    /**
     * Cancels extension install and remove from download manager and installer.
     */
    fun cancelInstall(pkgName: String) {
        activeJobs.remove(pkgName)?.cancel()
        Installer.cancelInstallQueue(pkgName.hashCode().toLong())
    }

    /**
     * Starts an intent to uninstall the extension by the given package name.
     *
     * @param pkgName The package name of the extension to uninstall
     */
    fun uninstallApk(pkgName: String) {
        if (context.isPackageInstalled(pkgName)) {
            @Suppress("DEPRECATION")
            val intent = Intent(Intent.ACTION_UNINSTALL_PACKAGE, "package:$pkgName".toUri())
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivityOrToast(intent)
        } else {
            ExtensionLoader.uninstallPrivateExtension(context, pkgName)
            ExtensionInstallReceiver.notifyRemoved(context, pkgName)
        }
    }

    /**
     * Sets the step of the installation of an extension.
     *
     * @param downloadId The id of the download.
     * @param step New install step.
     */
    fun updateInstallStep(downloadId: Long, step: InstallStep) {
        activeSteps[downloadId]?.let { it.value = step }
    }

    companion object {
        const val APK_MIME = "application/vnd.android.package-archive"
        const val EXTRA_DOWNLOAD_ID = "ExtensionInstaller.extra.DOWNLOAD_ID"
    }
}
