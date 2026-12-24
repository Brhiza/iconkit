package com.alice.toast

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orange.core.theme.OrangeTheme
import com.orange.navigation.OrangeCenteredContent
import com.orange.ui.OrangeButton
import com.orange.ui.OrangeButtonStyle
import com.orange.ui.OrangeCard
import com.orange.ui.OrangeLinearProgressIndicator
import com.orange.ui.OrangeText
import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import org.json.JSONArray
import org.json.JSONObject

/** Orange UI screen for downloading and verifying an explicitly requested update APK. */
class UpdateActivity : ComponentActivity() {
    companion object {
        private val TARGET_LOCKS = ConcurrentHashMap<String, Any>()

        private fun lockFor(key: String): Any = TARGET_LOCKS.computeIfAbsent(key) { Any() }

        @JvmStatic
        fun start(a: Activity, data: JSONObject) {
            a.startActivity(
                Intent(a, UpdateActivity::class.java)
                    .putExtra("url", data.optString("apkUrl"))
                    .putExtra("fallbackUrl", data.optString("fallbackUrl"))
                    .putExtra("fileName", data.optString("fileName"))
                    .putExtra("mirrors", data.optJSONArray("mirrors")?.toString().orEmpty())
                    .putExtra("hash", data.optString("sha256"))
                    .putExtra("size", data.optLong("apkSize"))
                    .putExtra("code", data.optInt("versionCode"))
                    .putExtra("version", data.optString("version")),
            )
        }

        private fun versionCodeOf(p: PackageInfo): Long =
            if (Build.VERSION.SDK_INT >= 28) p.longVersionCode else @Suppress("DEPRECATION") p.versionCode.toLong()

        private fun signersOf(p: PackageInfo): Array<Signature> {
            if (Build.VERSION.SDK_INT < 28) {
                @Suppress("DEPRECATION")
                return p.signatures ?: emptyArray()
            }
            return p.signingInfo?.apkContentsSigners ?: emptyArray()
        }
    }

    private val transfer = UpdateFile()
    private var worker: Thread? = null
    private var resumed = false
    private var waiting = false
    private var ready: File? = null

    private var statusText by mutableStateOf("正在连接下载源…")
    private var progressPercent by mutableIntStateOf(0)
    private var showProgress by mutableStateOf(true)
    private var canSwitchSource by mutableStateOf(false)
    private var actionLabel by mutableStateOf<String?>(null)
    private var actionHandler: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val version = intent.getStringExtra("version").orEmpty()

        setContent {
            ToastThemeShell(this) {
                val colors = OrangeTheme.colors
                val safe = WindowInsets.systemBars.union(WindowInsets.displayCutout).asPaddingValues()
                SubPageScaffold(
                    title = "更新到 $version",
                    contentPadding = safe,
                    onBack = { finish() },
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        OrangeCenteredContent(maxWidth = 460.dp) {
                            OrangeCard(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(18.dp),
                            ) {
                                OrangeText(
                                    text = "${Product.NAME} $version",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary,
                                )
                                Spacer(Modifier.height(8.dp))
                                OrangeText(
                                    text = statusText,
                                    fontSize = 14.sp,
                                    color = colors.textSecondary,
                                )
                                if (showProgress) {
                                    Spacer(Modifier.height(14.dp))
                                    OrangeLinearProgressIndicator(
                                        progress = progressPercent / 100f,
                                        modifier = Modifier.fillMaxWidth(),
                                        height = 8.dp,
                                    )
                                }
                                Spacer(Modifier.height(18.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    OrangeButton(
                                        onClick = { finish() },
                                        style = OrangeButtonStyle.Secondary,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        OrangeText("取消", color = colors.buttonGrayText, fontWeight = FontWeight.SemiBold)
                                    }
                                    if (canSwitchSource && showProgress) {
                                        OrangeButton(
                                            onClick = {
                                                statusText = "正在切换其他线路…"
                                                Thread(transfer::switchSource, "toast-switch").start()
                                            },
                                            style = OrangeButtonStyle.Secondary,
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            OrangeText("换线路", color = colors.buttonGrayText, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                    val act = actionLabel
                                    if (act != null && actionHandler != null) {
                                        OrangeButton(
                                            onClick = { actionHandler?.invoke() },
                                            style = OrangeButtonStyle.Primary,
                                            modifier = Modifier.weight(1.2f),
                                        ) {
                                            OrangeText(act, color = colors.onPrimary, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        begin()
    }

    private fun begin() {
        actionLabel = null
        actionHandler = null
        canSwitchSource = false
        showProgress = true
        progressPercent = 0
        statusText = "正在连接下载源…"
        val lockKey = intent.getStringExtra("hash").orEmpty().ifEmpty { "default" }
        worker = Thread({
            try {
                val file: File?
                synchronized(lockFor(lockKey)) {
                    if (Thread.currentThread().isInterrupted) return@Thread
                    file = download()
                }
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    ready = file
                    if (resumed) install()
                }
            } catch (_: SecurityException) {
                failed("安装包校验失败，已清理损坏缓存。请重试下载或重新检查更新。", true)
            } catch (_: Exception) {
                failed("下载中断，请检查网络和存储空间后重试。", true)
            }
        }, "toast-apk").also { it.start() }
    }

    private fun download(): File {
        val hash = intent.getStringExtra("hash") ?: throw IOException()
        val size = intent.getLongExtra("size", 0)
        val dir = UpdateProvider.directory(this)
        if (!dir.isDirectory && !dir.mkdirs()) throw IOException()
        val partial = File(dir, "$hash.part")
        val apk = File(dir, "$hash.apk")
        dir.listFiles()?.forEach { f ->
            if (f != partial && f != apk && f.name != UpdateProvider.CUSTOM_APK) f.delete()
        }
        if (apk.exists()) {
            try {
                UpdateFile.verify(apk, size, hash)
            } catch (_: SecurityException) {
                apk.delete()
            }
        }
        if (!apk.exists()) {
            val remoteMirrors = parseMirrors(intent.getStringExtra("mirrors"))
            val candidates = UpdatePolicy.candidateSources(
                intent.getStringExtra("url"),
                intent.getStringExtra("fallbackUrl"),
                intent.getStringExtra("fileName"),
                remoteMirrors,
            )
            transfer.receive(
                candidates,
                partial,
                size,
                object : UpdateFile.Listener {
                    override fun onPhase(message: String) {
                        runOnUiThread {
                            if (isFinishing || isDestroyed) return@runOnUiThread
                            statusText = message
                        }
                    }

                    override fun onProgress(percent: Int, bytesPerSec: Long, sourceName: String, hasAlternate: Boolean) {
                        runOnUiThread {
                            if (isFinishing || isDestroyed) return@runOnUiThread
                            progressPercent = percent
                            canSwitchSource = hasAlternate
                            val speed = formatSpeed(bytesPerSec)
                            statusText = if (speed.isNotEmpty()) {
                                "正在通过 $sourceName 下载  $percent% · $speed"
                            } else {
                                "正在通过 $sourceName 下载  $percent%"
                            }
                        }
                    }
                },
            )
        }
        runOnUiThread {
            if (!isFinishing && !isDestroyed) {
                canSwitchSource = false
                statusText = "正在校验安装包…"
            }
        }
        val file = if (apk.exists()) apk else partial
        UpdateFile.verify(file, size, hash)
        // PackageManager needs an .apk path to parse the archive.
        if (file == partial && !partial.renameTo(apk)) throw IOException()
        val pm = packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        val current = pm.getPackageInfo(packageName, flags)
        val next = pm.getPackageArchiveInfo(apk.path, flags)
        if (next == null ||
            packageName != next.packageName ||
            intent.getStringExtra("version") != next.versionName ||
            versionCodeOf(next) != intent.getIntExtra("code", 0).toLong() ||
            versionCodeOf(next) <= versionCodeOf(current) ||
            signersOf(current).isEmpty() ||
            signersOf(current).toSet() != signersOf(next).toSet()
        ) {
            apk.delete()
            throw SecurityException()
        }
        return apk
    }

    private fun parseMirrors(raw: String?): List<UpdatePolicy.Source> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = ArrayList<UpdatePolicy.Source>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val name = obj.optString("name").trim()
                val prefix = obj.optString("prefix").trim()
                if (name.isNotEmpty() && UpdatePolicy.validMirrorPrefix(prefix)) {
                    list.add(UpdatePolicy.Source(name, prefix, true))
                }
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun formatSpeed(bytesPerSec: Long): String {
        if (bytesPerSec <= 0L) return ""
        return if (bytesPerSec >= 1048576L) {
            String.format(Locale.ROOT, "%.1f MB/s", bytesPerSec / 1048576.0)
        } else {
            "${Math.max(1L, bytesPerSec / 1024L)} KB/s"
        }
    }

    private fun failed(text: String, retry: Boolean) {
        runOnUiThread {
            if (isFinishing || isDestroyed) return@runOnUiThread
            statusText = text
            showProgress = false
            canSwitchSource = false
            if (retry) {
                actionLabel = "重试"
                actionHandler = { begin() }
            }
        }
    }

    private fun install() {
        val target = ready ?: return
        showProgress = false
        if (!packageManager.canRequestPackageInstalls()) {
            statusText = "安装包已校验。请允许此应用安装未知应用，返回后由系统确认安装。"
            actionLabel = "去设置"
            actionHandler = {
                try {
                    waiting = true
                    startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:$packageName"),
                        ),
                    )
                } catch (_: Exception) {
                    waiting = false
                    statusText = "请在系统设置中为本应用开启「安装未知应用」，再返回。"
                }
            }
            return
        }
        try {
            startActivity(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(UpdateProvider.uri(this, target), UpdateProvider.TYPE)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
            )
            finish()
        } catch (_: ActivityNotFoundException) {
            failed("无法打开安装界面，请检查系统安装器是否可用。", true)
        } catch (_: SecurityException) {
            failed("无法打开安装界面，请检查系统安装器是否可用。", true)
        }
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        if (ready != null && (!waiting || packageManager.canRequestPackageInstalls())) install()
        waiting = false
    }

    override fun onPause() {
        resumed = false
        super.onPause()
    }

    override fun onDestroy() {
        val activeWorker = worker
        if (activeWorker != null && activeWorker.isAlive) {
            activeWorker.interrupt()
            Thread(transfer::disconnect, "toast-cancel").start()
        }
        super.onDestroy()
    }
}
