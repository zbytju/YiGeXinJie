package com.yigexinjie.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Create
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Drafts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.yigexinjie.app.data.db.DraftEntity
import com.yigexinjie.app.data.db.EventType
import com.yigexinjie.app.ui.theme.LocalXinJieExtras
import com.yigexinjie.app.ui.theme.springClickable
import com.yigexinjie.app.util.Formatters
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DraftBoxScreen(
    drafts: List<DraftEntity>,
    onBack: () -> Unit,
    onCreateNewDraft: () -> Unit,
    onOpenDraft: (Long) -> Unit,
    onPublishDraft: (DraftEntity) -> Unit,
    onDeleteDraft: (Long) -> Unit
) {
    val extras = LocalXinJieExtras.current
    var draftToDelete by remember { mutableStateOf<DraftEntity?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("草稿箱（${drafts.size}）") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onCreateNewDraft,
                icon = { Icon(Icons.Rounded.Create, contentDescription = null) },
                text = { Text("写新草稿") },
                shape = RoundedCornerShape(50),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
        ) {
            // Local-only privacy reassurance banner
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                border = BorderStroke(0.8.dp, extras.subtleDivider),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = extras.contentPadding, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Rounded.CloudOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "草稿随时自动保存在本机，不计入心理状态分值，也不会上传至大模型。随时继续续写，确认「发布」后才触发 DeepSeek 分析。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (drafts.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Rounded.Drafts,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                            modifier = Modifier.size(54.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text("草稿箱还是空的", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "在写卡片时，所有未发布的内容都会自动存到这里，想到哪写到哪，没有心理负担。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = extras.contentPadding,
                        end = extras.contentPadding,
                        top = 4.dp,
                        bottom = 88.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(drafts, key = { it.id }) { draft ->
                        val isKnot = draft.type == EventType.KNOT
                        val accent = if (isKnot) extras.knotAccent else extras.joyAccent
                        val badgeBg = if (isKnot) extras.knotContainer else extras.joyContainer
                        val canDirectPublish = draft.title.isNotBlank() &&
                            draft.content.isNotBlank() &&
                            Formatters.parseSignedScore(draft.scoreText, draft.type) != null

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .springClickable(pressedScale = 0.975f) { onOpenDraft(draft.id) },
                            shape = RoundedCornerShape(extras.cardCorner),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(0.8.dp, extras.subtleDivider)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = badgeBg
                                            ) {
                                                Text(
                                                    text = if (isKnot) "心结草稿" else "开心草稿",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = accent,
                                                    fontWeight = FontWeight.Medium,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                            if (draft.scoreText.isNotBlank()) {
                                                Text(
                                                    text = (if (isKnot) "-" else "+") + draft.scoreText,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = accent
                                                )
                                            }
                                        }

                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = draft.title.ifBlank { "无标题草稿" },
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = draft.content.ifBlank { "（暂未填写正文，点击继续编辑…）" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    if (!draft.imagePath.isNullOrBlank() && File(draft.imagePath).exists()) {
                                        AsyncImage(
                                            model = File(draft.imagePath),
                                            contentDescription = draft.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(72.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                        )
                                    }
                                }

                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "自动保存于 ${Formatters.formatDateTime(draft.updatedAtMillis)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (canDirectPublish) {
                                            OutlinedButton(
                                                onClick = { onPublishDraft(draft) },
                                                shape = RoundedCornerShape(50),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                            ) {
                                                Icon(Icons.AutoMirrored.Rounded.Send, null, Modifier.size(14.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("发布", style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                        IconButton(onClick = { draftToDelete = draft }) {
                                            Icon(
                                                Icons.Rounded.DeleteOutline,
                                                contentDescription = "删除草稿",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    draftToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { draftToDelete = null },
            title = { Text("删除这篇草稿？") },
            text = { Text("「${target.title.ifBlank { "无标题草稿" }}」删除后无法找回。") },
            confirmButton = {
                TextButton(onClick = {
                    val id = target.id
                    draftToDelete = null
                    onDeleteDraft(id)
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { draftToDelete = null }) { Text("取消") } }
        )
    }
}
