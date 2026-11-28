package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.data.SubjectEntity
import com.example.data.TimelineEvent
import com.example.ui.theme.LocalFianaranaColors
import kotlinx.coroutines.delay

@Composable
fun RavinalaLogo(modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val gold = LocalFianaranaColors.current.gold
    Canvas(modifier = modifier.size(30.dp)) {
        val cx = size.width / 2f
        val pivotY = size.height * 0.69f
        val angles = listOf(-62f, -31f, 0f, 31f, 62f)
        angles.forEach { angle ->
            rotate(degrees = angle, pivot = Offset(cx, pivotY)) {
                drawOval(
                    color = accent,
                    topLeft = Offset(cx - size.width * 0.08f, size.height * 0.12f),
                    size = Size(size.width * 0.16f, size.height * 0.56f)
                )
            }
        }
        drawRoundRect(
            color = gold,
            topLeft = Offset(cx - size.width * 0.045f, size.height * 0.65f),
            size = Size(size.width * 0.09f, size.height * 0.27f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f, 4f)
        )
    }
}

@Composable
fun SeyesPaperCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val extra = LocalFianaranaColors.current
    val surface = MaterialTheme.colorScheme.surface
    val ruleColor = extra.seyesRule
    val marginColor = extra.seyesMargin

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(surface)
            .border(1.dp, extra.line, RoundedCornerShape(16.dp))
            .drawBehind {
                val stepPx = 28.dp.toPx()
                var y = stepPx
                while (y < size.height) {
                    drawLine(
                        color = ruleColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                    y += stepPx
                }
                val marginX = 32.dp.toPx()
                drawLine(
                    color = marginColor.copy(alpha = 0.78f),
                    start = Offset(marginX, 0f),
                    end = Offset(marginX, size.height),
                    strokeWidth = 2.dp.toPx()
                )
            }
            .padding(start = 46.dp, end = 16.dp, top = 18.dp, bottom = 18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
fun StreakAndPointsRow(
    streak: Int,
    points: Int,
    effectiveOffline: Boolean,
    onToggleOffline: () -> Unit,
) {
    val extra = LocalFianaranaColors.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(99.dp),
            color = if (effectiveOffline) extra.goldSoft else MaterialTheme.colorScheme.primaryContainer,
            border = BorderStroke(
                1.dp,
                if (effectiveOffline) extra.gold.copy(alpha = 0.5f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            ),
            modifier = Modifier
                .defaultMinSize(minHeight = 36.dp)
                .clip(RoundedCornerShape(99.dp))
                .clickable(onClick = onToggleOffline)
                .testTag("network_mode_chip")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = if (effectiveOffline) Icons.Filled.CloudOff else Icons.Filled.CloudDone,
                    contentDescription = if (effectiveOffline) "Mode hors ligne" else "Gemini en ligne",
                    tint = if (effectiveOffline) extra.gold else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (effectiveOffline) "Hors ligne" else "Gemini",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (effectiveOffline) extra.gold else MaterialTheme.colorScheme.primary,
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(99.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, extra.line),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.LocalFireDepartment,
                    contentDescription = "Série de jours",
                    tint = extra.gold,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "$streak",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(99.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, extra.line),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Stars,
                    contentDescription = "Points",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "$points",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
fun SubjectDot(colorIndex: Int, modifier: Modifier = Modifier) {
    val palette = LocalFianaranaColors.current.subjectPalette
    val color = palette[colorIndex.mod(palette.size)]
    Box(
        modifier = modifier
            .size(9.dp)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
fun KindBadge(kind: String) {
    val extra = LocalFianaranaColors.current
    val borderColor = when (kind) {
        "revision" -> MaterialTheme.colorScheme.primary
        "examen" -> extra.seyesMargin
        "reveil" -> extra.gold
        else -> extra.line
    }
    val textColor = when (kind) {
        "revision" -> MaterialTheme.colorScheme.primary
        "examen" -> extra.seyesMargin
        "reveil" -> extra.gold
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        modifier = Modifier
            .border(1.dp, borderColor, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = DateFormatters.kindLabel(kind).uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
        )
    }
}

@Composable
fun TimelineEventRow(
    event: TimelineEvent,
    subject: SubjectEntity?,
    onClick: () -> Unit,
    onToggleDone: (() -> Unit)?,
) {
    val extra = LocalFianaranaColors.current
    val canCheck = event.refType != "alarm" && event.kind != "cours" && onToggleDone != null

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extra.line),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.width(52.dp)) {
                if (event.time == null) {
                    Text(
                        text = "Journée",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        text = DateFormatters.formatTime(event.time),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    if (event.endTime != null) {
                        Text(
                            text = DateFormatters.formatTime(event.endTime),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    if (event.refType == "slot" && subject != null) {
                        SubjectDot(subject.colorIndex)
                    }
                    Text(
                        text = event.title,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            textDecoration = if (event.done) TextDecoration.LineThrough else TextDecoration.None
                        ),
                        color = if (event.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    KindBadge(event.kind)
                    if (subject != null && event.refType == "item") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            SubjectDot(subject.colorIndex)
                            Text(
                                text = subject.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (event.place.isNotBlank()) {
                        Text(
                            text = event.place,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val lead = event.alarmLeadMinutes
                    if (lead != null && event.refType != "alarm") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsActive,
                                contentDescription = "Rappel actif",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = DateFormatters.leadShort(lead),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (canCheck) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (event.done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
                        )
                        .border(
                            2.dp,
                            if (event.done) MaterialTheme.colorScheme.primary else extra.line,
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { onToggleDone?.invoke() }
                        .testTag("check_${event.key}"),
                    contentAlignment = Alignment.Center
                ) {
                    if (event.done) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "Marqué comme fait",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ConfirmDeleteButton(
    label: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var armed by remember { mutableStateOf(false) }

    LaunchedEffect(armed) {
        if (armed) {
            delay(4000)
            armed = false
        }
    }

    OutlinedButton(
        onClick = {
            if (!armed) {
                armed = true
            } else {
                armed = false
                onConfirm()
            }
        },
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = if (armed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
        ),
        border = BorderStroke(
            1.dp,
            if (armed) MaterialTheme.colorScheme.error else LocalFianaranaColors.current.line
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .testTag("confirm_delete_button")
    ) {
        Icon(
            imageVector = Icons.Filled.DeleteOutline,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(if (armed) confirmLabel else label)
    }
}

@Composable
fun SimpleMarkdownText(
    markdown: String,
    color: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier,
) {
    val lines = remember(markdown) { markdown.lines() }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        lines.forEach { raw ->
            val trimmed = raw.trim()
            if (trimmed.isNotEmpty()) {
                val headingMatch = Regex("^#{1,4}\\s+(.*)$").find(trimmed)
                val bulletMatch = Regex("^([-*•]|\\d+[.)])\\s+(.*)$").find(trimmed)
                when {
                    headingMatch != null -> {
                        Text(
                            text = parseInlineBold(headingMatch.groupValues[1]),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = color,
                        )
                    }
                    bulletMatch != null -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "•",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = color,
                            )
                            Text(
                                text = parseInlineBold(bulletMatch.groupValues[2]),
                                style = MaterialTheme.typography.bodyMedium,
                                color = color,
                            )
                        }
                    }
                    else -> {
                        Text(
                            text = parseInlineBold(trimmed),
                            style = MaterialTheme.typography.bodyMedium,
                            color = color,
                        )
                    }
                }
            }
        }
    }
}

private fun parseInlineBold(text: String) = buildAnnotatedString {
    var idx = 0
    val regex = Regex("\\*\\*(.+?)\\*\\*")
    for (match in regex.findAll(text)) {
        if (match.range.first > idx) {
            append(text.substring(idx, match.range.first))
        }
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
            append(match.groupValues[1])
        }
        idx = match.range.last + 1
    }
    if (idx < text.length) {
        append(text.substring(idx))
    }
}
