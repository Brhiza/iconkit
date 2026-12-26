package com.alice.toast

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orange.core.shape.G2RoundedCornerShape
import com.orange.core.theme.OrangeTheme
import com.orange.ui.OrangeBottomSheet
import com.orange.ui.OrangeButton
import com.orange.ui.OrangeButtonStyle
import com.orange.ui.OrangeText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal const val AUTHOR_SITE_URL = "https://lk.sydf.cc"
internal const val AUTHOR_COOLAPK_URL = "https://www.coolapk.com/u/813779"
internal const val AUTHOR_COOLAPK_NICKNAME = "吃饭没"
private const val REWARD_QR_FILE_NAME = "toast-reward-qr.png"

internal fun openExternalUrl(
    ctx: Context,
    state: ToastAppState,
    label: String,
    url: String,
) {
    try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: Exception) {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText(label, url))
        state.toast("无法打开浏览器，已复制 $url")
    }
}

@Composable
internal fun SponsorSheet(state: ToastAppState) {
    if (!state.showSponsorSheet) return
    val colors = OrangeTheme.colors
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }

    val qrBitmap by produceState<Bitmap?>(initialValue = null) {
        value = withContext(Dispatchers.IO) {
            try {
                ctx.resources.openRawResource(R.raw.reward_qr).use { BitmapFactory.decodeStream(it) }
            } catch (_: Exception) {
                null
            }
        }
    }

    val saveDocLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/png"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        saving = true
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    val out = ctx.contentResolver.openOutputStream(uri) ?: return@withContext false
                    out.use { dest ->
                        ctx.resources.openRawResource(R.raw.reward_qr).use { src ->
                            src.copyTo(dest)
                        }
                    }
                    true
                } catch (_: Exception) {
                    false
                }
            }
            saving = false
            state.toast(
                if (ok) "赞赏码已保存，可在微信扫一扫中从相册识别"
                else "保存失败，请直接截屏使用",
            )
        }
    }

    fun saveRewardQr() {
        if (saving) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saving = true
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    val resolver = ctx.contentResolver
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, REWARD_QR_FILE_NAME)
                        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/吐司图标包")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                        ?: return@withContext false
                    try {
                        val out = resolver.openOutputStream(uri) ?: throw IllegalStateException("无法打开输出流")
                        out.use { dest ->
                            ctx.resources.openRawResource(R.raw.reward_qr).use { src ->
                                src.copyTo(dest)
                            }
                        }
                        values.clear()
                        values.put(MediaStore.Images.Media.IS_PENDING, 0)
                        resolver.update(uri, values, null, null)
                        true
                    } catch (_: Exception) {
                        resolver.delete(uri, null, null)
                        false
                    }
                }
                saving = false
                state.toast(
                    if (ok) "已保存到相册，可在微信扫一扫中从相册识别"
                    else "保存失败，请直接截屏使用",
                )
            }
        } else {
            try {
                saveDocLauncher.launch(REWARD_QR_FILE_NAME)
            } catch (_: Exception) {
                state.toast("无法打开文件选择器，请直接截屏保存")
            }
        }
    }

    OrangeBottomSheet(
        visible = true,
        onDismissRequest = { state.showSponsorSheet = false },
        title = "赞赏支持",
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(G2RoundedCornerShape(20.dp))
                    .background(Color.White)
                    .border(1.dp, colors.textPrimary.copy(alpha = 0.08f), G2RoundedCornerShape(20.dp))
                    .padding(10.dp),
                contentAlignment = Alignment.Center,
            ) {
                val bmp = qrBitmap
                if (bmp != null) {
                    val imageBitmap = remember(bmp) { bmp.asImageBitmap() }
                    Image(
                        bitmap = imageBitmap,
                        contentDescription = "微信赞赏码",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(220.dp),
                    )
                } else {
                    Box(modifier = Modifier.size(220.dp))
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                OrangeText(
                    text = "微信赞赏码",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                )
                OrangeText(
                    text = "保存图片或截屏后，在微信「扫一扫」从相册识别",
                    fontSize = 12.sp,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OrangeButton(
                    onClick = { saveRewardQr() },
                    style = OrangeButtonStyle.Primary,
                    enabled = !saving,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OrangeText(
                        text = if (saving) "保存中…" else "保存赞赏码",
                        color = colors.onPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OrangeButton(
                        onClick = { openExternalUrl(ctx, state, "作者主页", AUTHOR_SITE_URL) },
                        style = OrangeButtonStyle.Secondary,
                        modifier = Modifier.weight(1f),
                    ) {
                        OrangeText(
                            text = "作者主页",
                            color = colors.buttonGrayText,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    OrangeButton(
                        onClick = { openExternalUrl(ctx, state, "酷安主页", AUTHOR_COOLAPK_URL) },
                        style = OrangeButtonStyle.Secondary,
                        modifier = Modifier.weight(1f),
                    ) {
                        OrangeText(
                            text = "酷安 @$AUTHOR_COOLAPK_NICKNAME",
                            color = colors.buttonGrayText,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
