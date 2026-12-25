package com.yigexinjie.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.yigexinjie.app.data.db.OnePhotoEntity
import com.yigexinjie.app.ui.theme.LocalXinJieExtras
import com.yigexinjie.app.ui.theme.springClickable
import com.yigexinjie.app.util.Formatters
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ViewedGalleryScreen(
    viewedPhotos: List<OnePhotoEntity>,
    allCachedPhotos: List<OnePhotoEntity>,
    isFetching: Boolean,
    autoReplenishEnabled: Boolean,
    onFetchLatestBatch: () -> Unit,
    onFetchByDate: (LocalDate) -> Unit,
    onFetchWideSpanBatch: () -> Unit,
    onToggleFavorite: (OnePhotoEntity) -> Unit,
    onMarkViewed: (OnePhotoEntity) -> Unit
) {
    val extras = LocalXinJieExtras.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var showDatePicker by remember { mutableStateOf(false) }
    var previewPhoto by remember { mutableStateOf<OnePhotoEntity?>(null) }
    val unviewedCount = remember(allCachedPhotos) { allCachedPhotos.count { !it.isViewed } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = extras.contentPadding, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("已阅画册与图库", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "已阅 ${viewedPhotos.size} · 未阅 $unviewedCount · 共缓存 ${allCachedPhotos.size} 张",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (autoReplenishEnabled) "每日打开及全部阅完后自动跨年补拉（2014至今）"
                        else "自动补拉已关闭，可手动按指定日期或往期拉取",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (isFetching) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                }
            }

            Spacer(Modifier.height(10.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AssistChip(
                    onClick = { showDatePicker = true },
                    label = { Text("指定日期拉取") },
                    leadingIcon = { Icon(Icons.Rounded.CalendarMonth, null, Modifier.size(16.dp)) }
                )
                AssistChip(
                    onClick = onFetchWideSpanBatch,
                    label = { Text("跨年补拉一批") },
                    leadingIcon = { Icon(Icons.Rounded.Casino, null, Modifier.size(16.dp)) }
                )
                AssistChip(
                    onClick = onFetchLatestBatch,
                    label = { Text("拉取最新一期") },
                    leadingIcon = { Icon(Icons.Rounded.CloudDownload, null, Modifier.size(16.dp)) }
                )
            }
        }

        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("已阅合集 (${viewedPhotos.size})") }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("本地缓存池 (${allCachedPhotos.size})") }
            )
        }

        val listToShow = if (selectedTab == 0) viewedPhotos else allCachedPhotos

        if (listToShow.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Rounded.PhotoLibrary,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                        modifier = Modifier.size(52.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = if (selectedTab == 0) "还没有「已阅」摄影图" else "本地缓存池为空",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (selectedTab == 0) "写卡片或点击「随机更换图片」时，使用过和换下的图片会自动收入这里并标注翻阅时间。"
                        else "点击上方按钮，即可从「一个」拉取今日或任意历史日期的摄影图缓存在本地。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = extras.contentPadding, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(listToShow, key = { it.id }) { photo ->
                    OnePhotoCollectionCard(
                        photo = photo,
                        showViewedTimeProminent = selectedTab == 0,
                        onClick = {
                            if (!photo.isViewed) onMarkViewed(photo)
                            previewPhoto = photo
                        },
                        onToggleFavorite = { onToggleFavorite(photo) }
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = System.currentTimeMillis())
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val ms = state.selectedDateMillis
                    showDatePicker = false
                    if (ms != null) {
                        val date = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate()
                        onFetchByDate(date)
                    }
                }) { Text("拉取并缓存") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("取消") } }
        ) {
            DatePicker(state = state)
        }
    }

    previewPhoto?.let { photo ->
        Dialog(
            onDismissRequest = { previewPhoto = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column {
                    if (File(photo.localPath).exists()) {
                        AsyncImage(
                            model = File(photo.localPath),
                            contentDescription = photo.issueNumber,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1.15f)
                        )
                    }
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${photo.issueNumber} · ${photo.issueDate}", style = MaterialTheme.typography.titleSmall)
                            Text(photo.pictureAuthor, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (photo.quote.isNotBlank()) {
                            Spacer(Modifier.height(10.dp))
                            Text(photo.quote, style = MaterialTheme.typography.bodyLarge)
                            if (photo.quoteAuthor.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text("—— ${photo.quoteAuthor}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (photo.viewedAtMillis != null) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "翻阅时间：${Formatters.formatDateTime(photo.viewedAtMillis)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        TextButton(
                            onClick = { previewPhoto = null },
                            modifier = Modifier.align(Alignment.End)
                        ) { Text("关闭") }
                    }
                }
            }
        }
    }
}

@Composable
private fun OnePhotoCollectionCard(
    photo: OnePhotoEntity,
    showViewedTimeProminent: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val extras = LocalXinJieExtras.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .springClickable(pressedScale = 0.975f, onClick = onClick),
        shape = RoundedCornerShape(extras.cardCorner),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(0.8.dp, extras.subtleDivider)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.55f)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                if (File(photo.localPath).exists()) {
                    AsyncImage(
                        model = File(photo.localPath),
                        contentDescription = photo.issueNumber,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.5f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                ) {
                    Text(
                        text = if (photo.isViewed) "已阅" else "未阅缓存",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                ) {
                    Icon(
                        imageVector = if (photo.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "收藏",
                        tint = if (photo.isFavorite) Color(0xFFE06C75) else Color.White
                    )
                }
            }

            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${photo.issueNumber}  ·  ${photo.issueDate}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (photo.viewedAtMillis != null) {
                        Text(
                            text = if (showViewedTimeProminent) "翻阅于 ${Formatters.formatDateTime(photo.viewedAtMillis)}"
                            else Formatters.formatDate(photo.viewedAtMillis),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                if (photo.quote.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(photo.quote, style = MaterialTheme.typography.bodyMedium)
                }
                if (photo.pictureAuthor.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = photo.pictureAuthor,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
