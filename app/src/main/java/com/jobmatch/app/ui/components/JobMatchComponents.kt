package com.jobmatch.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jobmatch.app.domain.model.JobPosting
import com.jobmatch.app.domain.model.MetricScore
import com.jobmatch.app.domain.model.ScoreBand
import com.jobmatch.app.domain.model.TrackerStatus
import com.jobmatch.app.ui.theme.GoodAmber
import com.jobmatch.app.ui.theme.GoodAmberContainer
import com.jobmatch.app.ui.theme.GoodAmberContainerDark
import com.jobmatch.app.ui.theme.GoodAmberDark
import com.jobmatch.app.ui.theme.IndigoPrimary
import com.jobmatch.app.ui.theme.JobMatchCorners
import com.jobmatch.app.ui.theme.JobMatchSpacing
import com.jobmatch.app.ui.theme.StrongGreen
import com.jobmatch.app.ui.theme.StrongGreenContainer
import com.jobmatch.app.ui.theme.StrongGreenContainerDark
import com.jobmatch.app.ui.theme.StrongGreenDark
import com.jobmatch.app.ui.theme.TealSecondary
import com.jobmatch.app.ui.theme.WeakSlate
import com.jobmatch.app.ui.theme.WeakSlateContainer
import com.jobmatch.app.ui.theme.WeakSlateContainerDark
import com.jobmatch.app.ui.theme.WeakSlateDark
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs

@Composable
fun JobMatchLogo(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.11f
        drawCircle(
            color = IndigoPrimary,
            radius = w * 0.46f
        )
        drawCircle(
            color = TealSecondary,
            radius = w * 0.34f,
            style = Stroke(width = stroke)
        )
        val needle = Path().apply {
            moveTo(w * 0.65f, h * 0.35f)
            lineTo(w * 0.45f, h * 0.45f)
            lineTo(w * 0.35f, h * 0.65f)
            lineTo(w * 0.55f, h * 0.55f)
            close()
        }
        drawPath(needle, color = Color.White)
        drawCircle(
            color = Color(0xFFF59E0B),
            radius = w * 0.06f,
            center = Offset(w * 0.5f, h * 0.5f)
        )
    }
}

@Composable
fun CompanyAvatar(
    companyName: String,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp
) {
    val initial = companyName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "J"
    val palettes = listOf(
        Color(0xFFDBEAFE) to Color(0xFF1E40AF),
        Color(0xFFCCFBF1) to Color(0xFF115E59),
        Color(0xFFFEF3C7) to Color(0xFF92400E),
        Color(0xFFEDE9FE) to Color(0xFF5B21B6),
        Color(0xFFFCE7F3) to Color(0xFF9D174D),
        Color(0xFFDCFCE7) to Color(0xFF166534)
    )
    val idx = abs(companyName.lowercase().hashCode()) % palettes.size
    val (bg, fg) = palettes[idx]
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(JobMatchCorners.inner),
        color = bg
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = initial,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = fg
            )
        }
    }
}

@Composable
fun bandColors(band: ScoreBand): Pair<Color, Color> {
    val isDark = isSystemInDarkTheme() || MaterialTheme.colorScheme.background.luminanceLessThanHalf()
    return when (band) {
        ScoreBand.STRONG -> if (isDark) StrongGreenDark to StrongGreenContainerDark else StrongGreen to StrongGreenContainer
        ScoreBand.GOOD -> if (isDark) GoodAmberDark to GoodAmberContainerDark else GoodAmber to GoodAmberContainer
        ScoreBand.WEAK -> if (isDark) WeakSlateDark to WeakSlateContainerDark else WeakSlate to WeakSlateContainer
    }
}

private fun Color.luminanceLessThanHalf(): Boolean =
    (0.2126f * red + 0.7152f * green + 0.0722f * blue) < 0.35f

@Composable
fun ScoreRing(
    score: Int,
    band: ScoreBand,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp
) {
    val (fg, _) = bandColors(band)
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    val targetFraction = score.coerceIn(0, 100) / 100f
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "scoreRingFraction"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = (size.toPx() * 0.105f).coerceIn(4.dp.toPx(), 8.dp.toPx())
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            drawArc(
                color = track,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            drawArc(
                color = fg,
                startAngle = -90f,
                sweepAngle = 360f * animatedFraction,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
        Text(
            text = "$score",
            style = if (size >= 72.dp) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = fg
        )
    }
}

@Composable
fun ScoreBandBadge(
    band: ScoreBand,
    modifier: Modifier = Modifier
) {
    val (fg, bg) = bandColors(band)
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(JobMatchCorners.pill)
    ) {
        Text(
            text = band.label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelMedium,
            color = fg,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JobCard(
    job: JobPosting,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onToggleSave: (() -> Unit)? = null
) {
    val isSaved = job.trackerStatus == TrackerStatus.SAVED
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(JobMatchCorners.card),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(JobMatchSpacing.md),
            verticalArrangement = Arrangement.spacedBy(JobMatchSpacing.sm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                CompanyAvatar(companyName = job.company)
                Spacer(modifier = Modifier.width(JobMatchSpacing.sm))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = job.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${job.company} • ${job.location}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(JobMatchSpacing.xs))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ScoreRing(score = job.matchScore, band = job.scoreBand, size = 54.dp)
                    if (onToggleSave != null) {
                        IconButton(
                            onClick = onToggleSave,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = if (isSaved) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = if (isSaved) "Remove bookmark" else "Save job",
                                tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ScoreBandBadge(band = job.scoreBand)
                MetaChip(text = job.sourceAttribution)
                MetaChip(text = formatDate(job.postedAtEpochMs))
                if (job.isBasicScore) MetaChip(text = "Basic score")
                if (job.isLowConfidence) MetaChip(text = "Low confidence")
                job.trackerStatus?.let { status ->
                    StatusPillChip(text = status.label)
                }
            }

            if (job.matchedSkills.isNotEmpty() || job.missingSkills.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    job.matchedSkills.take(3).forEach { skill ->
                        MatchedSkillChip(skill)
                    }
                    job.missingSkills.take(2).forEach { skill ->
                        MissingSkillChip(skill)
                    }
                }
            }
        }
    }
}

@Composable
private fun MatchedSkillChip(skill: String) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
        shape = RoundedCornerShape(JobMatchCorners.pill)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = skill,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MissingSkillChip(skill: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(JobMatchCorners.pill)
    ) {
        Text(
            text = "Gap: $skill",
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StatusPillChip(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(JobMatchCorners.pill)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
fun MetaChip(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(JobMatchCorners.pill)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun JobCardSkeleton(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "skeletonPulse")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(
            animation = tween(850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "skeletonAlpha"
    )
    val blockColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = alpha)

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(JobMatchCorners.card),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(JobMatchSpacing.md),
            verticalArrangement = Arrangement.spacedBy(JobMatchSpacing.sm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(JobMatchCorners.inner))
                        .background(blockColor)
                )
                Spacer(modifier = Modifier.width(JobMatchSpacing.sm))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.75f)
                            .height(16.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(blockColor)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.5f)
                            .height(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(blockColor)
                    )
                }
                Spacer(modifier = Modifier.width(JobMatchSpacing.sm))
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(blockColor)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .width(64.dp)
                        .height(22.dp)
                        .clip(RoundedCornerShape(JobMatchCorners.pill))
                        .background(blockColor)
                )
                Box(
                    modifier = Modifier
                        .width(100.dp)
                        .height(22.dp)
                        .clip(RoundedCornerShape(JobMatchCorners.pill))
                        .background(blockColor)
                )
            }
        }
    }
}

@Composable
fun MetricBarRow(metric: MetricScore, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${metric.name} (${metric.effectiveWeight}%)",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(JobMatchSpacing.xs))
            Text(
                text = if (metric.stated && metric.score != null) "${metric.score}/100" else "Not stated",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (metric.stated) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { if (metric.stated && metric.score != null) (metric.score / 100f).coerceIn(0f, 1f) else 0f },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(JobMatchCorners.pill)),
            color = if (metric.stated) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            gapSize = 0.dp,
            drawStopIndicator = {}
        )
        if (metric.note.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = metric.note,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun ScoreDisclaimerBanner(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(JobMatchCorners.inner)
    ) {
        Row(
            modifier = Modifier.padding(JobMatchSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(JobMatchSpacing.xs))
            Text(
                text = "Match score measures skill, title, and location overlap only — it is not a probability of getting hired.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun LoadingStateView(message: String = "Loading jobs...", modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(JobMatchSpacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator()
        Spacer(modifier = Modifier.height(JobMatchSpacing.sm))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun EmptyStateView(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = JobMatchSpacing.lg, vertical = JobMatchSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            modifier = Modifier.size(64.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.WorkOutline,
                    contentDescription = null,
                    modifier = Modifier.size(30.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
        Spacer(modifier = Modifier.height(JobMatchSpacing.md))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(JobMatchSpacing.xs))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(JobMatchSpacing.md))
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(JobMatchCorners.button)
            ) {
                Text(actionLabel)
            }
        }
        if (secondaryActionLabel != null && onSecondaryAction != null) {
            Spacer(modifier = Modifier.height(JobMatchSpacing.xs))
            OutlinedButton(
                onClick = onSecondaryAction,
                shape = RoundedCornerShape(JobMatchCorners.button)
            ) {
                Text(secondaryActionLabel)
            }
        }
    }
}

@Composable
fun ErrorStateView(
    message: String,
    isOffline: Boolean = false,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(JobMatchSpacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier.size(60.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.errorContainer
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (isOffline) Icons.Outlined.CloudOff else Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                    tint = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }
        Spacer(modifier = Modifier.height(JobMatchSpacing.sm))
        Text(
            text = if (isOffline) "You appear to be offline" else "Something went wrong",
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (onRetry != null) {
            Spacer(modifier = Modifier.height(JobMatchSpacing.md))
            OutlinedButton(onClick = onRetry) { Text("Retry") }
        }
    }
}

private val dateFormatter = DateTimeFormatter.ofPattern("dd MMM")

fun formatDate(epochMs: Long): String {
    if (epochMs <= 0L) return "Recent"
    return Instant.ofEpochMilli(epochMs)
        .atZone(ZoneId.systemDefault())
        .toLocalDate()
        .format(dateFormatter)
}
