package com.alice.toast

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orange.core.motion.orangeOverScroll
import com.orange.core.shape.G2RoundedCornerShape
import com.orange.core.theme.OrangeTheme
import com.orange.ui.OrangeCard
import com.orange.ui.OrangeSearchBar
import com.orange.ui.OrangeText
import java.util.Locale

@Composable
internal fun InstalledPackPickerPage(
    state: ToastAppState,
    targetApp: CustomUiApps.Entry,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
) {
    val browsing = state.browsingPackIcons
    val colors = OrangeTheme.colors
    var search by remember(browsing?.first) { mutableStateOf("") }

    SubPageScaffold(
        title = browsing?.first ?: "已安装的图标包",
        contentPadding = contentPadding,
        onBack = {
            if (browsing != null) state.browsingPackIcons = null
            else onBack()
        },
    ) {
        if (browsing == null) {
            val sorted = remember(state.installedPacksMap) {
                state.installedPacksMap.entries.sortedBy { it.value }
            }
            if (state.openingPackTitle != null) {
                Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    OrangeText("正在读取「${state.openingPackTitle}」…", fontSize = 13.sp, color = colors.textSecondary)
                }
            } else if (sorted.isEmpty()) {
                OrangeText("正在读取已安装的图标包…", fontSize = 13.sp, color = colors.textSecondary, modifier = Modifier.padding(vertical = 24.dp))
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f).orangeOverScroll(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(top = 6.dp, bottom = 16.dp),
                ) {
                    items(sorted, key = { it.key }) { (pkg, title) ->
                        OrangeCard(
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            onClick = { state.openPackIcons(pkg, title, targetApp) },
                        ) {
                            OrangeText(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                            OrangeText(pkg, fontSize = 11.sp, color = colors.textSecondary)
                        }
                    }
                }
            }
        } else {
            val (_, pack) = browsing
            val names = remember(pack, search) {
                val q = search.trim().lowercase(Locale.ROOT)
                pack.names.filter { it.lowercase(Locale.ROOT).contains(q) }
            }
            OrangeSearchBar(query = search, onQueryChange = { search = it }, placeholder = "搜索图标资源名", useGlass = false)
            Spacer(Modifier.height(8.dp))
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 72.dp),
                modifier = Modifier.fillMaxWidth().weight(1f).orangeOverScroll(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                items(names, key = { it }) { name ->
                    Column(
                        modifier = Modifier
                            .clip(G2RoundedCornerShape(10.dp))
                            .clickable { state.pickPackIcon(pack, name, targetApp) }
                            .padding(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        PackPreviewImage(state.iconLoader, pack, name, 48.dp)
                        OrangeText(name, fontSize = 10.sp, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
