package com.yigexinjie.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Create
import androidx.compose.material.icons.rounded.Drafts
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.ViewDay
import androidx.compose.material.icons.rounded.ViewStream
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.yigexinjie.app.data.db.EventType
import com.yigexinjie.app.data.db.GlobalMindStateEntity
import com.yigexinjie.app.data.db.HeartEventEntity
import com.yigexinjie.app.data.db.SyncStatus
import com.yigexinjie.app.data.prefs.AppSettings
import com.yigexinjie.app.data.prefs.CardViewMode
import com.yigexinjie.app.data.prefs.TimeSpanFilter
import com.yigexinjie.app.data.sync.StrictSyncOverview
import com.yigexinjie.app.ui.components.StrictSyncStatusCapsule
import com.yigexinjie.app.ui.theme.AnimatedScoreText
import com.yigexinjie.app.ui.theme.LocalXinJieExtras
import com.yigexinjie.app.ui.theme.SlidingPillSelector
import com.yigexinjie.app.ui.theme.StaggeredReveal
import com.yigexinjie.app.ui.theme.XinJieMotion
import com.yigexinjie.app.ui.theme.springClickable
import com.yigexinjie.app.util.Formatters
import java.io.File
import kotlin.math.abs

@Composable
fun HomeScreen(
    events: List<HeartEventEntity>,
    allEventsCount: Int,
    draftCount: Int,
    scopedMindScore: Double,
    activeSpan: TimeSpanFilter,
    activeViewMode: CardViewMode,
    typeFilter: String,
    globalMindState: GlobalMindStateEntity?,
    syncOverview: StrictSyncOverview,
    settings: AppSettings,
    onSelectSpan: (TimeSpanFilter) -> Unit,
    onSelectViewMode: (CardViewMode) -> Unit,
    onSelectTypeFilter: (String) -> Unit,
    onOpenSyncSheet: () -> Unit,
    onOpenDraftBox: () -> Unit,
    onOpenMindState: () -> Unit,
    onOpenEventDetail: (Long) -> Unit,
    onCreateEvent: () -> Unit
) {
    val extras = LocalXinJieExtras.current
    var showViewMenu by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Top Editorial Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = extras.contentPadding, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "一个心结",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = Formatters.formatDate(System.currentTimeMillis()),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    StrictSyncStatusCapsule(
                        overview = syncOverview,
                        onClick = onOpenSyncSheet
                    )

                    IconButton(onClick = onOpenDraftBox) {
                        BadgedBox(
                            badge = {
                                if (draftCount > 0) {
                                    Badge { Text(if (draftCount > 99) "99+" else "$draftCount") }
                                }
                            }
                        ) {
                            Icon(
                                Icons.Rounded.Drafts,
                                contentDescription = "草稿箱",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Box {
                        IconButton(onClick = { showViewMenu = true }) {
                            val icon = when (activeViewMode) {
                                CardViewMode.MAGAZINE -> Icons.Rounded.ViewCarousel
                                CardViewMode.IMMERSIVE -> Icons.Rounded.ViewDay
                                CardViewMode.GRID -> Icons.Rounded.GridView
                                CardViewMode.TIMELINE -> Icons.Rounded.ViewStream
                            }
                            Icon(icon, contentDescription = "切换卡片视图", tint = MaterialTheme.colorScheme.onSurface)
                        }
                        DropdownMenu(
                            expanded = showViewMenu,
                            onDismissRequest = { showViewMenu = false }
                        ) {
                            CardViewMode.entries.forEach { mode ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = mode.label + if (mode == activeViewMode) "  ✓" else "",
                                            fontWeight = if (mode == activeViewMode) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        onSelectViewMode(mode)
                                        showViewMenu = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Mind State Banner (compact in IMMERSIVE, rich otherwise)
            MindStateSummaryBanner(
                scopedMindScore = scopedMindScore,
                activeSpan = activeSpan,
                globalMindState = globalMindState,
                hideExactNumbers = settings.hideExactNumbers,
                compact = activeViewMode == CardViewMode.IMMERSIVE,
                onSelectSpan = onSelectSpan,
                onClick = onOpenMindState,
                modifier = Modifier.padding(horizontal = extras.contentPadding)
            )

            Spacer(Modifier.height(10.dp))

            // Type Filter Chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = extras.contentPadding),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val filters = listOf(
                    "ALL" to "全部心事",
                    "KNOT" to "未释怀心结",
                    "JOY" to "开心瞬间",
                    "RELEASED" to "已释怀"
                )
                items(filters) { (key, label) ->
                    FilterChip(
                        selected = typeFilter == key,
                        onClick = { onSelectTypeFilter(key) },
                        label = { Text(label, style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Main Content Area across 4 switchable card views with nonlinear morph
            if (events.isEmpty()) {
                EmptyEventsPlaceholder(
                    hasAnyEvents = allEventsCount > 0,
                    onCreateEvent = onCreateEvent,
                    modifier = Modifier.weight(1f)
                )
            } else {
                AnimatedContent(
                    targetState = activeViewMode,
                    transitionSpec = {
                        (fadeIn(tween(340, easing = XinJieMotion.EditorialSilk)) +
                            scaleIn(tween(380, easing = XinJieMotion.EmphasizedDecelerate), initialScale = 0.965f))
                            .togetherWith(
                                fadeOut(tween(180, easing = XinJieMotion.EmphasizedAccelerate)) +
                                    scaleOut(tween(180, easing = XinJieMotion.EmphasizedAccelerate), targetScale = 0.985f)
                            )
                    },
                    modifier = Modifier.weight(1f),
                    label = "cardViewModeMorph"
                ) { mode ->
                    when (mode) {
                        CardViewMode.MAGAZINE -> MagazinePagerView(
                            events = events,
                            settings = settings,
                            onOpenEvent = onOpenEventDetail,
                            modifier = Modifier.fillMaxSize()
                        )
                        CardViewMode.IMMERSIVE -> ImmersiveSingleCardView(
                            events = events,
                            settings = settings,
                            onOpenEvent = onOpenEventDetail,
                            modifier = Modifier.fillMaxSize()
                        )
                        CardViewMode.GRID -> GalleryGridView(
                            events = events,
                            settings = settings,
                            onOpenEvent = onOpenEventDetail,
                            modifier = Modifier.fillMaxSize()
                        )
                        CardViewMode.TIMELINE -> QuietTimelineView(
                            events = events,
                            settings = settings,
                            onOpenEvent = onOpenEventDetail,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = onCreateEvent,
            icon = { Icon(Icons.Rounded.Create, contentDescription = null) },
            text = { Text("记一笔") },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = RoundedCornerShape(50),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 18.dp)
        )
    }
}

@Composable
private fun MindStateSummaryBanner(
    scopedMindScore: Double,
    activeSpan: TimeSpanFilter,
    globalMindState: GlobalMindStateEntity?,
    hideExactNumbers: Boolean,
    compact: Boolean,
    onSelectSpan: (TimeSpanFilter) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalXinJieExtras.current
    val scoreColor = when {
        scopedMindScore < 0 -> extras.knotAccent
        scopedMindScore > 0 -> extras.joyAccent
        else -> MaterialTheme.colorScheme.primary
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(extras.cardCorner))
            .springClickable(pressedScale = 0.98f, onClick = onClick),
        shape = RoundedCornerShape(extras.cardCorner),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.8.dp, extras.subtleDivider),
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .animateContentSize(animationSpec = XinJieMotion.spatialSpring())
                .padding(horizontal = 16.dp, vertical = if (compact) 11.dp else 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "当前心理状态",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SlidingPillSelector(
                        options = TimeSpanFilter.entries,
                        selectedOption = activeSpan,
                        labelOf = { it.label },
                        onSelect = onSelectSpan,
                        height = 28.dp,
                        modifier = Modifier.width(156.dp)
                    )
                    Icon(
                        Icons.Rounded.ChevronRight,
                        contentDescription = "查看心理状态详情",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (hideExactNumbers) {
                    Text(
                        text = Formatters.poeticMoodLabel(scopedMindScore),
                        style = MaterialTheme.typography.titleLarge,
                        color = scoreColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    AnimatedScoreText(
                        targetScore = scopedMindScore,
                        style = MaterialTheme.typography.headlineMedium,
                        color = scoreColor
                    )
                }
                if (!hideExactNumbers) {
                    Text(
                        text = Formatters.poeticMoodLabel(scopedMindScore),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!compact && globalMindState != null && globalMindState.analysisText.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(14.dp)
                    )
                    Text(
                        text = globalMindState.analysisText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun MagazinePagerView(
    events: List<HeartEventEntity>,
    settings: AppSettings,
    onOpenEvent: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalXinJieExtras.current
    val pagerState = rememberPagerState(pageCount = { events.size })

    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 24.dp),
            pageSpacing = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) { page ->
            val event = events[page]
            val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
            val absOffset = abs(pageOffset).coerceIn(0f, 1.2f)
            // Nonlinear quadratic easing for silky perspective & depth
            val easedDepth = 1f - (1f - absOffset.coerceAtMost(1f)) * (1f - absOffset.coerceAtMost(1f))
            EditorialMagazineCard(
                event = event,
                hideNumbers = settings.hideExactNumbers,
                pageOffset = pageOffset,
                onClick = { onOpenEvent(event.id) },
                modifier = Modifier.graphicsLayer {
                    val scale = 1f - 0.065f * easedDepth
                    scaleX = scale
                    scaleY = scale
                    alpha = 1f - 0.26f * easedDepth
                    rotationY = (pageOffset * -4.8f).coerceIn(-8f, 8f)
                    translationY = easedDepth * 14f * density
                    cameraDistance = 14f * density
                }
            )
        }
        // Subtle page counter
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 14.dp, top = 6.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = "${pagerState.currentPage + 1} / ${events.size}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EditorialMagazineCard(
    event: HeartEventEntity,
    hideNumbers: Boolean,
    pageOffset: Float = 0f,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalXinJieExtras.current
    val (accent, badgeBg) = eventColors(event)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .springClickable(pressedScale = 0.975f, onClick = onClick),
        shape = RoundedCornerShape(extras.cardCorner),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(0.8.dp, extras.subtleDivider),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Photo block with counter-parallax glide
            if (!event.imagePath.isNullOrBlank() && File(event.imagePath).exists()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(extras.imageRatio.coerceIn(0.85f, 1.85f))
                        .clip(RoundedCornerShape(topStart = extras.cardCorner, topEnd = extras.cardCorner))
                ) {
                    AsyncImage(
                        model = File(event.imagePath),
                        contentDescription = event.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = 1.09f
                                scaleY = 1.09f
                                translationX = (-pageOffset * 38f).coerceIn(-64f, 64f)
                            }
                    )
                    // Subtle top-right badge overlay
                    ScorePillOverlay(
                        event = event,
                        hideNumbers = hideNumbers,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                    )
                    // Subtle sync micro-dot if not synced
                    if (event.aiSyncStatus != SyncStatus.SYNCED && event.aiSyncStatus != SyncStatus.DISABLED) {
                        SyncMiniBadge(
                            status = event.aiSyncStatus,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(12.dp)
                        )
                    }
                }
            } else {
                // Text-only minimalist top stripe
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(badgeBg.copy(alpha = 0.55f))
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (event.type == EventType.KNOT) "心结留白" else "欢喜留白",
                        style = MaterialTheme.typography.labelMedium,
                        color = accent
                    )
                    ScorePillOverlay(event = event, hideNumbers = hideNumbers)
                }
            }

            // Editorial ONE-style date + text block
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = Formatters.formatDayNumber(event.eventTimeMillis),
                                style = MaterialTheme.typography.displaySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = Formatters.formatMonthYearEn(event.eventTimeMillis),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                        }
                        if (!event.imageCaption.isNullOrBlank()) {
                            Text(
                                text = event.imageCaption,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .padding(start = 12.dp, bottom = 6.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = extras.subtleDivider)
                    Spacer(Modifier.height(12.dp))

                    Text(
                        text = event.title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = event.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Footer: tags & AI fade hint
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val tags = Formatters.parseTags(event.tags).take(3)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        tags.forEach { tag ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = "#$tag",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    if (!hideNumbers && event.initialScore != event.currentScore) {
                        Text(
                            text = "初 ${Formatters.formatScore(event.initialScore)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ImmersiveSingleCardView(
    events: List<HeartEventEntity>,
    settings: AppSettings,
    onOpenEvent: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalXinJieExtras.current
    val pagerState = rememberPagerState(pageCount = { events.size })

    HorizontalPager(
        state = pagerState,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        pageSpacing = 12.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 14.dp)
    ) { page ->
        val event = events[page]
        val (accent, _) = eventColors(event)
        val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
        val absOffset = abs(pageOffset).coerceIn(0f, 1f)
        val easedDepth = 1f - (1f - absOffset) * (1f - absOffset)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val scale = 1f - 0.055f * easedDepth
                    scaleX = scale
                    scaleY = scale
                    alpha = 1f - 0.22f * easedDepth
                }
                .clip(RoundedCornerShape(extras.cardCorner))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .springClickable(pressedScale = 0.98f) { onOpenEvent(event.id) }
        ) {
            if (!event.imagePath.isNullOrBlank() && File(event.imagePath).exists()) {
                AsyncImage(
                    model = File(event.imagePath),
                    contentDescription = event.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = 1.1f
                            scaleY = 1.1f
                            translationX = (-pageOffset * 54f).coerceIn(-80f, 80f)
                        }
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(accent.copy(alpha = 0.25f), MaterialTheme.colorScheme.surface)
                            )
                        )
                )
            }

            // Atmospheric dark scrim at bottom for high legibility
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Black.copy(alpha = 0.15f),
                                0.45f to Color.Transparent,
                                0.72f to Color.Black.copy(alpha = 0.52f),
                                1.0f to Color.Black.copy(alpha = 0.84f)
                            )
                        )
                    )
            )

            // Top row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.35f)
                ) {
                    Text(
                        text = Formatters.formatDate(event.eventTimeMillis),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                ScorePillOverlay(event = event, hideNumbers = settings.hideExactNumbers)
            }

            // Bottom editorial overlay
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(22.dp)
            ) {
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = event.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.88f),
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
                if (!event.imageCaption.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "— ${event.imageCaption}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun GalleryGridView(
    events: List<HeartEventEntity>,
    settings: AppSettings,
    onOpenEvent: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalXinJieExtras.current
    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Fixed(2),
        contentPadding = PaddingValues(
            start = extras.contentPadding,
            end = extras.contentPadding,
            top = 4.dp,
            bottom = 86.dp
        ),
        horizontalArrangement = Arrangement.spacedBy(extras.itemSpacing),
        verticalItemSpacing = extras.itemSpacing,
        modifier = modifier.fillMaxSize()
    ) {
        items(events, key = { it.id }) { event ->
            val (accent, badgeBg) = eventColors(event)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .springClickable(pressedScale = 0.965f) { onOpenEvent(event.id) },
                shape = RoundedCornerShape(extras.cardCorner),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(0.8.dp, extras.subtleDivider)
            ) {
                Column {
                    if (!event.imagePath.isNullOrBlank() && File(event.imagePath).exists()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1.1f)
                        ) {
                            AsyncImage(
                                model = File(event.imagePath),
                                contentDescription = event.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            ScorePillOverlay(
                                event = event,
                                hideNumbers = settings.hideExactNumbers,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(badgeBg.copy(alpha = 0.5f))
                                .padding(10.dp)
                        ) {
                            ScorePillOverlay(event = event, hideNumbers = settings.hideExactNumbers)
                        }
                    }
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = event.title,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = event.content,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = Formatters.formatMonthDay(event.eventTimeMillis),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (event.aiSyncStatus != SyncStatus.SYNCED && event.aiSyncStatus != SyncStatus.DISABLED) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (event.aiSyncStatus == SyncStatus.FAILED) extras.syncWarn else extras.syncWorking
                                        )
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(accent.copy(alpha = 0.6f))
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuietTimelineView(
    events: List<HeartEventEntity>,
    settings: AppSettings,
    onOpenEvent: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalXinJieExtras.current
    LazyColumn(
        contentPadding = PaddingValues(
            start = extras.contentPadding,
            end = extras.contentPadding,
            top = 4.dp,
            bottom = 86.dp
        ),
        verticalArrangement = Arrangement.spacedBy(extras.itemSpacing),
        modifier = modifier.fillMaxSize()
    ) {
        items(events, key = { it.id }) { event ->
            val (accent, _) = eventColors(event)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Timeline rail dot & line
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    Spacer(Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .width(1.5.dp)
                            .height(72.dp)
                            .background(extras.subtleDivider)
                    )
                }

                Card(
                    modifier = Modifier
                        .weight(1f)
                        .springClickable(pressedScale = 0.975f) { onOpenEvent(event.id) },
                    shape = RoundedCornerShape(extras.cardCorner),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(0.8.dp, extras.subtleDivider)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = Formatters.formatDate(event.eventTimeMillis),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                ScorePillOverlay(event = event, hideNumbers = settings.hideExactNumbers)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = event.title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = event.content,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (!event.imagePath.isNullOrBlank() && File(event.imagePath).exists()) {
                            AsyncImage(
                                model = File(event.imagePath),
                                contentDescription = event.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ScorePillOverlay(
    event: HeartEventEntity,
    hideNumbers: Boolean,
    modifier: Modifier = Modifier
) {
    val (accent, container) = eventColors(event)
    val label = when {
        event.isReleased -> "已释怀 · 0"
        hideNumbers -> Formatters.poeticEventIntensity(event)
        else -> {
            val prefix = if (event.type == EventType.KNOT) "心结 " else "开心 "
            prefix + Formatters.formatScore(event.currentScore)
        }
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = container.copy(alpha = 0.94f),
        border = BorderStroke(0.7.dp, accent.copy(alpha = 0.35f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun SyncMiniBadge(status: String, modifier: Modifier = Modifier) {
    val extras = LocalXinJieExtras.current
    val (color, label) = when (status) {
        SyncStatus.FAILED -> extras.syncWarn to "待重试"
        SyncStatus.SYNCING -> extras.syncWorking to "分析中"
        else -> extras.syncWorking to "待同步"
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = Color.Black.copy(alpha = 0.55f)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun eventColors(event: HeartEventEntity): Pair<Color, Color> {
    val extras = LocalXinJieExtras.current
    return when {
        event.isReleased -> extras.releasedAccent to extras.releasedContainer
        event.type == EventType.KNOT -> extras.knotAccent to extras.knotContainer
        else -> extras.joyAccent to extras.joyContainer
    }
}

@Composable
private fun EmptyEventsPlaceholder(
    hasAnyEvents: Boolean,
    onCreateEvent: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(36.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            Icons.Rounded.Style,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
            modifier = Modifier.size(56.dp)
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = if (hasAnyEvents) "当前筛选条件下没有记录" else "把心事轻轻放进一张卡片里",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (hasAnyEvents) "试试切换时间跨度（全部/本年/本月）或事件分类"
            else "无论是沉甸甸的心结，还是闪闪发光的开心瞬间，都值得被认真安放。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!hasAnyEvents) {
            Spacer(Modifier.height(18.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onCreateEvent)
            ) {
                Text(
                    text = "写下第一张卡片",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
            }
        }
    }
}
