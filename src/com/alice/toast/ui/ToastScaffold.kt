package com.alice.toast

import android.graphics.Color as AndroidColor
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.orange.core.motion.OrangeNoSystemOverscroll
import com.orange.core.theme.OrangeTheme
import com.orange.core.theme.readSystemTexturedTier
import com.orange.core.theme.readSystemTouchLightEnabled
import com.orange.glass.LocalOrangeGlassQuality
import com.orange.glass.OrangeGlassQuality
import com.orange.navigation.OrangeCenteredContent
import com.orange.ui.OrangeBannerTip
import com.orange.ui.OrangeBannerTone
import com.orange.ui.OrangeIconButton
import com.orange.ui.OrangeTopAppBar

private val TOAST_SEED_COLOR = Color(0xFFB04518)

/** Shared Orange UI theme wrapper and edge-to-edge system bar setup across activities. */
@Composable
internal fun ToastThemeShell(
    activity: ComponentActivity,
    content: @Composable () -> Unit,
) {
    val darkTheme = isSystemInDarkTheme()
    val initialTier = readSystemTexturedTier(activity)
    val initialTouchLight = readSystemTouchLightEnabled(activity)

    DisposableEffect(darkTheme) {
        activity.enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT) { darkTheme },
            navigationBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT) { darkTheme },
        )
        onDispose {}
    }

    OrangeTheme(
        darkTheme = darkTheme,
        seedColor = TOAST_SEED_COLOR,
        texturedTier = initialTier,
        touchLightEnabled = initialTouchLight,
    ) {
        CompositionLocalProvider(LocalOrangeGlassQuality provides OrangeGlassQuality.Balanced) {
            OrangeNoSystemOverscroll(content = content)
        }
    }
}

/** Standard full-height secondary page scaffold with safe-area padding, OrangeTopAppBar, and large-screen max width. */
@Composable
internal fun SubPageScaffold(
    title: String,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    maxWidth: Dp = 720.dp,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = OrangeTheme.colors
    val layoutDir = LocalLayoutDirection.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.pageBackground)
            .padding(
                start = contentPadding.calculateStartPadding(layoutDir),
                top = contentPadding.calculateTopPadding(),
                end = contentPadding.calculateEndPadding(layoutDir),
                bottom = contentPadding.calculateBottomPadding(),
            ),
    ) {
        OrangeTopAppBar(
            title = title,
            compact = true,
            applyStatusBarsPadding = false,
            navigationIcon = {
                OrangeIconButton(onClick = onBack, size = 36.dp) {
                    ToastBackIcon(size = 18.dp, tint = colors.textPrimary)
                }
            },
            actions = {
                if (trailing != null) trailing()
            },
        )
        Box(modifier = Modifier.weight(1f)) {
            OrangeCenteredContent(maxWidth = maxWidth) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    content = content,
                )
            }
        }
    }
}

/** Compact one-line banner guiding users to export after changing appearance or choices. */
@Composable
internal fun PendingChangesBanner(
    state: ToastAppState,
    onExportApk: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!state.hasPendingChanges || state.exportBusy) return
    OrangeBannerTip(
        message = "外观或自选已更新 · 导出 APK 生效",
        tone = OrangeBannerTone.Info,
        actionText = "导出",
        onAction = onExportApk,
        modifier = modifier,
    )
}
