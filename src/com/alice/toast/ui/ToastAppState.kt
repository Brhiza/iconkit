package com.alice.toast

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
import java.io.BufferedReader
import java.io.File
import java.io.IOException
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.text.Collator
import java.util.Locale
import java.util.TreeMap
import java.util.TreeSet
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

const val TOAST_ALL = "全部"
const val TOAST_NO_LAUNCHER = "无独立入口"
val TOAST_COPYRIGHT: String
    get() = Product.ORIGINALS_COPYRIGHT

internal enum class WorkbenchView(val label: String) {
    MY_APPS("本机应用"),
    LIBRARY("全部图库"),
}

internal enum class AppsFilter(val label: String) {
    ALL("全部"),
    PENDING("待适配"),
    CUSTOM("已自选"),
    BY_PACKAGE("按包名"),
}

internal enum class LibraryMode(private val rawLabel: String) {
    ORIGINAL("原创"),
    GENERIC("通用"),
    SMARTISAN("原版"),
    FAVORITES("收藏");

    val label: String
        get() = if (this == SMARTISAN) Product.ORIGINALS_LABEL else rawLabel
}

private val SHORT_LABELS = mapOf(
    "Google Play 游戏" to "Play 游戏",
    "Google 云端硬盘" to "Google 云盘",
)

@Immutable
data class ToastIconEntry(
    val id: String,
    val name: String,
    val nameLower: String,
    val section: String,
    val packages: String,
    val original: String,
    val keywords: String,
    val launcherNote: String,
    val officialOnly: Boolean,
) {
    val shortLabel: String get() = SHORT_LABELS[name] ?: name
    fun matchesSection(type: String): Boolean =
        type == TOAST_ALL || section == type || (type == TOAST_NO_LAUNCHER && launcherNote.isNotEmpty())
    fun searchRank(q: String): Int = when {
        nameLower == q -> 0
        nameLower.startsWith(q) -> 1
        nameLower.contains(q) -> 2
        else -> 3
    }
    fun replaced(enabled: Boolean): Boolean = enabled && original.isNotEmpty()
    fun key(enabled: Boolean): String = if (replaced(enabled)) "s/$original" else "t/$id"
}

data class SingleToneTarget(val key: String, val label: String)
data class AssignIconTarget(val iconKey: String, val iconLabel: String)
data class RedrawTarget(val iconId: String, val iconName: String, val component: String, val appLabel: String)
@Immutable
internal data class IconVariantOption(val key: String, val label: String)
internal data class FeedbackSession(
    val redrawOnly: Boolean,
    val focusedAppId: String? = null,
    val preselectedAppIds: Set<String> = emptySet(),
    val extraApps: List<CustomUiApps.Entry> = emptyList(),
)

internal sealed class AppSubPage {
    data class Feedback(val session: FeedbackSession) : AppSubPage()
    data class InstalledPackPicker(val target: CustomUiApps.Entry) : AppSubPage()
    data object SystemPackages : AppSubPage()
    data object About : AppSubPage()
    data object GlassStyles : AppSubPage()
    data object ToneStudio : AppSubPage()
}
data class LocalConfirmState(val bitmap: Bitmap, val entryId: String, val entryLabel: String)
data class ExportResultState(
    val failed: Boolean,
    val message: String,
    val installApkFile: File? = null,
    val needsInstallPermission: Boolean = false,
    val needsUninstallConflict: Boolean = false,
    val isFeedbackZip: Boolean = false,
    val savedUri: Uri? = null,
    val savedMime: String? = null,
    val isVivoItz: Boolean = false,
    val sentRedrawKeys: List<String> = emptyList(),
)

internal class ToastAppState(
    context: Context,
    val picking: Boolean,
) {
    private val appContext = context.applicationContext
    private val packPrefs = appContext.getSharedPreferences("personal_pack", Context.MODE_PRIVATE)
    private val appearancePrefs = IconTone.appearancePrefs(appContext)
    private val favPrefs = appContext.getSharedPreferences("favorites", Context.MODE_PRIVATE)
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val prefsMutex = Mutex()
    private val isShutdown = AtomicBoolean(false)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var pendingForceAppsReload = false
    private var openPackIconsJob: Job? = null
    val iconLoader = IconLoader(appContext).also { it.preloadResIds() }
    val redrawStore = RedrawStore(appContext)

    val availableLibraryModes: List<LibraryMode> = if (Product.SMARTISAN) {
        listOf(LibraryMode.ORIGINAL, LibraryMode.GENERIC, LibraryMode.SMARTISAN, LibraryMode.FAVORITES)
    } else {
        listOf(LibraryMode.ORIGINAL, LibraryMode.GENERIC, LibraryMode.FAVORITES)
    }

    var workbenchView by mutableStateOf(WorkbenchView.MY_APPS)
    var libraryMode by mutableStateOf(LibraryMode.ORIGINAL)
    var librarySection by mutableStateOf(TOAST_ALL)
    var libraryQuery by mutableStateOf("")
    var libraryLoading by mutableStateOf(true)
    var libraryError by mutableStateOf<String?>(null)
    var library by mutableStateOf<List<ToastIconEntry>>(emptyList())
        private set
    private var libraryIds: Set<String> = emptySet()
    private var libraryById: Map<String, ToastIconEntry> = emptyMap()
    private var aliasToBase: Map<String, String> = emptyMap()
    private var altVariantsByBaseId: Map<String, List<ToastIconEntry>> = emptyMap()
    private var baseByAltId: Map<String, ToastIconEntry> = emptyMap()
    private var officialByPkg: Map<String, List<ToastIconEntry>> = emptyMap()
    private var keyLabels: Map<String, String> = emptyMap()
    var libraryCategories by mutableStateOf<List<String>>(emptyList())
        private set
    private val ctrlRegex = Regex("[\\p{Cntrl}]")
    @Volatile private var favIds: Set<String> = emptySet()
    @Volatile private var favOrigIds: Set<String> = emptySet()
    var favVersion by mutableIntStateOf(0)
        private set

    var apps by mutableStateOf<CustomUiApps?>(null)
        private set
    var appsLoading by mutableStateOf(false)
    var appsError by mutableStateOf<String?>(null)
    var appsFilter by mutableStateOf(AppsFilter.ALL)
    var appsQuery by mutableStateOf("")

    var systemPackages by mutableStateOf<List<CustomUiApps.PackageEntry>?>(null)
        private set
    var systemPackagesLoading by mutableStateOf(false)
    var systemPackagesError by mutableStateOf<String?>(null)

    var choices by mutableStateOf<Map<String, String>>(loadInitialChoices())
        private set
    var preferOriginals by mutableStateOf(if (Product.SMARTISAN) packPrefs.getBoolean("prefer_original", false) else false)
        private set
    var seriesIcons by mutableStateOf(SeriesIcons.EMPTY)
        private set
    var regionSeries by mutableStateOf(RegionSeries.EMPTY)
        private set
    var enabledSeries by mutableStateOf(loadEnabledSeries())
        private set
    var glassIconTuning by mutableStateOf(GlassIconTuning.EMPTY)
        private set
    var brandColors by mutableStateOf(BrandColorTable.EMPTY)
        private set
    var toneProfile by mutableStateOf(IconTone.Profile.load(appearancePrefs, GlassIconTuning.EMPTY, BrandColorTable.EMPTY))
        private set
    private var cachedStyleGlobal: IconTone? = null
    private var cachedStyleBackdrop: IconBackdrop? = null
    private var cachedStyleProfile: IconTone.Profile? = null
    private val resolvedBackdropCache = HashMap<String, IconBackdrop?>()
    private val resolvedToneCache = HashMap<String, IconTone?>()
    var redrawItems by mutableStateOf<List<RedrawStore.Item>>(redrawStore.list())
        private set
    var redrawIconIds by mutableStateOf<Set<String>>(redrawItems.mapTo(HashSet()) { it.iconId })
        private set
    var vivoCompat192 by mutableStateOf(packPrefs.getBoolean("vivo_compat_192", false))
        private set
    var exportDynamicIcons by mutableStateOf(packPrefs.getBoolean("export_dynamic_icons", true))
        private set
    var exportFullTheme by mutableStateOf(packPrefs.getBoolean("export_full_theme", true))
        private set
    var dynamicSupport by mutableStateOf(ThemeExport.DynamicSupport.NONE)
        private set
    var fullThemeSupport by mutableStateOf(ThemeExport.FullThemeSupport.NONE)
        private set
    var preferredExportFormat by mutableStateOf(loadPreferredExportFormat())
        private set
    var preferredExportDeviceOnly by mutableStateOf(packPrefs.getBoolean("last_export_device_only", true))
        private set

    // Active detail selections (used by both TwoPane on foldable/tablet and BottomSheet on phone)
    var selectedIcon by mutableStateOf<ToastIconEntry?>(null)
    var selectedApp by mutableStateOf<CustomUiApps.Entry?>(null)

    // Modal sheets & dialogs
    var showIconDetailSheet by mutableStateOf(false)
    var showAppDetailSheet by mutableStateOf(false)
    var showSizeDock by mutableStateOf(false)
    var liveBackdropDraft by mutableStateOf<IconBackdrop?>(null)
    var liveToneDraft by mutableStateOf<IconTone?>(null)
    var comparingOriginalAppearance by mutableStateOf(false)
    var activeSubPage by mutableStateOf<AppSubPage?>(null)
    var hasPendingChanges by mutableStateOf(packPrefs.getBoolean("pending_export_changes", false))
        private set
    var quickPickerTarget by mutableStateOf<CustomUiApps.Entry?>(null)
    var assignIconTarget by mutableStateOf<AssignIconTarget?>(null)
    var showClearAllChoicesConfirm by mutableStateOf(false)
    var showExportSheet by mutableStateOf(false)
    var showSeriesSheet by mutableStateOf(false)
    var showSponsorSheet by mutableStateOf(false)
    var showAppearanceRecipeSheet by mutableStateOf(false)
    var showOverridesSheet by mutableStateOf(false)
    var savedAppearancePresets by mutableStateOf<List<AppearanceRecipe.SavedPreset>>(loadSavedAppearancePresets())
        private set
    var singleToneTarget by mutableStateOf<SingleToneTarget?>(null)
    var redrawTarget by mutableStateOf<RedrawTarget?>(null)
    var installedPacksMap by mutableStateOf<Map<String, String>>(emptyMap())
    var openingPackTitle by mutableStateOf<String?>(null)
        private set
    var browsingPackIcons by mutableStateOf<Pair<String, IconSources.PackIcons>?>(null)
    var localConfirm by mutableStateOf<LocalConfirmState?>(null)
    var exportResult by mutableStateOf<ExportResultState?>(null)
    var pendingInstallApk by mutableStateOf<File?>(null)
    var pendingConflictUninstall: Boolean = false
    var installedCustomPack by mutableStateOf<CustomPack.InstalledInfo?>(null)
        private set

    fun refreshInstalledCustomPack() {
        installedCustomPack = CustomPack.inspectInstalled(appContext)
    }
    var updateDialogData by mutableStateOf<JSONObject?>(null)

    var previewBackdropMode by mutableStateOf(loadPreviewBackdropMode())
        private set
    var customWallpaperBitmap by mutableStateOf<Bitmap?>(null)
        private set
    var customBackdropPlates by mutableStateOf<List<BackdropImageStore.CustomPlateInfo>>(emptyList())
        private set
    var systemWallpaperBrush by mutableStateOf<Brush>(GlassShowcaseBrush)
        private set
    var wallpaperPaletteColors by mutableStateOf<List<Int>>(emptyList())
        private set

    val hasBackdropStudio: Boolean
        get() = Product.BACKDROP

    val isGlassPack: Boolean
        get() = "glass" == Product.STYLE

    val liveSystemWallpaperActive: Boolean
        get() = !picking && activeSubPage == null && effectiveShowcaseActive() &&
            previewBackdropMode == PreviewBackdropMode.SYSTEM

    // Export background job state
    var exportBusy by mutableStateOf(false)
        private set
    var exportStatus by mutableStateOf("正在准备图标…")
        private set
    private var exportCancelToken = AtomicBoolean(false)

    // Feedback & SAF pending targets (persisted across Activity recreation)
    var pendingFeedbackFile: File? = null
    var pendingFeedbackRedrawKeys: List<String> = emptyList()
    var pendingImportTargetId: String? = null
    var pendingImportTargetLabel: String? = null
    var pendingExportFormat: ExportDialog? = null
    var pendingExportDeviceOnly: Boolean = false

    fun setPendingImportTarget(entry: CustomUiApps.Entry?) {
        pendingImportTargetId = entry?.id
        pendingImportTargetLabel = entry?.label
    }

    fun savePendingState(outState: Bundle) {
        pendingExportFormat?.let { outState.putString("pending_export_fmt", it.name) }
        outState.putBoolean("pending_export_dev_only", pendingExportDeviceOnly)
        pendingImportTargetId?.let { outState.putString("pending_import_id", it) }
        pendingImportTargetLabel?.let { outState.putString("pending_import_label", it) }
        pendingFeedbackFile?.takeIf { it.isFile }?.let { outState.putString("pending_feedback_path", it.absolutePath) }
        if (pendingFeedbackRedrawKeys.isNotEmpty()) {
            outState.putStringArrayList("pending_feedback_redraws", ArrayList(pendingFeedbackRedrawKeys))
        }
        pendingInstallApk?.takeIf { it.isFile }?.let { outState.putString("pending_install_apk", it.absolutePath) }
        outState.putBoolean("pending_conflict_uninstall", pendingConflictUninstall)
        outState.putString("workbench_view", workbenchView.name)
        outState.putString("apps_filter", appsFilter.name)
    }

    fun restorePendingState(inState: Bundle) {
        pendingExportFormat = inState.getString("pending_export_fmt")?.let { name ->
            runCatching { ExportDialog.valueOf(name) }.getOrNull()
        }
        pendingExportDeviceOnly = inState.getBoolean("pending_export_dev_only", false)
        pendingImportTargetId = inState.getString("pending_import_id")
        pendingImportTargetLabel = inState.getString("pending_import_label")
        pendingFeedbackFile = inState.getString("pending_feedback_path")
            ?.let(::File)
            ?.takeIf { it.isFile }
        pendingFeedbackRedrawKeys = inState.getStringArrayList("pending_feedback_redraws")?.toList().orEmpty()
        pendingInstallApk = inState.getString("pending_install_apk")
            ?.let(::File)
            ?.takeIf { it.isFile }
        pendingConflictUninstall = inState.getBoolean("pending_conflict_uninstall", false)
        inState.getString("workbench_view")?.let { name ->
            runCatching { WorkbenchView.valueOf(name) }.getOrNull()?.let { workbenchView = it }
        }
        inState.getString("apps_filter")?.let { name ->
            runCatching { AppsFilter.valueOf(name) }.getOrNull()?.let { appsFilter = it }
        }
    }

    // Updates state
    val versionName: String = Updates.versionName(appContext)
    var autoUpdate by mutableStateOf(Updates.isAutomatic(appContext))
        private set
    var hasPendingUpdateReminder by mutableStateOf(Updates.hasPending(appContext))
        private set
    var checkingUpdate by mutableStateOf(false)
        private set

    private fun loadInitialChoices(): Map<String, String> {
        val map = TreeMap<String, String>()
        packPrefs.all.forEach { (k, v) ->
            if (v !is String) return@forEach
            if (k.startsWith(IconTone.Profile.OVERRIDE_PREFIX) || k.startsWith(IconTone.Profile.STYLE_OVERRIDE_PREFIX)) return@forEach
            val slash = k.indexOf('/')
            if (slash <= 0 || slash == k.length - 1 || slash != k.lastIndexOf('/')) return@forEach
            if (!(v.startsWith("t/") || v.startsWith("s/") || v.startsWith("r/") || v.startsWith("u/"))) return@forEach
            if (Product.SMARTISAN || !v.startsWith("s/")) map[k] = v
        }
        return map
    }

    private fun loadEnabledSeries(): Set<String> {
        val raw = packPrefs.getStringSet("enabled_series", null) ?: return emptySet()
        return TreeSet(raw)
    }

    private fun loadPreferredExportFormat(): ExportDialog {
        val raw = packPrefs.getString("last_export_format", null) ?: return ExportDialog.APK
        val parsed = runCatching { ExportDialog.valueOf(raw) }.getOrNull() ?: return ExportDialog.APK
        return if (parsed == ExportDialog.COMPAT) ExportDialog.VIVO else parsed
    }

    private fun loadPreviewBackdropMode(): PreviewBackdropMode =
        PreviewBackdropMode.fromPref(packPrefs.getString("preview_backdrop_mode", null))

    private fun loadSavedAppearancePresets(): List<AppearanceRecipe.SavedPreset> =
        AppearanceRecipe.loadSaved(appearancePrefs)

    fun setPreviewBackdropModeValue(mode: PreviewBackdropMode) {
        previewBackdropMode = mode
        packPrefs.edit().putString("preview_backdrop_mode", mode.prefValue).apply()
        refreshActiveWallpaperPalette()
    }

    fun loadCustomWallpaperAsync() {
        appScope.launch {
            val (bmp, plates) = withContext(Dispatchers.IO) {
                PreviewWallpaper.loadCustom(appContext) to BackdropImageStore.listCustomPlates(appContext)
            }
            customBackdropPlates = plates
            if (bmp != null) {
                customWallpaperBitmap = bmp
                refreshActiveWallpaperPalette()
            } else if (previewBackdropMode == PreviewBackdropMode.CUSTOM) {
                setPreviewBackdropModeValue(PreviewBackdropMode.SYSTEM)
            }
        }
    }

    fun refreshCustomBackdropPlates() {
        appScope.launch {
            customBackdropPlates = withContext(Dispatchers.IO) {
                BackdropImageStore.listCustomPlates(appContext)
            }
        }
    }

    fun importCustomBackdrop(uri: Uri) {
        appScope.launch {
            val imported = withContext(Dispatchers.IO) { BackdropImageStore.importCustomPlate(appContext, uri) }
            if (imported == null) {
                toast("无法读取底板图片，请选择 PNG、JPEG 或 WebP")
            } else {
                customBackdropPlates = withContext(Dispatchers.IO) { BackdropImageStore.listCustomPlates(appContext) }
                iconLoader.clearBackdropCache()
                comparingOriginalAppearance = false
                ensureAppearanceDraftInitialized()
                val curBd = effectiveBackdrop()
                val curTn = effectiveGlobalTone()
                val nextBd = IconBackdrop(
                    IconBackdrop.STYLE_IMAGE_PLATE, 24, 64, IconBackdrop.DEFAULT_INSET,
                    curBd.official, curBd.local,
                    if (imported.hasNativeAlpha) 0 else 44,
                    !imported.hasNativeAlpha,
                    IconBackdrop.GLASS_TINT_CLEAR, 0, 0, IconBackdrop.BRAND_MODE_MIX, IconBackdrop.DEFAULT_CUSTOM_COLOR,
                    if (imported.isDark) 20 else 90, 0, 0, 52,
                    IconBackdrop.DEFAULT_LIGHT_ANGLE, IconBackdrop.DEFAULT_RIM_WIDTH, 0, 0, 18,
                    IconBackdrop.TEXTURE_NONE, 0, IconBackdrop.DEFAULT_SECONDARY_COLOR, false,
                    0, 0, 50, imported.key,
                )
                val nextTn = curTn.copy(
                    fgStyle = IconTone.FG_ORIGINAL,
                    fgGlow = 0,
                    fgShadow = if (imported.isDark) 54 else 28,
                )
                updateBackdropDraft(nextBd)
                updateToneDraft(nextTn)
                toast("已导入自定义底板：${imported.label}")
            }
        }
    }

    fun deleteCustomBackdrop(id: String) {
        appScope.launch {
            withContext(Dispatchers.IO) { BackdropImageStore.deleteCustomPlate(appContext, id) }
            customBackdropPlates = withContext(Dispatchers.IO) { BackdropImageStore.listCustomPlates(appContext) }
            iconLoader.clearBackdropCache()
            val curBd = effectiveBackdrop()
            if (curBd.plateImageKey == BackdropImageStore.CUSTOM_KEY_PREFIX + id) {
                val (nb, nt) = applyImagePlateVariantDefaults(curBd, 0, effectiveGlobalTone())
                updateBackdropDraft(nb)
                updateToneDraft(nt)
            }
            toast("已删除自定义底板")
        }
    }

    fun refreshSystemWallpaperColors() {
        appScope.launch {
            val (brush, palette) = withContext(Dispatchers.IO) {
                PreviewWallpaper.readSystemColors(appContext) to
                    PreviewWallpaper.activeWallpaperColors(appContext, previewBackdropMode, customWallpaperBitmap)
            }
            systemWallpaperBrush = brush
            wallpaperPaletteColors = palette
        }
    }

    private fun refreshActiveWallpaperPalette() {
        val modeSnap = previewBackdropMode
        val bmpSnap = customWallpaperBitmap
        appScope.launch {
            wallpaperPaletteColors = withContext(Dispatchers.IO) {
                PreviewWallpaper.activeWallpaperColors(appContext, modeSnap, bmpSnap)
            }
        }
    }

    fun importPreviewWallpaper(uri: Uri) {
        appScope.launch {
            val bmp = withContext(Dispatchers.IO) { PreviewWallpaper.importFromUri(appContext, uri) }
            if (bmp == null) {
                toast("无法读取壁纸图片，请选择 PNG、JPEG 或 WebP")
            } else {
                customWallpaperBitmap = bmp
                setPreviewBackdropModeValue(PreviewBackdropMode.CUSTOM)
                toast("已切换相册预览壁纸")
            }
        }
    }

    fun rememberExportPreference(format: ExportDialog, deviceOnly: Boolean) {
        val normalized = if (format == ExportDialog.COMPAT) ExportDialog.VIVO else format
        preferredExportFormat = normalized
        preferredExportDeviceOnly = deviceOnly
        packPrefs.edit()
            .putString("last_export_format", normalized.name)
            .putBoolean("last_export_device_only", deviceOnly)
            .apply()
    }

    fun setPreferredExportDeviceOnlyValue(deviceOnly: Boolean) {
        preferredExportDeviceOnly = deviceOnly
        packPrefs.edit().putBoolean("last_export_device_only", deviceOnly).apply()
    }

    fun resolvedExportFormat(base: ExportDialog = preferredExportFormat): ExportDialog =
        if (base == ExportDialog.VIVO && vivoCompat192) ExportDialog.COMPAT else base

    fun toast(msg: String) {
        Toast.makeText(appContext, msg, Toast.LENGTH_LONG).show()
    }

    fun loadLibraryAsync() {
        if (library.isNotEmpty()) return
        libraryLoading = true
        libraryError = null
        iconLoader.execute {
            try {
                val snapshot = PackAssetsRepository.load(appContext)
                val loadedTuning = IconTone.Profile.loadGlassTuning(appContext)
                val loadedBrandColors = IconTone.Profile.loadBrandColors(appContext)
                val loadedProfile = IconTone.Profile.load(appearancePrefs, loadedTuning, loadedBrandColors)
                val loadedDynamicSupport = ThemeExport.detectDynamicSupport(appContext)
                val loadedFullThemeSupport = ThemeExport.detectFullThemeSupport(appContext)
                val aliases = snapshot.searchAliases
                val inactive = snapshot.noLauncherNotes
                val data = ArrayList<ToastIconEntry>(snapshot.catalogLines.size + snapshot.officialVariantLines.size)
                for (line in snapshot.catalogLines) {
                    if (!line.startsWith("calendar_d")) {
                        data.add(parseIconLine(line, aliases, inactive, false))
                    }
                }
                if (data.isEmpty()) throw IOException("empty catalog")
                if (Product.SMARTISAN) {
                    for (line in snapshot.officialVariantLines) {
                        data.add(parseIconLine(resolveArchiveLabel(line), aliases, inactive, true))
                    }
                }
                val aliasMap = snapshot.aliasToBase
                val ids = HashSet<String>()
                val byId = HashMap<String, ToastIconEntry>()
                val primaryByName = HashMap<String, ToastIconEntry>()
                val labels = HashMap<String, String>()
                val secs = TreeSet<String>(Collator.getInstance(Locale.CHINA))
                val offByPkg = HashMap<String, MutableList<ToastIconEntry>>()
                for (icon in data) {
                    if (!icon.officialOnly) {
                        ids.add(icon.id)
                        byId[icon.id] = icon
                        labels.putIfAbsent("t/${icon.id}", icon.name)
                        if (!icon.name.contains(" · 备选") && !icon.id.contains("_v")) {
                            primaryByName.putIfAbsent(icon.name, icon)
                        }
                    } else if (Product.SMARTISAN) {
                        icon.packages.split(' ').forEach { pkg ->
                            if (pkg.isNotEmpty()) offByPkg.getOrPut(pkg) { ArrayList() }.add(icon)
                        }
                    }
                    if (icon.original.isNotEmpty()) {
                        labels.putIfAbsent("s/${icon.original}", icon.name)
                    }
                    secs.add(icon.section)
                }
                val altsByBase = HashMap<String, MutableList<ToastIconEntry>>()
                val baseByAlt = HashMap<String, ToastIconEntry>()
                val altSuffix = Regex("^(.+)_v[0-9a-zA-Z]+$")
                for (icon in data) {
                    if (icon.officialOnly) continue
                    val idMatch = altSuffix.matchEntire(icon.id)?.groupValues?.get(1)
                    val baseFromId = idMatch?.let { byId[it] }
                    val baseFromName = if (baseFromId == null && icon.name.contains(" · 备选")) {
                        primaryByName[icon.name.substringBefore(" · 备选")]
                    } else null
                    val base = (baseFromId ?: baseFromName)?.takeIf { it.id != icon.id } ?: continue
                    val list = altsByBase.getOrPut(base.id) { ArrayList() }
                    if (list.none { it.id == icon.id }) list.add(icon)
                    baseByAlt.putIfAbsent(icon.id, base)
                }
                secs.add(TOAST_NO_LAUNCHER)
                val loadedSeries = snapshot.seriesIcons
                val loadedRegion = snapshot.regionSeries
                for (entry in loadedSeries.entries()) {
                    val baseName = labels["t/${entry.iconId}"] ?: entry.iconId
                    labels.putIfAbsent("r/${entry.targetId}", "$baseName · ${entry.seriesName}系列")
                }
                for (re in loadedRegion.entries()) {
                    val synth = RegionSeries.syntheticId(re.iconId, re.badge)
                    if (synth != null) labels.putIfAbsent("r/$synth", "${re.label} · ${re.badge}")
                }
                val loadedFavIds = HashSet<String>()
                val loadedFavOrigIds = HashSet<String>()
                favPrefs.all.forEach { (k, v) ->
                    if (v != true) return@forEach
                    if (k.startsWith("original_")) loadedFavOrigIds.add(k.removePrefix("original_"))
                    else loadedFavIds.add(k)
                }
                val hasNoLauncher = data.any { !it.officialOnly && it.launcherNote.isNotEmpty() }
                val orderedCats = ArrayList<String>(secs.size + 1).apply {
                    addAll(secs)
                    remove(TOAST_NO_LAUNCHER)
                    if (hasNoLauncher) add(TOAST_NO_LAUNCHER)
                }
                runOnMain {
                    glassIconTuning = loadedTuning
                    brandColors = loadedBrandColors
                    toneProfile = loadedProfile
                    dynamicSupport = loadedDynamicSupport
                    fullThemeSupport = loadedFullThemeSupport
                    library = data
                    libraryIds = ids
                    libraryById = byId
                    aliasToBase = aliasMap
                    altVariantsByBaseId = altsByBase
                    baseByAltId = baseByAlt
                    officialByPkg = offByPkg
                    keyLabels = labels
                    libraryCategories = orderedCats
                    seriesIcons = loadedSeries
                    regionSeries = loadedRegion
                    favIds = loadedFavIds
                    favOrigIds = loadedFavOrigIds
                    favVersion++
                    libraryLoading = false
                }
            } catch (e: Exception) {
                android.util.Log.e("ToastAppState", "loadLibraryAsync failed", e)
                runOnMain {
                    libraryLoading = false
                    libraryError = "图标目录读取失败，请重新安装完整版本"
                }
            }
        }
    }

    private fun parseIconLine(
        line: String,
        aliases: Map<String, String>,
        inactive: Map<String, String>,
        officialOnly: Boolean,
    ): ToastIconEntry {
        val fields = line.split('\t')
        val id = fields[0]
        val name = fields[1]
        val section = fields[2]
        val packages = fields[3]
        val original = if (Product.SMARTISAN && fields.size > 4) fields[4] else ""
        val notes = packages.split(' ').mapNotNull { inactive[it] }
        val launcherNote = notes.joinToString("\n")
        val extra = if (fields.size > 5) fields[5] else ""
        val kw = "$extra ${if (launcherNote.isEmpty()) "" else "$TOAST_NO_LAUNCHER "}$name $packages $section $id ${aliases[id].orEmpty()}".lowercase(Locale.ROOT)
        return ToastIconEntry(id, name, name.lowercase(Locale.ROOT), section, packages, original, kw, launcherNote, officialOnly)
    }

    private fun resolveArchiveLabel(line: String): String {
        if (!line.endsWith("\tpending")) return line
        val row = line.split('\t').toMutableList()
        if (row.size != 7) return line
        val titleText = row[1]
        try {
            val pm = appContext.packageManager
            val local = pm.getApplicationLabel(pm.getApplicationInfo(row[3], 0))
                ?.toString()?.replace(ctrlRegex, " ")?.trim().orEmpty()
            if (local.isNotEmpty() && local.length <= 100 && local != row[3]) {
                val suffix = titleText.indexOf(" · ")
                row[1] = local + if (suffix < 0) "" else titleText.substring(suffix)
                row[5] = "$titleText ${row[5]}"
                return row.joinToString("\t")
            }
        } catch (_: Exception) {}
        row[1] = "$titleText（待核验）"
        return row.joinToString("\t")
    }

    fun isOriginal(icon: ToastIconEntry): Boolean = isOriginalForMode(icon, libraryMode)

    fun isOriginalForMode(icon: ToastIconEntry, mode: LibraryMode): Boolean {
        if (!Product.SMARTISAN) return false
        val useFavOrig = mode == LibraryMode.FAVORITES && icon.id in favOrigIds
        return icon.replaced(icon.officialOnly || mode == LibraryMode.SMARTISAN || useFavOrig)
    }

    fun inLibraryMode(icon: ToastIconEntry): Boolean = inLibraryMode(icon, libraryMode)

    fun inLibraryMode(icon: ToastIconEntry, mode: LibraryMode): Boolean = when (mode) {
        LibraryMode.GENERIC -> icon.id.startsWith("generic_")
        LibraryMode.SMARTISAN -> Product.SMARTISAN && icon.original.isNotEmpty()
        LibraryMode.FAVORITES -> icon.id in favIds &&
            (Product.SMARTISAN || icon.id !in favOrigIds)
        LibraryMode.ORIGINAL -> !icon.officialOnly
    }

    fun filteredLibrary(sectionOverride: String = librarySection, queryOverride: String = libraryQuery): List<ToastIconEntry> {
        val q = queryOverride.trim().lowercase(Locale.ROOT)
        val raw = library.filter { it.keywords.contains(q) && inLibraryMode(it) && it.matchesSection(sectionOverride) }
        val sorted = if (q.isNotEmpty()) raw.sortedBy { it.searchRank(q) } else raw
        if (libraryMode != LibraryMode.SMARTISAN) return sorted
        val seen = HashSet<String>()
        return sorted.filter { seen.add(it.original) }
    }

    fun isFavorite(iconId: String): Boolean {
        favVersion // subscribe to updates
        return iconId in favIds
    }

    fun toggleFavorite(icon: ToastIconEntry) {
        val isOrig = isOriginal(icon)
        val saved = icon.id in favIds
        if (saved) {
            favIds = favIds - icon.id
            favOrigIds = favOrigIds - icon.id
            favPrefs.edit().remove(icon.id).remove("original_${icon.id}").apply()
            toast("已取消收藏")
        } else {
            favIds = favIds + icon.id
            favOrigIds = if (isOrig) favOrigIds + icon.id else favOrigIds - icon.id
            favPrefs.edit().putBoolean(icon.id, true).putBoolean("original_${icon.id}", isOrig).apply()
            toast("已收藏")
        }
        favVersion++
    }

    fun hasIcon(id: String): Boolean = id in libraryIds

    fun sampleToastKeys(count: Int): List<String> =
        library.asSequence().filter { !it.officialOnly }.take(count).map { "t/${it.id}" }.toList()

    fun singleToneReferenceKeys(excludeKey: String): List<String> {
        val result = ArrayList<String>(8)
        val seen = HashSet<String>()
        fun tryAdd(candidate: String) {
            if (result.size >= 8 || candidate == excludeKey || !seen.add(candidate)) return
            result.add(candidate)
        }
        val benchmarks = listOf(
            "iconbe3df197", "icon9b94ba82", "icon2613de68", "icona992a3d6",
            "icone350847b", "icon34b2a969", "iconf7872952", "cn_douyin", "toast_self",
        )
        for (id in benchmarks) {
            if (id == "toast_self" || hasIcon(id)) tryAdd("t/$id")
        }
        apps?.entries?.asSequence()?.mapNotNull { it.toast }?.take(6)?.forEach { id ->
            if (hasIcon(id)) tryAdd("t/$id")
        }
        sampleToastKeys(8).forEach(::tryAdd)
        return if (result.isEmpty()) listOf(excludeKey) else result
    }

    fun labelForKey(key: String?): String {
        if (key == null) return "未知图标"
        if (key == "t/toast_self") return Product.NAME
        if (key.startsWith("u/")) {
            val match = apps?.entries?.firstOrNull { choices[it.id] == key }
            return if (match != null) "${match.label}（导入）" else "自选导入图"
        }
        return keyLabels[key] ?: key.removePrefix("t/").removePrefix("s/")
    }

    fun ensureAppsLoaded(force: Boolean = false) {
        if (appsLoading) {
            if (force) pendingForceAppsReload = true
            return
        }
        if (!force && apps != null) return
        appsLoading = true
        appsError = null
        val ids = HashSet(choices.keys)
        appScope.launch {
            try {
                val loaded = withContext(Dispatchers.IO) { CustomUiApps(appContext, ids) }
                apps = loaded
                appsLoading = false
            } catch (_: Exception) {
                appsLoading = false
                appsError = "应用列表读取失败，请点击刷新重试"
            }
            if (pendingForceAppsReload && !isShutdown.get()) {
                pendingForceAppsReload = false
                ensureAppsLoaded(force = true)
            }
        }
    }

    fun setVivoCompat192Value(on: Boolean) {
        vivoCompat192 = on
        packPrefs.edit().putBoolean("vivo_compat_192", on).apply()
    }

    fun setExportDynamicIconsValue(on: Boolean) {
        exportDynamicIcons = on
        packPrefs.edit().putBoolean("export_dynamic_icons", on).apply()
    }

    fun setExportFullThemeValue(on: Boolean) {
        exportFullTheme = on
        packPrefs.edit().putBoolean("export_full_theme", on).apply()
    }

    fun trimMemory(aggressive: Boolean) {
        iconLoader.trimMemory(aggressive)
        IconForegroundPipeline.clearCaches()
        resolvedBackdropCache.clear()
        resolvedToneCache.clear()
        cachedStyleGlobal = null
        cachedStyleBackdrop = null
        cachedStyleProfile = null
    }

    fun setPreferOriginalsValue(on: Boolean) {
        if (!Product.SMARTISAN) return
        preferOriginals = on
        packPrefs.edit().putBoolean("prefer_original", on).apply()
        markPendingChanges()
    }

    fun toggleSeries(seriesId: String, on: Boolean) {
        val next = TreeSet(enabledSeries).apply {
            if (on) add(seriesId) else remove(seriesId)
        }
        enabledSeries = next
        packPrefs.edit().putStringSet("enabled_series", HashSet(next)).apply()
        markPendingChanges()
    }

    fun toggleAllSeries(on: Boolean) {
        val allIds = ArrayList(seriesIcons.groups().map { it.id })
        if (!regionSeries.isEmpty()) allIds.add(RegionSeries.SERIES_ID)
        val next = if (on) TreeSet(allIds) else TreeSet()
        enabledSeries = next
        packPrefs.edit().putStringSet("enabled_series", HashSet(next)).apply()
        markPendingChanges()
    }

    fun effectiveSeriesOverrides(): Map<String, String> {
        val base = LinkedHashMap(seriesIcons.overridesFor(enabledSeries))
        if (RegionSeries.SERIES_ID in enabledSeries && !regionSeries.isEmpty()) {
            base.putAll(regionSeries.overridesFor(base))
        }
        return base
    }

    fun openFeedback(
        redrawOnly: Boolean = false,
        focusedAppId: String? = null,
        preselectedAppIds: Set<String> = emptySet(),
        extraApps: List<CustomUiApps.Entry> = emptyList(),
    ) {
        activeSubPage = AppSubPage.Feedback(FeedbackSession(redrawOnly, focusedAppId, preselectedAppIds, extraApps))
    }

    fun openSystemPackages() {
        activeSubPage = AppSubPage.SystemPackages
        ensureSystemPackagesLoaded()
    }

    fun ensureSystemPackagesLoaded(force: Boolean = false) {
        if (systemPackagesLoading || (!force && systemPackages != null)) return
        systemPackagesLoading = true
        systemPackagesError = null
        val launcherIds = apps?.entries?.mapTo(HashSet()) { it.id } ?: emptySet()
        appScope.launch {
            try {
                val loaded = withContext(Dispatchers.IO) {
                    CustomUiApps.listInstalledPackages(appContext, launcherIds)
                }
                systemPackages = loaded
                systemPackagesLoading = false
            } catch (_: Exception) {
                systemPackagesLoading = false
                systemPackagesError = "系统包列表读取失败，请重试"
            }
        }
    }

    fun openAbout() {
        activeSubPage = AppSubPage.About
    }

    fun openGlassStyles(keepDraft: Boolean = false) {
        selectedApp = null
        selectedIcon = null
        showSizeDock = false
        if (!keepDraft) {
            liveBackdropDraft = null
            liveToneDraft = null
        }
        ensureAppearanceDraftInitialized()
        comparingOriginalAppearance = false
        activeSubPage = AppSubPage.GlassStyles
    }

    fun openToneStudio(keepDraft: Boolean = false) {
        selectedApp = null
        selectedIcon = null
        showSizeDock = false
        if (!keepDraft) {
            liveBackdropDraft = null
            liveToneDraft = null
        }
        ensureAppearanceDraftInitialized()
        comparingOriginalAppearance = false
        activeSubPage = AppSubPage.ToneStudio
    }

    fun closeAppearanceStudio(commit: Boolean) {
        if (commit) commitInlineAppearance() else cancelInlineAppearance()
        activeSubPage = null
    }

    fun closeSubPage() {
        openPackIconsJob?.cancel()
        openPackIconsJob = null
        openingPackTitle = null
        browsingPackIcons = null
        activeSubPage = null
    }

    private fun markPendingChanges() {
        if (!hasPendingChanges) hasPendingChanges = true
        packPrefs.edit().putBoolean("pending_export_changes", true).apply()
    }

    private fun clearPendingChanges() {
        if (hasPendingChanges) hasPendingChanges = false
        packPrefs.edit().putBoolean("pending_export_changes", false).apply()
    }

    fun openSizeDock() {
        if (showSizeDock) {
            cancelInlineAppearance()
            return
        }
        if (liveBackdropDraft == null) liveBackdropDraft = toneProfile.backdrop
        if (liveToneDraft == null) liveToneDraft = toneProfile.global
        comparingOriginalAppearance = false
        showSizeDock = true
    }

    fun ensureAppearanceDraftInitialized() {
        if (liveBackdropDraft == null) liveBackdropDraft = toneProfile.backdrop
        if (liveToneDraft == null) liveToneDraft = toneProfile.global
    }

    fun hasAppearanceDraftChanges(): Boolean {
        val bd = liveBackdropDraft
        val td = liveToneDraft
        val bdChanged = Product.BACKDROP && bd != null && bd.cacheKey() != toneProfile.backdrop.cacheKey()
        val tdChanged = td != null && td.cacheKey() != toneProfile.global.cacheKey()
        return bdChanged || tdChanged
    }

    fun resetSizeDraft() {
        val curTone = effectiveGlobalTone()
        liveToneDraft = curTone.copy(scale = IconTone.DEFAULT_SCALE)
        if (Product.BACKDROP) {
            val curBackdrop = effectiveBackdrop()
            if (curBackdrop.hasPlate()) {
                val def = IconBackdrop.defaultPresetFor(curBackdrop.style)
                liveBackdropDraft = curBackdrop.copy(
                    iconScale = def.iconScale,
                    outerInset = def.outerInset,
                )
            }
        }
    }

    fun resetToneStudioDraft() {
        val cur = effectiveGlobalTone()
        liveToneDraft = IconTone.DEFAULT.copy(scale = cur.scale)
    }

    fun resetBackdropStudioDraft() {
        val curTone = effectiveGlobalTone()
        liveBackdropDraft = defaultBackdropForProduct().copy(official = false, local = false)
        liveToneDraft = defaultToneForBackdropProduct(curTone.scale)
    }

    fun updateBackdropDraft(next: IconBackdrop) {
        comparingOriginalAppearance = false
        liveBackdropDraft = next
    }

    fun updateToneDraft(next: IconTone) {
        comparingOriginalAppearance = false
        liveToneDraft = next
    }

    fun commitInlineAppearance() {
        val nextBackdrop = liveBackdropDraft ?: toneProfile.backdrop
        val nextTone = liveToneDraft ?: toneProfile.global
        val changed = (Product.BACKDROP && nextBackdrop.cacheKey() != toneProfile.backdrop.cacheKey()) ||
            nextTone.cacheKey() != toneProfile.global.cacheKey()
        showSizeDock = false
        liveBackdropDraft = null
        liveToneDraft = null
        comparingOriginalAppearance = false
        if (changed) {
            saveAppearance(nextBackdrop, nextTone)
        }
    }

    fun cancelInlineAppearance() {
        showSizeDock = false
        liveBackdropDraft = null
        liveToneDraft = null
        comparingOriginalAppearance = false
    }

    fun effectiveBackdrop(): IconBackdrop =
        if (!Product.BACKDROP) IconBackdrop.NONE
        else if (comparingOriginalAppearance) toneProfile.backdrop
        else liveBackdropDraft ?: toneProfile.backdrop

    fun effectiveGlobalTone(): IconTone =
        if (comparingOriginalAppearance) toneProfile.global
        else liveToneDraft ?: toneProfile.global

    fun effectiveNeedsDarkPreview(): Boolean =
        IconBackdrop.needsDarkPreview(effectiveBackdrop(), effectiveGlobalTone())

    fun effectiveShowcaseActive(): Boolean = effectiveNeedsDarkPreview()

    fun showcaseUsesLightText(): Boolean =
        effectiveShowcaseActive() && previewBackdropMode != PreviewBackdropMode.LIGHT

    fun needsDarkPreviewFor(key: String?): Boolean =
        useDarkShowcase(effectiveBackdropFor(key), effectiveToneFor(key))

    private fun ensureStyleCacheFresh(g: IconTone, bd: IconBackdrop) {
        if (g !== cachedStyleGlobal || bd !== cachedStyleBackdrop || toneProfile !== cachedStyleProfile) {
            resolvedBackdropCache.clear()
            resolvedToneCache.clear()
            cachedStyleGlobal = g
            cachedStyleBackdrop = bd
            cachedStyleProfile = toneProfile
        }
    }

    fun effectiveToneFor(key: String?): IconTone? {
        if (key == null) return null
        val g = effectiveGlobalTone()
        val bd = effectiveBackdrop()
        ensureStyleCacheFresh(g, bd)
        if (resolvedToneCache.containsKey(key)) return resolvedToneCache[key]
        val computed: IconTone? = run {
            if (Product.SMARTISAN || !key.startsWith("s/")) {
                val full = toneProfile.styleOverrides[key]
                if (full != null) {
                    return@run if (full.tone.isDefault) null else full.tone
                }
                val override = toneProfile.overrides[key]
                if (override != null) {
                    return@run if (g.appliesColor(key) && g.hasPixelEffect()) override.withForegroundFrom(g) else override
                }
            }
            val base = g.resolveFor(key)
            val tuningActive = !glassIconTuning.isEmpty && ((Product.BACKDROP && bd.isEnabled) || !g.isDefault)
            val tuned = if (tuningActive) {
                val resolvedBd = effectiveBackdropFor(key)
                glassIconTuning.applyTone(key, base, resolvedBd)
            } else {
                base
            }
            if (tuned != null && tuned.brandHint == 0 && !brandColors.isEmpty) {
                val bc = brandColors.colorForKey(key)
                if (bc != 0) tuned.withBrandHint(bc) else tuned
            } else {
                tuned
            }
        }
        resolvedToneCache[key] = computed
        return computed
    }

    fun effectiveBackdropFor(key: String?): IconBackdrop? {
        if (!Product.BACKDROP || key == null) return null
        val g = effectiveGlobalTone()
        val b = effectiveBackdrop()
        ensureStyleCacheFresh(g, b)
        if (resolvedBackdropCache.containsKey(key)) return resolvedBackdropCache[key]
        val computed: IconBackdrop? = run {
            var resolved: IconBackdrop? = null
            if (Product.SMARTISAN || !key.startsWith("s/")) {
                val full = toneProfile.styleOverrides[key]
                if (full != null) {
                    val bd = full.backdrop.takeIf { it.isEnabled } ?: return@run null
                    resolved = if (!glassIconTuning.isEmpty) glassIconTuning.applyBackdrop(key, bd) else bd
                }
            }
            if (resolved == null) {
                if (!b.applies(key)) return@run null
                val tuningActive = !glassIconTuning.isEmpty && (b.isEnabled || !g.isDefault)
                resolved = if (tuningActive) glassIconTuning.applyBackdrop(key, b) else b
            }
            if (resolved != null && resolved.tintOverride == 0 && !brandColors.isEmpty) {
                val bc = brandColors.colorForKey(key)
                if (bc != 0) resolved.withTintOverride(bc) else resolved
            } else {
                resolved
            }
        }
        resolvedBackdropCache[key] = computed
        return computed
    }

    fun librarySeriesEntry(icon: ToastIconEntry): SeriesIcons.Entry? {
        if (isOriginal(icon) || libraryMode == LibraryMode.GENERIC || enabledSeries.isEmpty()) return null
        val entry = seriesIcons.entryFor(icon.id) ?: return null
        return entry.takeIf { it.seriesId in enabledSeries }
    }

    fun libraryPreviewKey(icon: ToastIconEntry): String {
        if (isOriginal(icon)) return "s/${icon.original}"
        val series = librarySeriesEntry(icon)
        return if (series != null) "r/${series.targetId}" else "t/${icon.id}"
    }

    fun resolveBaseId(rawId: String?): String? {
        if (rawId == null) return null
        return aliasToBase[rawId] ?: rawId
    }

    private fun appendAltVariants(out: LinkedHashMap<String, String>, baseId: String) {
        val alts = altVariantsByBaseId[baseId].orEmpty()
        alts.forEachIndexed { idx, alt ->
            val rawLabel = if (alt.name.contains(" · ")) alt.name.substringAfter(" · ") else "备选"
            val label = if (alts.size > 1 && rawLabel == "备选") "备选 ${idx + 1}" else rawLabel
            out.putIfAbsent("t/${alt.id}", label)
        }
    }

    private fun appendOfficialVariants(
        out: LinkedHashMap<String, String>,
        primaryOriginal: String?,
        fallbackOriginal: String?,
        pkgs: Iterable<String>,
    ) {
        if (!Product.SMARTISAN) return
        var offCount = 0
        fun addOfficial(orig: String?, entryName: String? = null) {
            if (orig.isNullOrEmpty()) return
            val key = "s/$orig"
            if (key in out) return
            offCount++
            val label = when {
                offCount == 1 -> Product.ORIGINALS_LABEL
                entryName != null && entryName.contains(" · ") -> entryName.substringAfter(" · ")
                else -> "原版 $offCount"
            }
            out[key] = label
        }
        addOfficial(primaryOriginal)
        addOfficial(fallbackOriginal)
        for (pkg in pkgs) {
            if (pkg.isEmpty()) continue
            officialByPkg[pkg]?.forEach { entry ->
                addOfficial(entry.original, entry.name)
            }
        }
    }

    fun variantsForApp(app: CustomUiApps.Entry): List<IconVariantOption> {
        val out = LinkedHashMap<String, String>()
        val rawToast = app.toast
        val baseId = resolveBaseId(rawToast)
        if (rawToast != null) {
            val primaryKey = if (baseId != null && baseId in libraryIds) "t/$baseId" else "t/$rawToast"
            out.putIfAbsent(primaryKey, "吐司原创")
        }
        if (baseId != null) {
            appendAltVariants(out, baseId)
        }
        if (app.seriesTarget != null) {
            val sLabel = if (!app.seriesName.isNullOrEmpty()) "${app.seriesName}系列" else "系列"
            out.putIfAbsent("r/${app.seriesTarget}", sLabel)
        } else if (baseId != null) {
            seriesIcons.entryFor(baseId)?.let { se ->
                out.putIfAbsent("r/${se.targetId}", "${se.seriesName}系列")
            }
        }
        if (app.regionBadge != null && baseId != null) {
            val regBase = if (app.seriesTarget != null && app.seriesId in enabledSeries) app.seriesTarget else baseId
            RegionSeries.syntheticId(regBase, app.regionBadge)?.let { synth ->
                out.putIfAbsent("r/$synth", "地区 · ${app.regionBadge}")
            }
        }
        val appPkg = app.id.substringBefore('/')
        appendOfficialVariants(
            out = out,
            primaryOriginal = app.original,
            fallbackOriginal = baseId?.let { libraryById[it]?.original },
            pkgs = listOf(appPkg),
        )
        return out.map { (k, v) -> IconVariantOption(k, v) }
    }

    fun variantsForIcon(icon: ToastIconEntry): List<IconVariantOption> {
        val base = when {
            icon.id in baseByAltId -> baseByAltId[icon.id]!!
            icon.officialOnly -> {
                val pkgs = icon.packages.split(' ').filter { it.isNotEmpty() }.toSet()
                library.firstOrNull { entry ->
                    !entry.officialOnly && pkgs.isNotEmpty() &&
                        entry.packages.split(' ').any { it in pkgs }
                } ?: icon
            }
            else -> icon
        }
        val out = LinkedHashMap<String, String>()
        if (!base.officialOnly) {
            out.putIfAbsent("t/${base.id}", "吐司原创")
            appendAltVariants(out, base.id)
            seriesIcons.entryFor(base.id)?.let { se ->
                out.putIfAbsent("r/${se.targetId}", "${se.seriesName}系列")
            }
        }
        val pkgs = (base.packages.split(' ') + icon.packages.split(' ')).filter { it.isNotEmpty() }.distinct()
        appendOfficialVariants(
            out = out,
            primaryOriginal = base.original.takeIf { it.isNotEmpty() },
            fallbackOriginal = icon.original.takeIf { it.isNotEmpty() },
            pkgs = pkgs,
        )
        return out.map { (k, v) -> IconVariantOption(k, v) }
    }

    fun matchedAppForIcon(icon: ToastIconEntry): CustomUiApps.Entry? {
        val loaded = apps?.entries ?: return null
        val base = baseByAltId[icon.id] ?: icon
        val pkgs = (base.packages.split(' ') + icon.packages.split(' ')).filter { it.isNotEmpty() }.toSet()
        return loaded.firstOrNull { entry ->
            val resolved = resolveBaseId(entry.toast)
            (resolved != null && resolved == base.id) ||
                (!base.officialOnly && entry.toast == icon.id) ||
                (pkgs.isNotEmpty() && entry.id.substringBefore('/') in pkgs)
        }
    }

    fun saveBackdrop(next: IconBackdrop, message: String = "图标底板已保存") {
        if (!Product.BACKDROP) return
        next.save(appearancePrefs)
        toneProfile = IconTone.Profile.load(appearancePrefs, glassIconTuning, brandColors)
        liveBackdropDraft = null
        markPendingChanges()
        toast(message)
    }

    fun applyUniversalWallpaperHarmony() {
        val primary = wallpaperPaletteColors.firstOrNull()
        if (primary == null) {
            toast("暂时无法获取壁纸主色")
            return
        }
        ensureAppearanceDraftInitialized()
        val curTone = effectiveGlobalTone()
        val brightColor = run {
            val hsv = FloatArray(3)
            android.graphics.Color.colorToHSV(primary, hsv)
            if (hsv[2] < 0.72f) hsv[2] = 0.84f
            android.graphics.Color.HSVToColor(hsv)
        }
        val secondary = wallpaperPaletteColors.getOrNull(1) ?: brightColor
        val nextTone = when (curTone.fgStyle) {
            IconTone.FG_MONO_CUSTOM, IconTone.FG_OUTLINE_CUSTOM ->
                curTone.copy(fgCustomColor = brightColor)
            IconTone.FG_DUOTONE, IconTone.FG_METAL_RELIEF ->
                curTone.copy(fgCustomColor = primary, fgSecondaryColor = secondary)
            IconTone.FG_DUOTONE_REMAP -> {
                val darkBg = IconBackdrop.relativeLuminance(primary) < 0.35
                curTone.copy(
                    fgCustomColor = if (darkBg) 0xFFF4EFE6.toInt() else 0xFF1A1A1A.toInt(),
                    fgSecondaryColor = primary,
                )
            }
            IconTone.FG_METAL_REMAP -> {
                val lightBase = IconBackdrop.relativeLuminance(primary) >= 0.42
                curTone.copy(
                    fgCustomColor = if (lightBase) 0xFF1E3A5F.toInt() else brightColor,
                    fgSecondaryColor = primary,
                )
            }
            IconTone.FG_ACCENT_REMAP ->
                curTone.copy(fgCustomColor = brightColor)
            IconTone.FG_STICKER_BORDER ->
                curTone.copy(
                    fgCustomColor = primary,
                    fgSecondaryColor = secondary,
                    colorHarmony = IconTone.HARMONY_NONE,
                    colorHarmonyStrength = 0,
                )
            IconTone.FG_DOT_MATRIX ->
                curTone.copy(
                    fgCustomColor = brightColor,
                    colorHarmony = IconTone.HARMONY_WALLPAPER,
                    colorHarmonyStrength = 100,
                )
            else ->
                curTone.copy(
                    colorHarmony = IconTone.HARMONY_WALLPAPER,
                    fgCustomColor = primary,
                    colorHarmonyStrength = if (curTone.colorHarmonyStrength < 20) 68 else curTone.colorHarmonyStrength,
                )
        }
        updateToneDraft(nextTone)
        toast("已按当前壁纸协同配色")
    }

    fun applyGlassWallpaperHarmony() {
        val primary = wallpaperPaletteColors.firstOrNull()
        if (primary == null) {
            toast("暂时无法获取壁纸主色")
            return
        }
        ensureAppearanceDraftInitialized()
        val curBackdrop = effectiveBackdrop()
        val curTone = effectiveGlobalTone()
        val brightBg = IconBackdrop.relativeLuminance(primary) > 0.48
        val brightColor = if (brightBg) {
            val hsv = FloatArray(3)
            android.graphics.Color.colorToHSV(primary, hsv)
            hsv[2] = hsv[2].coerceAtLeast(0.78f)
            android.graphics.Color.HSVToColor(hsv)
        } else {
            val hsv = FloatArray(3)
            android.graphics.Color.colorToHSV(primary, hsv)
            if (hsv[2] < 0.72f) hsv[2] = 0.84f
            android.graphics.Color.HSVToColor(hsv)
        }
        val secondary = wallpaperPaletteColors.getOrNull(1) ?: brightColor
        when {
            "line" == Product.STYLE && curTone.fgStyle == IconTone.FG_LINE_NEON -> {
                updateToneDraft(
                    curTone.copy(
                        colorHarmony = IconTone.HARMONY_WALLPAPER,
                        colorHarmonyStrength = 100,
                        fgCustomColor = brightColor,
                    ),
                )
            }
            curTone.colorHarmony == IconTone.HARMONY_WALLPAPER -> {
                updateToneDraft(
                    curTone.copy(
                        fgCustomColor = primary,
                        colorHarmonyStrength = if (curTone.colorHarmonyStrength < 20) 65 else curTone.colorHarmonyStrength,
                    ),
                )
            }
            !curBackdrop.hasPlate() -> {
                updateToneDraft(
                    curTone.copy(
                        fgStyle = IconTone.FG_MONO_CUSTOM,
                        fgCustomColor = brightColor,
                        fgTint = 68,
                        fgEmboss = 48,
                        fgGlow = if (brightBg) 0 else 28,
                        fgShadow = if (brightBg) 28 else 36,
                    ),
                )
            }
            curBackdrop.style == IconBackdrop.STYLE_ACRYLIC ||
                curBackdrop.style == IconBackdrop.STYLE_POP ||
                curBackdrop.style == IconBackdrop.STYLE_SCULPT -> {
                updateBackdropDraft(
                    curBackdrop.copy(
                        plateVariant = 2,
                        customColor = primary,
                        secondaryColor = secondary,
                    ),
                )
                if (curBackdrop.style == IconBackdrop.STYLE_POP) {
                    updateToneDraft(curTone.copy(fgStyle = IconTone.FG_INK_OUTLINE, fgTint = 56))
                }
            }
            curBackdrop.isStylized() -> {
                updateToneDraft(
                    curTone.copy(
                        colorHarmony = IconTone.HARMONY_WALLPAPER,
                        fgCustomColor = primary,
                        colorHarmonyStrength = if (curTone.colorHarmonyStrength < 20) 65 else curTone.colorHarmonyStrength,
                    ),
                )
            }
            curBackdrop.isGlass() -> {
                updateBackdropDraft(
                    curBackdrop.copy(
                        glassTint = IconBackdrop.GLASS_TINT_CUSTOM,
                        customColor = primary,
                        secondaryColor = if (curBackdrop.dualColorPlate) secondary else curBackdrop.secondaryColor,
                        fillOpacity = if (curBackdrop.fillOpacity < 26) 36 else curBackdrop.fillOpacity,
                    ),
                )
                updateToneDraft(
                    curTone.copy(
                        fgStyle = if (brightBg) IconTone.FG_MONO_CHARCOAL else IconTone.FG_FROSTED_WHITE,
                        fgOpacity = 100,
                    ),
                )
            }
            curBackdrop.isOutline() -> {
                updateBackdropDraft(
                    curBackdrop.copy(
                        glassTint = IconBackdrop.GLASS_TINT_CUSTOM,
                        customColor = brightColor,
                        secondaryColor = if (curBackdrop.dualColorPlate) secondary else curBackdrop.secondaryColor,
                        ambientGlow = curBackdrop.ambientGlow.coerceAtLeast(68),
                        fillOpacity = curBackdrop.fillOpacity.coerceAtLeast(24),
                    ),
                )
                updateToneDraft(
                    curTone.copy(
                        fgStyle = IconTone.FG_MONO_CUSTOM,
                        fgCustomColor = brightColor,
                        fgTint = 72,
                        fgGlow = 42,
                    ),
                )
            }
            curBackdrop.style == IconBackdrop.STYLE_DARK -> {
                updateBackdropDraft(curBackdrop.copy(ambientGlow = curBackdrop.ambientGlow.coerceAtLeast(64)))
                updateToneDraft(
                    curTone.copy(
                        fgStyle = IconTone.FG_MONO_CUSTOM,
                        fgCustomColor = brightColor,
                        fgTint = 64,
                        fgGlow = 48,
                        fgEmboss = 36,
                    ),
                )
            }
            else -> {
                updateBackdropDraft(
                    curBackdrop.copy(
                        brandMode = IconBackdrop.BRAND_MODE_CUSTOM,
                        customColor = primary,
                    ),
                )
                updateToneDraft(
                    curTone.copy(
                        fgStyle = if (brightBg) IconTone.FG_MONO_CHARCOAL else IconTone.FG_MONO_WHITE,
                        fgOpacity = 100,
                    ),
                )
            }
        }
        toast("已按当前壁纸协同配色")
    }

    fun saveCurrentAppearancePreset(name: String): Boolean {
        val bd = if (Product.BACKDROP) (liveBackdropDraft ?: toneProfile.backdrop) else IconBackdrop.NONE
        val tn = liveToneDraft ?: toneProfile.global
        val created = AppearanceRecipe.savePreset(appearancePrefs, name, bd, tn)
        if (created == null) {
            toast("最多保存 ${AppearanceRecipe.MAX_SAVED} 组预设，请先删除旧预设")
            return false
        }
        savedAppearancePresets = AppearanceRecipe.loadSaved(appearancePrefs)
        toast("已保存预设「${created.name}」")
        return true
    }

    fun deleteSavedAppearancePreset(id: String) {
        if (AppearanceRecipe.deletePreset(appearancePrefs, id)) {
            savedAppearancePresets = AppearanceRecipe.loadSaved(appearancePrefs)
            toast("已删除预设")
        }
    }

    fun importAppearanceRecipeCode(raw: String): Boolean {
        val curBd = effectiveBackdrop()
        val curTn = effectiveGlobalTone()
        val decoded = AppearanceRecipe.decode(raw, curBd.official, curBd.local, curTn.official, curTn.local)
        if (decoded == null) {
            toast("配方码无效或校验失败，请确认包含完整的 TR1- 配方码")
            return false
        }
        ensureAppearanceDraftInitialized()
        if (Product.BACKDROP) updateBackdropDraft(decoded.backdrop)
        updateToneDraft(decoded.tone)
        toast("已导入配方，可实时预览后保存")
        return true
    }

    fun saveAppearance(nextBackdrop: IconBackdrop, nextTone: IconTone) {
        if (Product.BACKDROP) nextBackdrop.save(appearancePrefs)
        nextTone.save(appearancePrefs)
        toneProfile = IconTone.Profile.load(appearancePrefs, glassIconTuning, brandColors)
        liveBackdropDraft = null
        liveToneDraft = null
        markPendingChanges()
        toast("外观微调已保存")
    }

    fun saveSingleTone(key: String, next: IconTone) {
        IconTone.Profile.saveOverride(appearancePrefs, key, next)
        toneProfile = IconTone.Profile.load(appearancePrefs, glassIconTuning, brandColors)
        markPendingChanges()
        toast("已保存此图标的单独微调")
    }

    fun saveSingleStyle(key: String, nextBackdrop: IconBackdrop, nextTone: IconTone) {
        IconTone.Profile.saveStyleOverride(appearancePrefs, key, nextBackdrop, nextTone)
        toneProfile = IconTone.Profile.load(appearancePrefs, glassIconTuning, brandColors)
        markPendingChanges()
        toast("已保存此图标的单独外观")
    }

    fun clearSingleTone(key: String) {
        IconTone.Profile.clearOverride(appearancePrefs, key)
        toneProfile = IconTone.Profile.load(appearancePrefs, glassIconTuning, brandColors)
        markPendingChanges()
        toast("已恢复跟随全局")
    }

    fun clearAllSingleTones() {
        IconTone.Profile.clearAllOverrides(appearancePrefs)
        toneProfile = IconTone.Profile.load(appearancePrefs, glassIconTuning, brandColors)
        markPendingChanges()
        toast("已全部恢复跟随全局")
    }

    fun exportSummary(): String = buildString {
        append(if (Product.SMARTISAN && preferOriginals) "${Product.ORIGINALS_LABEL}优先" else "吐司原创")
        if (enabledSeries.isNotEmpty()) append(" · 系列 ${enabledSeries.size} 类")
        if (choices.isNotEmpty()) append(" · 自选 ${choices.size}")
        if (Product.BACKDROP && toneProfile.backdrop.isEnabled) append(" · ${toneProfile.backdrop.shortTag()}")
        if (toneProfile.global.scale != IconTone.DEFAULT_SCALE) append(" · 大小 ${toneProfile.global.scale}%")
        if (toneProfile.global.hasColorOrFx()) append(" · ${shortToneLabel(toneProfile.global)}")
        if (toneProfile.overrideCount() > 0) append(" · 单调 ${toneProfile.overrideCount()}")
    }

    fun hasRedraw(iconId: String): Boolean = iconId in redrawIconIds

    fun saveRedraw(iconId: String, iconName: String, component: String, appLabel: String, reasons: List<String>, note: String): Boolean {
        if (reasons.isEmpty() && note.isBlank()) {
            toast("请至少选择一项原因或填写简短说明")
            return false
        }
        val item = RedrawStore.Item(iconId, iconName, reasons, note, component, appLabel, System.currentTimeMillis())
        redrawStore.put(item)
        val next = redrawStore.list()
        redrawItems = next
        redrawIconIds = next.mapTo(HashSet()) { it.iconId }
        return true
    }

    fun removeRedraw(key: String) {
        redrawStore.remove(key)
        val next = redrawStore.list()
        redrawItems = next
        redrawIconIds = next.mapTo(HashSet()) { it.iconId }
    }

    fun removeRedraws(keys: Collection<String>) {
        if (keys.isEmpty()) return
        redrawStore.removeAll(keys)
        val next = redrawStore.list()
        redrawItems = next
        redrawIconIds = next.mapTo(HashSet()) { it.iconId }
    }

    fun saveChoice(key: String, targetOverride: String? = null, successMessage: String? = null) {
        val entry = targetOverride ?: return
        if (exportBusy) return
        appScope.launch {
            val ok = prefsMutex.withLock {
                val previous = choices[entry]
                val saved = withContext(Dispatchers.IO) {
                    val committed = packPrefs.edit().putString(entry, key).commit()
                    if (!committed) LocalIcons.remove(appContext, key)
                    else if (key != previous) LocalIcons.remove(appContext, previous)
                    committed
                }
                if (saved) {
                    choices = TreeMap(choices).apply { put(entry, key) }
                }
                saved
            }
            if (!ok) {
                toast("无法保存自选图标，请检查存储空间")
                return@launch
            }
            markPendingChanges()
            if (apps?.entries?.none { it.id == entry } == true) {
                ensureAppsLoaded(force = true)
            }
            toast(successMessage ?: "已更新，点底部导出即可生效")
        }
    }

    fun removeChoice(entry: CustomUiApps.Entry) {
        if (exportBusy) return
        appScope.launch {
            val ok = prefsMutex.withLock {
                val oldKey = choices[entry.id]
                val removed = withContext(Dispatchers.IO) {
                    val committed = packPrefs.edit().remove(entry.id).commit()
                    if (committed) LocalIcons.remove(appContext, oldKey)
                    committed
                }
                if (removed) {
                    choices = TreeMap(choices).apply { remove(entry.id) }
                }
                removed
            }
            if (!ok) {
                toast("移除失败，请检查存储空间")
                return@launch
            }
            markPendingChanges()
            apps = apps?.withoutStale(entry.id)
            if (selectedApp?.id == entry.id) {
                selectedApp = null
                showAppDetailSheet = false
            }
            toast("已恢复默认图标")
        }
    }

    fun clearAllChoices() {
        if (exportBusy || choices.isEmpty()) return
        appScope.launch {
            var removedCount = 0
            var removedKeys: Set<String> = emptySet()
            val ok = prefsMutex.withLock {
                val oldChoices = choices.toMap()
                if (oldChoices.isEmpty()) return@withLock false
                removedCount = oldChoices.size
                removedKeys = oldChoices.keys.toSet()
                val removed = withContext(Dispatchers.IO) {
                    val editor = packPrefs.edit()
                    oldChoices.keys.forEach { editor.remove(it) }
                    val committed = editor.commit()
                    if (committed) {
                        oldChoices.values.forEach { LocalIcons.remove(appContext, it) }
                    }
                    committed
                }
                if (removed) choices = emptyMap()
                removed
            }
            if (!ok) {
                if (removedCount > 0) toast("全部恢复失败，请检查存储空间")
                return@launch
            }
            markPendingChanges()
            var nextApps = apps
            removedKeys.forEach { id -> nextApps = nextApps?.withoutStale(id) }
            apps = nextApps
            if (selectedApp?.id in removedKeys) {
                selectedApp = null
                showAppDetailSheet = false
            }
            toast("已恢复全部 $removedCount 项自选为默认图标")
        }
    }

    fun loadInstalledPacks(entry: CustomUiApps.Entry) {
        openPackIconsJob?.cancel()
        openPackIconsJob = null
        openingPackTitle = null
        activeSubPage = AppSubPage.InstalledPackPicker(entry)
        browsingPackIcons = null
        appScope.launch {
            val packs = withContext(Dispatchers.IO) { IconSources.installedPacks(appContext) }
            if (packs.isEmpty()) {
                if (activeSubPage is AppSubPage.InstalledPackPicker) activeSubPage = null
                toast("没有找到可读取的已安装图标包")
            } else {
                installedPacksMap = packs
            }
        }
    }

    fun openPackIcons(pkg: String, title: String, entry: CustomUiApps.Entry) {
        openPackIconsJob?.cancel()
        openingPackTitle = title
        var job: Job? = null
        job = appScope.launch {
            try {
                val icons = withContext(Dispatchers.IO) { IconSources.PackIcons(appContext, pkg, entry.id) }
                if (icons.names.isEmpty()) toast("此图标包没有可读取的图标目录")
                else browsingPackIcons = title to icons
            } catch (_: Exception) {
                toast("无法读取此图标包")
            } finally {
                if (openPackIconsJob === job) openingPackTitle = null
            }
        }
        openPackIconsJob = job
    }

    fun pickPackIcon(pack: IconSources.PackIcons, name: String, targetApp: CustomUiApps.Entry) {
        openPackIconsJob?.cancel()
        openPackIconsJob = null
        openingPackTitle = null
        browsingPackIcons = null
        activeSubPage = null
        iconLoader.execute {
            val bmp = try { pack.bitmap(name, 384) } catch (_: Exception) { null }
            runOnMain {
                if (bmp == null) toast("无法读取这枚图标")
                else localConfirm = LocalConfirmState(bmp, targetApp.id, targetApp.label)
            }
        }
    }

    fun readAppIconForChoice(entry: CustomUiApps.Entry) {
        appScope.launch {
            try {
                val bmp = withContext(Dispatchers.IO) { IconSources.readAppIcon(appContext, entry.id) }
                if (bmp == null) toast("无法读取应用原图")
                else localConfirm = LocalConfirmState(bmp, entry.id, entry.label)
            } catch (_: Exception) {
                toast("无法读取应用原图")
            }
        }
    }

    fun handlePickedLocalUri(uri: Uri, entryId: String, entryLabel: String) {
        appScope.launch {
            val bmp = withContext(Dispatchers.IO) {
                try { LocalIcons.read(appContext, uri) } catch (_: Exception) { null }
            }
            if (bmp == null) toast("无法读取图片，请选择 PNG、JPEG 或 WebP 文件")
            else localConfirm = LocalConfirmState(bmp, entryId, entryLabel)
        }
    }

    fun commitLocalBitmap(state: LocalConfirmState) {
        val localCount = choices.values.count { it.startsWith("u/") }
        val cur = choices[state.entryId]
        if (localCount >= PackWriter.LOCAL_ICON_LIMIT && (cur == null || !cur.startsWith("u/"))) {
            toast("个性版最多使用 ${PackWriter.LOCAL_ICON_LIMIT} 枚自选导入图，请先移除一枚")
            return
        }
        localConfirm = null
        appScope.launch {
            try {
                val storedKey = withContext(Dispatchers.IO) { LocalIcons.store(appContext, state.bitmap) }
                saveChoice(storedKey, targetOverride = state.entryId)
            } catch (_: IOException) {
                toast("保存图标失败，请检查存储空间")
            }
        }
    }

    fun startCustomApkInstall(deviceOnly: Boolean, onReadyToInstall: (File, Int) -> Unit) {
        if (exportBusy) return
        exportBusy = true
        val token = AtomicBoolean(false)
        exportCancelToken = token
        exportStatus = if (deviceOnly) "正在准备本机应用图标…" else "正在准备完整图库…"
        val choiceSnap = TreeMap(choices)
        val smartisanSnap = Product.SMARTISAN && preferOriginals
        val seriesSnap = effectiveSeriesOverrides()
        val toneSnap = toneProfile
        appScope.launch {
            try {
                val onProgress = java.util.function.Consumer<String> { msg ->
                    runOnMain { if (exportBusy) exportStatus = msg }
                }
                val target = UpdateProvider.customApkFile(appContext)
                val iconCount = withContext(Dispatchers.IO) {
                    CustomPack.exportToFile(
                        appContext, target, deviceOnly, smartisanSnap, seriesSnap, choiceSnap,
                        toneSnap, onProgress, token,
                    )
                }
                exportBusy = false
                clearPendingChanges()
                onReadyToInstall(target, iconCount)
            } catch (e: Exception) {
                val detail = e.message
                val msg = when {
                    token.get() -> "已取消导出，未完成的临时文件已清理。"
                    detail != null && detail.any { it in '\u4e00'..'\u9fff' } -> detail
                    else -> "导出失败，请确认本机存储空间充足后重试。"
                }
                exportBusy = false
                exportResult = ExportResultState(true, msg)
            }
        }
    }

    fun startExport(uri: Uri, format: ExportDialog, deviceOnly: Boolean) {
        if (exportBusy) return
        exportBusy = true
        val token = AtomicBoolean(false)
        exportCancelToken = token
        exportStatus = "正在准备图标…"
        val choiceSnap = TreeMap(choices)
        val smartisanSnap = Product.SMARTISAN && preferOriginals
        val seriesSnap = effectiveSeriesOverrides()
        val toneSnap = toneProfile
        val dynamicSnap = exportDynamicIcons
        val fullThemeSnap = exportFullTheme && fullThemeSupport.available
        appScope.launch {
            try {
                val onProgress = java.util.function.Consumer<String> { msg ->
                    runOnMain { if (exportBusy) exportStatus = msg }
                }
                if (format != ExportDialog.APK) {
                    val msg = withContext(Dispatchers.IO) {
                        ThemeExport.save(
                            appContext, uri, format.format, deviceOnly,
                            smartisanSnap, seriesSnap, choiceSnap, toneSnap, dynamicSnap, fullThemeSnap, onProgress, token,
                        )
                    }
                    exportBusy = false
                    clearPendingChanges()
                    exportResult = ExportResultState(
                        false,
                        msg,
                        savedUri = uri,
                        savedMime = format.mimeType(),
                        isVivoItz = format.format?.vivo() == true,
                    )
                } else {
                    val iconCount = withContext(Dispatchers.IO) {
                        CustomPack.export(
                            appContext, uri, deviceOnly, smartisanSnap, seriesSnap, choiceSnap,
                            toneSnap, onProgress, token,
                        )
                    }
                    exportBusy = false
                    clearPendingChanges()
                    val scopeText = if (deviceOnly) "仅本机应用" else "完整图库"
                    val conflict = CustomPack.inspectInstalled(appContext)
                    val conflictHint = if (conflict != null && conflict.conflict != CustomPack.Conflict.NONE) {
                        "\n\n提示：检测到本机旧自选包签名或版本冲突，安装前请先在导出页卸载旧自选包。"
                    } else {
                        ""
                    }
                    exportResult = ExportResultState(
                        failed = false,
                        message = "已按「$scopeText」打包 $iconCount 枚图标并保存。可直接点「立即安装」，或在文件管理中打开覆盖安装，桌面图标包设置中选择「${Product.CUSTOM}」。$conflictHint",
                        savedUri = uri,
                        savedMime = format.mimeType(),
                    )
                }
            } catch (e: Exception) {
                val detail = e.message
                val msg = when {
                    token.get() -> "已取消导出，未完成的临时文件已清理。"
                    detail != null && detail.any { it in '\u4e00'..'\u9fff' } -> detail
                    else -> "导出失败，请确认本机存储空间充足，重新选择可写入的文件夹。"
                }
                exportBusy = false
                exportResult = ExportResultState(true, msg)
            }
        }
    }

    fun cancelExport() {
        exportCancelToken.set(true)
        exportStatus = "正在取消…"
    }

    fun setAutoUpdateEnabled(on: Boolean) {
        autoUpdate = on
        Updates.setAutomatic(appContext, on)
    }

    fun setPendingReminderEnabled(on: Boolean) {
        hasPendingUpdateReminder = on
        Updates.setPending(appContext, on)
    }

    fun checkUpdates(manual: Boolean) {
        if (checkingUpdate) return
        if (manual) toast("正在检查更新…")
        checkingUpdate = true
        Updates.checkAsync(appContext, Product.UPDATES, manual) { res ->
            if (isShutdown.get()) return@checkAsync
            checkingUpdate = false
            hasPendingUpdateReminder = Updates.hasPending(appContext)
            if (res.updateData != null) updateDialogData = res.updateData
            else if (res.message != null) toast(res.message)
        }
    }

    fun openFeedbackZipToUri(uri: Uri) {
        val file = pendingFeedbackFile ?: return
        val sentKeys = pendingFeedbackRedrawKeys
        pendingFeedbackFile = null
        pendingFeedbackRedrawKeys = emptyList()
        appScope.launch {
            try {
                withContext(Dispatchers.IO) { Feedback.copyZipToUri(appContext, file, uri) }
                hasPendingUpdateReminder = Updates.hasPending(appContext)
                exportResult = ExportResultState(
                    failed = false,
                    message = "反馈 ZIP 已保存。\n\n请用任意邮箱（QQ 邮箱、网易邮箱或网页邮箱）将此文件作为附件发送到：\n${Feedback.EMAIL}\n\n可点击下方「复制邮箱」，或直接「分享附件」发送。",
                    isFeedbackZip = true,
                    savedUri = uri,
                    savedMime = "application/zip",
                    sentRedrawKeys = sentKeys,
                )
            } catch (_: IOException) {
                toast("反馈保存失败，请检查空间或改存到本机")
            }
        }
    }

    fun launchUpdateDownload(data: JSONObject, ctx: Context) {
        val activity = ctx as? android.app.Activity ?: return
        UpdateActivity.start(activity, data)
    }

    fun shutdown() {
        isShutdown.set(true)
        exportCancelToken.set(true)
        openPackIconsJob?.cancel()
        openPackIconsJob = null
        appScope.cancel()
        pendingFeedbackFile?.delete()
        pendingFeedbackFile = null
        pendingFeedbackRedrawKeys = emptyList()
        iconLoader.shutdown()
    }

    private fun runOnMain(block: () -> Unit) {
        if (isShutdown.get()) return
        mainHandler.post {
            if (!isShutdown.get()) block()
        }
    }
}
