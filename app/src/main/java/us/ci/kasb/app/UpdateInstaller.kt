package us.ci.kasb.app

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

internal sealed interface UpdateDownload {
    data object Idle : UpdateDownload
    data class Running(val percent: Int, val received: Long, val total: Long) : UpdateDownload
    data class Ready(val file: File, val version: String) : UpdateDownload
    data class Failed(val reason: String) : UpdateDownload
}

internal enum class InstallResult { Started, NeedsPermission, Failed }

// Downloads the update in the app, checks it, and hands it to the system installer. Android will
// not install anything silently: this produces a ready file plus one tap, and the first time the
// system also asks for permission to install from Kasb.
internal object UpdateInstaller {
    private const val HOST_PREFIX = "https://kasb.us.ci/"

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(10, TimeUnit.MINUTES)
        .retryOnConnectionFailure(true)
        .build()

    suspend fun download(
        context: Context,
        url: String,
        expectedSize: Long,
        version: String,
        onProgress: (UpdateDownload) -> Unit,
    ): UpdateDownload = withContext(Dispatchers.IO) {
        if (!url.startsWith(HOST_PREFIX)) return@withContext UpdateDownload.Failed("bad_url")
        val dir = File(context.cacheDir, "updates")
        runCatching {
            dir.mkdirs()
            dir.listFiles()?.forEach { it.delete() }
        }
        val target = File(dir, "kasb-$version.apk")
        val part = File(dir, "kasb-$version.part")
        try {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/vnd.android.package-archive")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    debugLog("http ${response.code} from $url")
                    return@withContext UpdateDownload.Failed("http_${response.code}")
                }
                val body = response.body ?: return@withContext UpdateDownload.Failed("empty")
                val total = if (expectedSize > 0) expectedSize else body.contentLength()
                if (total <= 0 || total > UpdatePolicy.MAX_APK_BYTES) {
                    debugLog("bad size: expected=$expectedSize contentLength=${body.contentLength()}")
                    return@withContext UpdateDownload.Failed("bad_size")
                }
                var received = 0L
                var lastPercent = -1
                part.outputStream().use { out ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            out.write(buffer, 0, read)
                            received += read
                            if (received > total) break
                            val percent = ((received * 100) / total).toInt().coerceIn(0, 100)
                            if (percent != lastPercent) {
                                lastPercent = percent
                                onProgress(UpdateDownload.Running(percent, received, total))
                            }
                        }
                    }
                }
                if (received != total) {
                    part.delete()
                    return@withContext UpdateDownload.Failed("incomplete")
                }
                if (target.exists()) target.delete()
                if (!part.renameTo(target)) {
                    part.delete()
                    return@withContext UpdateDownload.Failed("store_failed")
                }
                val problem = verify(context, target, version)
                if (problem != null) {
                    debugLog("verify refused the file: $problem (${target.length()} bytes)")
                    target.delete()
                    return@withContext UpdateDownload.Failed(problem)
                }
                debugLog("verify passed, ready: ${target.length()} bytes")
                UpdateDownload.Ready(target, version)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            debugLog("download threw ${e.javaClass.simpleName}: ${e.message}")
            part.delete()
            UpdateDownload.Failed("network")
        }
    }

    // The failure the card shows is one generic sentence, so the reason itself goes to the log: a
    // refusal has to say which check refused, not leave it to a guess.
    private fun debugLog(message: String) {
        if (BuildConfig.DEBUG) android.util.Log.i("KasbUpdate", message)
    }

    // The file must be a newer build of this same package, signed by the same key that signed the
    // installed app. Anything else is deleted instead of offered to the installer.
    private fun verify(context: Context, file: File, version: String): String? {
        val pm = context.packageManager
        val archive = runCatching {
            @Suppress("DEPRECATION")
            if (Build.VERSION.SDK_INT >= 28) {
                pm.getPackageArchiveInfo(file.absolutePath, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                pm.getPackageArchiveInfo(file.absolutePath, PackageManager.GET_SIGNATURES)
            }
        }.getOrNull() ?: return "not_an_apk"
        if (archive.packageName != context.packageName) return "wrong_package"
        val archiveCode = runCatching {
            @Suppress("DEPRECATION")
            if (Build.VERSION.SDK_INT >= 28) archive.longVersionCode.toInt() else archive.versionCode
        }.getOrDefault(0)
        if (archiveCode <= installedVersionCode(context)) return "not_newer"
        if (archive.versionName != version) return "wrong_version"
        val theirs = signingDigest(archive) ?: return "unsigned"
        val ours = installedSigningDigest(context) ?: return "unsigned"
        if (theirs != ours) return "wrong_signer"
        return null
    }

    fun install(context: Context, file: File): InstallResult {
        if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
            return try {
                val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                InstallResult.NeedsPermission
            } catch (e: Exception) {
                InstallResult.Failed
            }
        }
        return try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
            val intent = Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            InstallResult.Started
        } catch (e: Exception) {
            InstallResult.Failed
        }
    }

    fun openDownloadPage(context: Context): Boolean = try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(UpdatePolicy.APK_URL)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: Exception) {
        false
    }

    private fun installedVersionCode(context: Context): Int = runCatching {
        @Suppress("DEPRECATION")
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        @Suppress("DEPRECATION")
        if (Build.VERSION.SDK_INT >= 28) info.longVersionCode.toInt() else info.versionCode
    }.getOrDefault(0)

    private fun installedSigningDigest(context: Context): String? = runCatching {
        @Suppress("DEPRECATION")
        val info = if (Build.VERSION.SDK_INT >= 28) {
            context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        } else {
            context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
        }
        signingDigest(info)
    }.getOrNull()

    private fun signingDigest(info: PackageInfo): String? = runCatching {
        val signatures: Array<Signature> = if (Build.VERSION.SDK_INT >= 28) {
            val signing = info.signingInfo ?: return null
            signing.apkContentsSigners ?: signing.signingCertificateHistory ?: return null
        } else {
            @Suppress("DEPRECATION")
            info.signatures ?: return null
        }
        signatures.firstOrNull()?.let { sig ->
            MessageDigest.getInstance("SHA-256").digest(sig.toByteArray()).joinToString("") { "%02x".format(it) }
        }
    }.getOrNull()
}
