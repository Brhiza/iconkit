package com.alice.toast

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Intent
import android.database.Cursor
import android.database.MatrixCursor
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import com.orange.core.motion.OrangeNoSystemOverscroll
import com.orange.core.theme.OrangeTheme
import com.orange.core.theme.readSystemTexturedTier
import com.orange.core.theme.readSystemTouchLightEnabled
import com.orange.glass.LocalOrangeGlassQuality
import com.orange.glass.OrangeGlassQuality
import com.orange.navigation.OrangeAdaptiveScaffold
import com.orange.navigation.OrangeNavItem
import com.orange.navigation.OrangeNavStyle
import com.orange.navigation.rememberOrangeNavScrollBehavior
import com.orange.ui.OrangeBottomSheet
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

class MainActivity : ComponentActivity() {
    private lateinit var appState: ToastAppState

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val action = intent.action
        val picking = Intent.ACTION_PICK == action ||
            Intent.ACTION_GET_CONTENT == action ||
            "org.adw.launcher.icons.ACTION_PICK_ICON" == action ||
            "com.phonemetra.turbo.launcher.icons.ACTION_PICK_ICON" == action

        appState = ToastAppState(this, picking)
        appState.loadLibraryAsync()
        if (!picking) appState.ensureAppsLoaded()

        val initialTier = readSystemTexturedTier(this)
        val initialTouchLight = readSystemTouchLightEnabled(this)

        setContent {
            val darkTheme = isSystemInDarkTheme()
            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        AndroidColor.TRANSPARENT,
                        AndroidColor.TRANSPARENT,
                    ) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(
                        AndroidColor.TRANSPARENT,
                        AndroidColor.TRANSPARENT,
                    ) { darkTheme },
                )
                onDispose {}
            }

            val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
                val uri = res.data?.data
                val target = appState.pendingImportTarget
                appState.pendingImportTarget = null
                if (res.resultCode == RESULT_OK && uri != null && uri.scheme == "content" && target != null) {
                    appState.handlePickedLocalUri(uri, target)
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
                appState.iconLoader.run {
                    val bmp = appState.iconLoader.loadFullSync(key)
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        if (bmp == null) {
                            appState.toast("图标读取失败，请重新安装完整版本")
                            return@runOnUiThread
                        }
                        val profile = IconTone.Profile.load(this@MainActivity)
                        val active = profile.resolve(key)
                        val bg = profile.resolveBackdrop(key)
                        val processed = if (active != null || bg != null) IconTone.applyBitmap(bmp, active, bg) else null
                        try {
                            val scaled = Bitmap.createScaledBitmap(processed ?: bmp, 192, 192, true)
                            val uri = Uri.parse("content://$packageName.icons/$key")
                            setResult(
                                RESULT_OK,
                                Intent().setDataAndType(uri, "image/png")
                                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    .putExtra("icon", scaled),
                            )
                            finish()
                        } finally {
                            processed?.recycle()
                        }
                    }
                }
            }

            OrangeTheme(
                darkTheme = darkTheme,
                seedColor = Color(0xFFB04518),
                texturedTier = initialTier,
                touchLightEnabled = initialTouchLight,
            ) {
                CompositionLocalProvider(LocalOrangeGlassQuality provides OrangeGlassQuality.Balanced) {
                    OrangeNoSystemOverscroll {
                        val layoutDir = LocalLayoutDirection.current
                        val systemSafe = WindowInsets.systemBars.union(WindowInsets.displayCutout).asPaddingValues()
                        if (picking) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(OrangeTheme.colors.pageBackground),
                            ) {
                                LibraryScreen(
                                    state = appState,
                                    contentPadding = PaddingValues(
                                        start = systemSafe.calculateStartPadding(layoutDir),
                                        top = systemSafe.calculateTopPadding() + 4.dp,
                                        end = systemSafe.calculateEndPadding(layoutDir),
                                        bottom = systemSafe.calculateBottomPadding() + 12.dp,
                                    ),
                                    onPickForLauncher = onPickLauncherIcon,
                                )
                            }
                        } else {
                            LaunchedEffect(appState.selectedTab) {
                                if (appState.selectedTab == 1) {
                                    appState.ensureAppsLoaded()
                                }
                            }

                            BackHandler(
                                enabled = appState.inlineAppearanceTab != null ||
                                    appState.activeSubPage != null ||
                                    appState.choosingTarget != null ||
                                    appState.selectedTab != 0,
                            ) {
                                when {
                                    appState.inlineAppearanceTab != null -> appState.cancelInlineAppearance()
                                    appState.activeSubPage is AppSubPage.InstalledPackPicker && appState.browsingPackIcons != null ->
                                        appState.browsingPackIcons = null
                                    appState.activeSubPage != null -> appState.closeSubPage()
                                    appState.choosingTarget != null -> appState.cancelChoosing()
                                    else -> appState.selectedTab = 0
                                }
                            }

                            val navItems = remember(appState.redrawItems.size, appState.hasPendingChanges) {
                                listOf(
                                    OrangeNavItem("library", "图库", icon = { ToastGridIcon(size = 21.dp) }),
                                    OrangeNavItem(
                                        "apps",
                                        "本机",
                                        badgeCount = appState.redrawItems.size,
                                        icon = { ToastAppsIcon(size = 21.dp) },
                                    ),
                                    OrangeNavItem(
                                        "export",
                                        "导出",
                                        badgeCount = if (appState.hasPendingChanges) 1 else 0,
                                        icon = { ToastExportIcon(size = 21.dp) },
                                    ),
                                )
                            }
                            val navScrollBehavior = rememberOrangeNavScrollBehavior()
                            val hideNav = appState.choosingTarget != null ||
                                appState.activeSubPage != null ||
                                appState.inlineAppearanceTab != null

                            OrangeAdaptiveScaffold(
                                navItems = if (hideNav) emptyList() else navItems,
                                selectedIndex = appState.selectedTab,
                                onSelect = { appState.selectedTab = it },
                                modifier = Modifier.fillMaxSize(),
                                navStyle = OrangeNavStyle.Duo,
                                navScrollBehavior = navScrollBehavior,
                            ) { rawPadding ->
                                val contentPadding = PaddingValues(
                                    start = maxOf(rawPadding.calculateStartPadding(layoutDir), systemSafe.calculateStartPadding(layoutDir)),
                                    top = maxOf(rawPadding.calculateTopPadding(), systemSafe.calculateTopPadding()),
                                    end = maxOf(rawPadding.calculateEndPadding(layoutDir), systemSafe.calculateEndPadding(layoutDir)),
                                    bottom = maxOf(rawPadding.calculateBottomPadding(), systemSafe.calculateBottomPadding()),
                                )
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
                                        appState.toast("无法创建反馈文件，请检查系统文件管理")
                                    }
                                }
                                when (val subPage = appState.activeSubPage) {
                                    is AppSubPage.Feedback -> FeedbackPage(
                                        state = appState,
                                        session = subPage.session,
                                        contentPadding = contentPadding,
                                        onBack = { appState.closeSubPage() },
                                        onRequestSaveZip = saveFeedbackZip,
                                    )
                                    AppSubPage.Series -> SeriesIconsPage(
                                        state = appState,
                                        contentPadding = contentPadding,
                                        onBack = { appState.closeSubPage() },
                                    )
                                    is AppSubPage.InstalledPackPicker -> InstalledPackPickerPage(
                                        state = appState,
                                        targetApp = subPage.target,
                                        contentPadding = contentPadding,
                                        onBack = { appState.closeSubPage() },
                                    )
                                    AppSubPage.Overrides -> OverrideListPage(
                                        state = appState,
                                        contentPadding = contentPadding,
                                        onBack = { appState.closeSubPage() },
                                    )
                                    null -> when (appState.selectedTab) {
                                        0 -> LibraryScreen(
                                            state = appState,
                                            contentPadding = contentPadding,
                                            onPickForLauncher = onPickLauncherIcon,
                                            onRequestExportApk = { requestExportFile(ExportDialog.APK, false) },
                                        )
                                        1 -> AppsScreen(
                                            state = appState,
                                            contentPadding = contentPadding,
                                            onRequestExportApk = { requestExportFile(ExportDialog.APK, false) },
                                        ) { entry ->
                                            appState.pendingImportTarget = entry
                                            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
                                                .addCategory(Intent.CATEGORY_OPENABLE)
                                                .setType("image/*")
                                            try { imagePicker.launch(intent) }
                                            catch (_: Exception) {
                                                appState.pendingImportTarget = null
                                                appState.toast("未找到系统文件选择器")
                                            }
                                        }
                                        else -> ExportScreen(appState, contentPadding, onRequestCreateFile = requestExportFile)
                                    }
                                }

                                // Detail bottom sheets (phone / compact screens)
                                val activeIcon = appState.selectedIcon
                                OrangeBottomSheet(
                                    visible = appState.showIconDetailSheet && activeIcon != null,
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
                                    visible = appState.showAppDetailSheet && activeApp != null,
                                    onDismissRequest = { appState.showAppDetailSheet = false },
                                    title = activeApp?.label,
                                ) {
                                    if (activeApp != null) {
                                        AppDetailPanel(
                                            state = appState,
                                            app = activeApp,
                                            onPickImageFile = { entry ->
                                                appState.pendingImportTarget = entry
                                                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
                                                    .addCategory(Intent.CATEGORY_OPENABLE)
                                                    .setType("image/*")
                                                try { imagePicker.launch(intent) }
                                                catch (_: Exception) {
                                                    appState.pendingImportTarget = null
                                                    appState.toast("未找到系统文件选择器")
                                                }
                                            },
                                            onDismiss = { appState.showAppDetailSheet = false },
                                        )
                                    }
                                }

                                AppearanceSheet(appState)
                                SingleToneSheet(appState)
                                RedrawSheet(appState)
                                ExportConfirmSheet(appState, onRequestCreateFile = requestExportFile)
                                LocalIconConfirmSheet(appState)
                                AppDialogs(appState)
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::appState.isInitialized && !appState.picking && appState.selectedTab == 0 &&
            appState.choosingTarget == null && Updates.shouldAutoCheck(this)
        ) {
            appState.checkUpdates(manual = false)
        }
    }

    override fun onDestroy() {
        if (::appState.isInitialized) appState.shutdown()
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
            val preOpened: InputStream = try {
                IconLoader.openIconStatic(ctx, key)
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
                            try {
                                val out = if (active != null || bg != null) {
                                    transformed = IconTone.applyBitmap(bitmap, active, bg)
                                    transformed
                                } else {
                                    bitmap
                                }
                                out.compress(Bitmap.CompressFormat.PNG, 100, dest)
                            } finally {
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
