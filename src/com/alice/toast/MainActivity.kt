package com.alice.toast

import android.content.ActivityNotFoundException
import android.content.ComponentCallbacks2
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Intent
import android.database.Cursor
import android.database.MatrixCursor
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.provider.Settings
import java.io.File
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import com.orange.core.theme.OrangeTheme
import com.orange.ui.OrangeBottomSheet
import com.orange.ui.OrangeScaffold
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

class ToastAppViewModel(application: android.app.Application) : AndroidViewModel(application) {
    private var holder: ToastAppState? = null
    private var initialized = false

    internal fun obtain(picking: Boolean): ToastAppState {
        val current = holder
        if (current != null && current.picking == picking) return current
        current?.shutdown()
        return ToastAppState(getApplication(), picking).also {
            holder = it
            initialized = false
        }
    }

    fun markBootstrapped(): Boolean {
        if (initialized) return false
        initialized = true
        return true
    }

    override fun onCleared() {
        holder?.shutdown()
        holder = null
        super.onCleared()
    }
}

class MainActivity : ComponentActivity() {
    private lateinit var appState: ToastAppState

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        BackdropImageStore.init(this)
        val action = intent.action
        val picking = Intent.ACTION_PICK == action ||
            Intent.ACTION_GET_CONTENT == action ||
            "org.adw.launcher.icons.ACTION_PICK_ICON" == action ||
            "com.phonemetra.turbo.launcher.icons.ACTION_PICK_ICON" == action

        val vm = ViewModelProvider(this, ViewModelProvider.AndroidViewModelFactory.getInstance(application))[ToastAppViewModel::class.java]
        appState = vm.obtain(picking)
        savedInstanceState?.let { appState.restorePendingState(it) }
        if (vm.markBootstrapped()) {
            appState.loadLibraryAsync()
            if (!picking) {
                appState.ensureAppsLoaded()
                appState.loadCustomWallpaperAsync()
                appState.refreshSystemWallpaperColors()
            }
        }

        setContent {
            val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
                val uri = res.data?.data
                val targetId = appState.pendingImportTargetId
                val targetLabel = appState.pendingImportTargetLabel
                appState.setPendingImportTarget(null)
                if (res.resultCode == RESULT_OK && uri != null && uri.scheme == "content" && targetId != null) {
                    appState.handlePickedLocalUri(uri, targetId, targetLabel.orEmpty())
                }
            }

            val wallpaperPicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
                val uri = res.data?.data
                if (res.resultCode == RESULT_OK && uri != null && uri.scheme == "content") {
                    appState.importPreviewWallpaper(uri)
                }
            }

            val backdropImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
                val uri = res.data?.data
                if (res.resultCode == RESULT_OK && uri != null && uri.scheme == "content") {
                    appState.importCustomBackdrop(uri)
                }
            }

            val exportCreator = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
                val fmt = appState.pendingExportFormat
                val devOnly = appState.pendingExportDeviceOnly
                appState.pendingExportFormat = null
                val uri = res.data?.data
                if (res.resultCode == RESULT_OK && fmt != null && uri != null && uri.scheme == "content") {
                    appState.startExport(uri, fmt, devOnly)
                }
            }

            val feedbackSaver = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
                val uri = res.data?.data
                if (res.resultCode == RESULT_OK && uri != null && uri.scheme == "content") {
                    appState.openFeedbackZipToUri(uri)
                } else {
                    appState.pendingFeedbackFile?.delete()
                    appState.pendingFeedbackFile = null
                    appState.pendingFeedbackRedrawKeys = emptyList()
                }
            }

            val requestExportFile: (ExportDialog, Boolean) -> Unit = { fmt, devOnly ->
                appState.pendingExportFormat = fmt
                appState.pendingExportDeviceOnly = devOnly
                val create = Intent(Intent.ACTION_CREATE_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .setType(fmt.mimeType())
                    .putExtra(Intent.EXTRA_TITLE, fmt.suggestedFileName())
                try { exportCreator.launch(create) }
                catch (_: Exception) {
                    appState.pendingExportFormat = null
                    appState.toast("找不到系统文件选择器，请启用系统文件管理")
                }
            }

            val onPickLauncherIcon: (ToastIconEntry) -> Unit = { icon ->
                val key = appState.libraryPreviewKey(icon)
                appState.iconLoader.execute {
                    val bmp = appState.iconLoader.loadBaseFullSync(key)
                    if (bmp == null) {
                        runOnUiThread {
                            if (!isFinishing && !isDestroyed) appState.toast("图标读取失败，请重新安装完整版本")
                        }
                        return@execute
                    }
                    val profile = IconTone.Profile.load(this@MainActivity)
                    val active = profile.resolve(key)
                    val bg = profile.resolveBackdrop(key)
                    val regionSpec = if (key.startsWith("r/")) RegionSeries.parseSynthetic(key.substring(2)) else null
                    val processed = if (active != null || bg != null) IconTone.applyBitmap(bmp, active, bg) else null
                    val badged = if (regionSpec != null) RegionBadge.apply(processed ?: bmp, regionSpec.badge) else null
                    val finalSrc = badged ?: processed ?: bmp
                    val scaled = Bitmap.createScaledBitmap(finalSrc, 192, 192, true)
                    if (badged != null && badged !== scaled) badged.recycle()
                    if (processed != null && processed !== badged && processed !== scaled) processed.recycle()
                    runOnUiThread {
                        if (isFinishing || isDestroyed) {
                            if (scaled !== bmp) scaled.recycle()
                            return@runOnUiThread
                        }
                        val uri = Uri.parse("content://$packageName.icons/$key")
                        setResult(
                            RESULT_OK,
                            Intent().setDataAndType(uri, "image/png")
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                .putExtra("icon", scaled),
                        )
                        finish()
                    }
                }
            }

            ToastThemeShell(this) {
                val layoutDir = LocalLayoutDirection.current
                val systemSafe = WindowInsets.systemBars.union(WindowInsets.displayCutout).asPaddingValues()
                if (picking) {
                    LauncherPickerScreen(
                        state = appState,
                        contentPadding = PaddingValues(
                            start = systemSafe.calculateStartPadding(layoutDir),
                            top = systemSafe.calculateTopPadding(),
                            end = systemSafe.calculateEndPadding(layoutDir),
                            bottom = systemSafe.calculateBottomPadding() + 12.dp,
                        ),
                        onPickForLauncher = onPickLauncherIcon,
                    )
                } else {
                    val useTwoPane = OrangeTheme.windowInfo.useTwoPaneLayout
                    val hasSideDetail = useTwoPane && (
                        (appState.workbenchView == WorkbenchView.MY_APPS && appState.selectedApp != null) ||
                            (appState.workbenchView == WorkbenchView.LIBRARY && appState.selectedIcon != null)
                        )
                    LaunchedEffect(useTwoPane) {
                        if (useTwoPane) {
                            appState.showIconDetailSheet = false
                            appState.showAppDetailSheet = false
                        }
                    }

                    BackHandler(
                        enabled = appState.showSizeDock ||
                            hasSideDetail ||
                            appState.activeSubPage != null ||
                            appState.workbenchView != WorkbenchView.MY_APPS,
                    ) {
                        when {
                            appState.showSizeDock -> appState.cancelInlineAppearance()
                            hasSideDetail -> {
                                appState.selectedApp = null
                                appState.selectedIcon = null
                            }
                            appState.activeSubPage is AppSubPage.InstalledPackPicker && appState.browsingPackIcons != null ->
                                appState.browsingPackIcons = null
                            appState.activeSubPage is AppSubPage.GlassStyles || appState.activeSubPage is AppSubPage.ToneStudio ->
                                appState.closeAppearanceStudio(commit = false)
                            appState.activeSubPage != null -> appState.closeSubPage()
                            else -> appState.workbenchView = WorkbenchView.MY_APPS
                        }
                    }

                    val launchImagePicker: (CustomUiApps.Entry) -> Unit = { entry ->
                        appState.setPendingImportTarget(entry)
                        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
                            .addCategory(Intent.CATEGORY_OPENABLE)
                            .setType("image/*")
                        try { imagePicker.launch(intent) }
                        catch (_: Exception) {
                            appState.setPendingImportTarget(null)
                            appState.toast("未找到系统文件选择器")
                        }
                    }

                    val saveFeedbackZip: (java.io.File) -> Unit = { zipFile ->
                        appState.pendingFeedbackFile = zipFile
                        val save = Intent(Intent.ACTION_CREATE_DOCUMENT)
                            .addCategory(Intent.CATEGORY_OPENABLE)
                            .setType("application/zip")
                            .putExtra(Intent.EXTRA_TITLE, "toast-feedback.zip")
                        try { feedbackSaver.launch(save) }
                        catch (_: Exception) {
                            zipFile.delete()
                            appState.pendingFeedbackFile = null
                            appState.pendingFeedbackRedrawKeys = emptyList()
                            appState.toast("无法创建反馈文件，请检查系统文件管理")
                        }
                    }

                    val launchWallpaperPicker: () -> Unit = {
                        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
                            .addCategory(Intent.CATEGORY_OPENABLE)
                            .setType("image/*")
                        try { wallpaperPicker.launch(intent) }
                        catch (_: Exception) {
                            appState.toast("未找到系统文件选择器")
                        }
                    }

                    val launchBackdropImagePicker: () -> Unit = {
                        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
                            .addCategory(Intent.CATEGORY_OPENABLE)
                            .setType("image/*")
                        try { backdropImagePicker.launch(intent) }
                        catch (_: Exception) {
                            appState.toast("未找到系统文件选择器")
                        }
                    }

                    val launchCustomInstall: (File, Int) -> Unit = { apkFile, iconCount ->
                        val installed = CustomPack.inspectInstalled(this)
                        appState.refreshInstalledCustomPack()
                        if (installed != null && installed.conflict != CustomPack.Conflict.NONE) {
                            appState.pendingInstallApk = apkFile
                            appState.pendingConflictUninstall = true
                            val reason = when (installed.conflict) {
                                CustomPack.Conflict.SIGNATURE_MISMATCH ->
                                    "本机已安装旧版「${installed.label}」（${installed.versionName}），签名与当前主包不一致（通常因卸载重装主包、换机或安装他人导出的自选包导致）。"
                                CustomPack.Conflict.VERSION_DOWNGRADE ->
                                    "本机已安装更高版本的「${installed.label}」（${installed.versionName}），无法降级覆盖安装。"
                                CustomPack.Conflict.NONE -> ""
                            }
                            appState.exportResult = ExportResultState(
                                failed = false,
                                message = "已打包 $iconCount 枚图标。$reason\n\n点击「卸载旧自选包」前往系统应用信息页点击卸载，返回本应用后将自动继续安装新自选包。",
                                installApkFile = apkFile,
                                needsUninstallConflict = true,
                            )
                        } else if (!packageManager.canRequestPackageInstalls()) {
                            appState.pendingInstallApk = apkFile
                            appState.pendingConflictUninstall = false
                            appState.exportResult = ExportResultState(
                                failed = false,
                                message = "已打包 $iconCount 枚图标。请先允许本应用「安装未知应用」，返回后将自动唤起系统安装。",
                                installApkFile = apkFile,
                                needsInstallPermission = true,
                            )
                        } else {
                            appState.pendingConflictUninstall = false
                            startApkInstaller(apkFile, iconCount)
                        }
                    }

                    val useLiveWallpaper by remember { derivedStateOf { appState.liveSystemWallpaperActive } }
                    OrangeScaffold(
                        modifier = Modifier.fillMaxSize(),
                        containerColor = if (useLiveWallpaper) Color.Transparent else OrangeTheme.colors.pageBackground,
                        contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout),
                        bottomBar = {
                            if (appState.activeSubPage == null) {
                                val startSafe = systemSafe.calculateStartPadding(layoutDir)
                                val endSafe = systemSafe.calculateEndPadding(layoutDir)
                                val bottomSafe = systemSafe.calculateBottomPadding()
                                if (appState.showSizeDock) {
                                    AppearanceLiveDock(
                                        state = appState,
                                        startSafePadding = startSafe,
                                        endSafePadding = endSafe,
                                        bottomSafePadding = bottomSafe,
                                    )
                                } else {
                                    ExportActionBar(
                                        state = appState,
                                        startSafePadding = startSafe,
                                        endSafePadding = endSafe,
                                        bottomSafePadding = bottomSafe,
                                        onOpenSheet = { appState.showExportSheet = true },
                                        onQuickExport = {
                                            if (appState.preferredExportFormat == ExportDialog.APK) {
                                                appState.startCustomApkInstall(appState.preferredExportDeviceOnly, launchCustomInstall)
                                            } else {
                                                val fmt = appState.resolvedExportFormat()
                                                requestExportFile(fmt, appState.preferredExportDeviceOnly)
                                            }
                                        },
                                    )
                                }
                            }
                        },
                    ) { rawPadding ->
                        val contentPadding = PaddingValues(
                            start = maxOf(rawPadding.calculateStartPadding(layoutDir), systemSafe.calculateStartPadding(layoutDir)),
                            top = maxOf(rawPadding.calculateTopPadding(), systemSafe.calculateTopPadding()),
                            end = maxOf(rawPadding.calculateEndPadding(layoutDir), systemSafe.calculateEndPadding(layoutDir)),
                            bottom = maxOf(rawPadding.calculateBottomPadding(), systemSafe.calculateBottomPadding()),
                        )

                        when (val subPage = appState.activeSubPage) {
                            is AppSubPage.Feedback -> FeedbackPage(
                                state = appState,
                                session = subPage.session,
                                contentPadding = contentPadding,
                                onBack = { appState.closeSubPage() },
                                onRequestSaveZip = saveFeedbackZip,
                            )
                            is AppSubPage.InstalledPackPicker -> InstalledPackPickerPage(
                                state = appState,
                                targetApp = subPage.target,
                                contentPadding = contentPadding,
                                onBack = { appState.closeSubPage() },
                            )
                            AppSubPage.SystemPackages -> SystemPackagesPage(
                                state = appState,
                                contentPadding = contentPadding,
                                onBack = { appState.closeSubPage() },
                            )
                            AppSubPage.About -> AboutPage(
                                state = appState,
                                contentPadding = contentPadding,
                                onBack = { appState.closeSubPage() },
                            )
                            AppSubPage.GlassStyles -> GlassStylesPage(
                                state = appState,
                                contentPadding = contentPadding,
                                onPickWallpaper = launchWallpaperPicker,
                                onPickBackdropImage = launchBackdropImagePicker,
                                onCancel = { appState.closeAppearanceStudio(commit = false) },
                                onApply = { appState.closeAppearanceStudio(commit = true) },
                            )
                            AppSubPage.ToneStudio -> ToneStudioPage(
                                state = appState,
                                contentPadding = contentPadding,
                                onPickWallpaper = launchWallpaperPicker,
                                onCancel = { appState.closeAppearanceStudio(commit = false) },
                                onApply = { appState.closeAppearanceStudio(commit = true) },
                            )
                            null -> WorkbenchScreen(
                                state = appState,
                                contentPadding = contentPadding,
                                onPickImageFile = launchImagePicker,
                                onPickWallpaper = launchWallpaperPicker,
                            )
                        }

                        // Detail bottom sheets (phone / compact screens)
                        val activeIcon = appState.selectedIcon
                        OrangeBottomSheet(
                            visible = appState.showIconDetailSheet && activeIcon != null && !useTwoPane,
                            onDismissRequest = { appState.showIconDetailSheet = false },
                            title = activeIcon?.name,
                        ) {
                            if (activeIcon != null) {
                                IconDetailPanel(
                                    state = appState,
                                    icon = activeIcon,
                                    onDismiss = { appState.showIconDetailSheet = false },
                                )
                            }
                        }

                        val activeApp = appState.selectedApp
                        OrangeBottomSheet(
                            visible = appState.showAppDetailSheet && activeApp != null && !useTwoPane,
                            onDismissRequest = { appState.showAppDetailSheet = false },
                            title = activeApp?.label,
                        ) {
                            if (activeApp != null) {
                                AppDetailPanel(
                                    state = appState,
                                    app = activeApp,
                                    onPickImageFile = launchImagePicker,
                                    onDismiss = { appState.showAppDetailSheet = false },
                                )
                            }
                        }

                        QuickIconPickerSheet(appState)
                        AssignToAppSheet(appState)
                        ExportSheet(
                            state = appState,
                            onInstallApk = { devOnly -> appState.startCustomApkInstall(devOnly, launchCustomInstall) },
                            onExportFile = requestExportFile,
                            onUninstallCustomPack = { launchUninstallCustomPack() },
                        )
                        SeriesSheet(appState)
                        SponsorSheet(appState)
                        AppearanceRecipeSheet(appState)
                        OverridesSheet(appState)
                        SingleToneSheet(appState)
                        RedrawSheet(appState)
                        LocalIconConfirmSheet(appState)
                        AppDialogs(appState)
                    }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (::appState.isInitialized) appState.savePendingState(outState)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (::appState.isInitialized && level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            appState.trimMemory(level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND)
        }
    }

    private fun launchUninstallCustomPack() {
        try {
            startActivity(CustomPack.appDetailsIntent(this))
        } catch (_: Exception) {
            appState.toast("无法打开系统卸载界面，请在系统应用管理中搜索「自选」卸载")
        }
    }

    private fun startApkInstaller(apkFile: File, iconCount: Int? = null) {
        try {
            startActivity(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(UpdateProvider.uri(this, apkFile), UpdateProvider.TYPE)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
            )
            if (iconCount != null) appState.toast("已打包 $iconCount 枚图标，正在唤起系统安装…")
        } catch (_: ActivityNotFoundException) {
            appState.exportResult = ExportResultState(
                failed = true,
                message = "无法打开系统安装器，请检查系统安装程序是否可用，或在导出格式中选择「仅另存为 APK 文件」。",
            )
        } catch (_: SecurityException) {
            appState.exportResult = ExportResultState(
                failed = true,
                message = "系统拒绝唤起安装器，请先允许本应用「安装未知应用」后重试。",
                installApkFile = apkFile,
                needsInstallPermission = true,
            )
        }
    }

    override fun onResume() {
        super.onResume()
        if (::appState.isInitialized) {
            if (!appState.picking) appState.refreshSystemWallpaperColors()
            appState.refreshInstalledCustomPack()
            val pending = appState.pendingInstallApk
            if (pending != null && pending.isFile) {
                if (appState.pendingConflictUninstall) {
                    val stillInstalled = CustomPack.inspectInstalled(this)
                    if (stillInstalled == null) {
                        appState.pendingConflictUninstall = false
                        if (appState.exportResult?.needsUninstallConflict == true) {
                            appState.exportResult = null
                        }
                        if (packageManager.canRequestPackageInstalls()) {
                            appState.pendingInstallApk = null
                            startApkInstaller(pending)
                        } else {
                            appState.exportResult = ExportResultState(
                                failed = false,
                                message = "旧自选包已卸载。请允许本应用「安装未知应用」，返回后将自动继续安装。",
                                installApkFile = pending,
                                needsInstallPermission = true,
                            )
                        }
                    } else if (appState.exportResult?.needsUninstallConflict != true) {
                        appState.pendingConflictUninstall = false
                        appState.pendingInstallApk = null
                        appState.toast("旧自选包尚未卸载，卸载后可重新导出安装")
                    }
                } else if (packageManager.canRequestPackageInstalls()) {
                    appState.pendingInstallApk = null
                    if (appState.exportResult?.needsInstallPermission == true) {
                        appState.exportResult = null
                    }
                    startApkInstaller(pending)
                }
            }
            if (!appState.picking && appState.activeSubPage == null && Updates.shouldAutoCheck(this)) {
                appState.checkUpdates(manual = false)
            }
        }
    }

    override fun onDestroy() {
        // ToastAppState lifecycle is owned by ToastAppViewModel so configuration changes never abort exports.
        super.onDestroy()
    }

    /** Only the specific icon granted through the system picker can be read (with tone applied). */
    class IconProvider : ContentProvider() {
        override fun onCreate(): Boolean = true
        override fun getType(uri: Uri): String = "image/png"

        private fun validKey(uri: Uri): String {
            val path = uri.path ?: throw FileNotFoundException()
            val pattern = if (Product.SMARTISAN) Regex("/[tsr]/[a-zA-Z0-9_]+") else Regex("/[tr]/[a-zA-Z0-9_]+")
            if (!path.matches(pattern)) throw FileNotFoundException()
            return path.substring(1)
        }

        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
            if (mode != "r") throw FileNotFoundException()
            val key = validKey(uri)
            val ctx = context ?: throw FileNotFoundException()
            val regionSpec = if (key.startsWith("r/")) RegionSeries.parseSynthetic(key.substring(2)) else null
            val baseKey = if (regionSpec != null) {
                (if (regionSpec.baseDrawableId.startsWith("series_")) "r/" else "t/") + regionSpec.baseDrawableId
            } else {
                key
            }
            val preOpened: InputStream = try {
                IconLoader.openIconStatic(ctx, baseKey)
            } catch (_: IOException) {
                throw FileNotFoundException()
            }
            val profile = IconTone.Profile.load(ctx)
            val active = profile.resolve(key)
            val bg = profile.resolveBackdrop(key)
            return openPipeHelper(uri, getType(uri), null, preOpened) { fd, _, _, _, stream ->
                try {
                    ParcelFileDescriptor.AutoCloseOutputStream(fd).use { dest ->
                        stream.use { src ->
                            val bitmap = BitmapFactory.decodeStream(src) ?: return@openPipeHelper
                            var transformed: Bitmap? = null
                            var badged: Bitmap? = null
                            try {
                                val styled = if (active != null || bg != null) {
                                    transformed = IconTone.applyBitmap(bitmap, active, bg)
                                    transformed
                                } else {
                                    bitmap
                                }
                                val out = if (regionSpec != null) {
                                    badged = RegionBadge.apply(styled, regionSpec.badge)
                                    badged
                                } else {
                                    styled
                                }
                                out.compress(Bitmap.CompressFormat.PNG, 100, dest)
                            } finally {
                                if (badged != null && badged !== transformed && badged !== bitmap) badged.recycle()
                                transformed?.recycle()
                                bitmap.recycle()
                            }
                        }
                    }
                } catch (_: IOException) {}
            }
        }

        override fun query(uri: Uri, projection: Array<String>?, selection: String?, args: Array<String>?, order: String?): Cursor? {
            return try {
                val key = validKey(uri)
                val ctx = context ?: return null
                IconLoader.openIconStatic(ctx, key).use {}
                val names = projection ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
                MatrixCursor(names).apply {
                    newRow().also { row ->
                        for (name in names) {
                            row.add(if (OpenableColumns.DISPLAY_NAME == name) "${uri.lastPathSegment}.png" else null)
                        }
                    }
                }
            } catch (_: IOException) {
                null
            }
        }

        override fun insert(u: Uri, values: ContentValues?): Uri = throw UnsupportedOperationException()
        override fun update(u: Uri, values: ContentValues?, s: String?, args: Array<String>?): Int = throw UnsupportedOperationException()
        override fun delete(u: Uri, s: String?, args: Array<String>?): Int = throw UnsupportedOperationException()
    }
}
