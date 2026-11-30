package com.qiblio.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qiblio.app.R
import com.qiblio.app.audio.PlayerUiState
import com.qiblio.app.ui.theme.LocalArabicFontFamily
import com.qiblio.app.ui.theme.LocalQiblioColors
import androidx.compose.ui.graphics.Brush
import com.qiblio.app.ui.theme.LocalQiblioOrnaments
import com.qiblio.app.ui.theme.arabicTextStyle
import kotlin.math.cos
import kotlin.math.sin

/** Max content width so layouts stay elegant on tablets and foldables. */
val ContentMaxWidth: Dp = 720.dp

/** Eight-pointed star (Rub el Hizb) outline centred in [size]. */
fun octagramPath(size: Size, inset: Float = 0f): Path {
    val path = Path()
    val cx = size.width / 2f
    val cy = size.height / 2f
    val outer = minOf(size.width, size.height) / 2f - inset
    val inner = outer * 0.76f
    for (i in 0 until 16) {
        val angle = Math.toRadians((i * 22.5) - 90.0)
        val r = if (i % 2 == 0) outer else inner
        val x = cx + (r * cos(angle)).toFloat()
        val y = cy + (r * sin(angle)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

/** Subtle geometric pattern drawn on headers. */
@Composable
fun IslamicPattern(modifier: Modifier = Modifier, color: Color = Color.White.copy(alpha = 0.06f), cell: Dp = 46.dp) {
    Canvas(modifier = modifier) {
        val step = cell.toPx()
        var y = -step / 2
        var row = 0
        while (y < size.height + step) {
            var x = if (row % 2 == 0) 0f else step / 2
            while (x < size.width + step) {
                drawStar(Offset(x, y), step * 0.36f, color)
                x += step
            }
            y += step * 0.86f
            row++
        }
    }
}

private fun DrawScope.drawStar(center: Offset, radius: Float, color: Color) {
    val path = Path()
    for (i in 0 until 16) {
        val angle = Math.toRadians((i * 22.5) - 90.0)
        val r = if (i % 2 == 0) radius else radius * 0.72f
        val x = center.x + (r * cos(angle)).toFloat()
        val y = center.y + (r * sin(angle)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color, style = Stroke(width = 1.2f))
}

/**
 * Gold "window" tracery for the Qıblio theme: a row of pointed arches along the bottom edge of a
 * header, framed by a double gold line, with an eight-pointed star at both ends.
 */
private fun DrawScope.drawArchWindows(gold: Color) {
    val line = 1.2.dp.toPx()
    val bottom = size.height - 3.dp.toPx()
    drawLine(gold.copy(alpha = 0.85f), Offset(0f, bottom), Offset(size.width, bottom), strokeWidth = line)
    drawLine(gold.copy(alpha = 0.45f), Offset(0f, bottom - 3.dp.toPx()), Offset(size.width, bottom - 3.dp.toPx()), strokeWidth = line * 0.8f)
    val archWidth = 34.dp.toPx()
    val archHeight = 16.dp.toPx()
    val count = (size.width / archWidth).toInt().coerceAtLeast(1)
    val offset = (size.width - count * archWidth) / 2f
    val base = bottom - 3.dp.toPx()
    for (i in 0 until count) {
        val left = offset + i * archWidth + 4.dp.toPx()
        val right = offset + (i + 1) * archWidth - 4.dp.toPx()
        val mid = (left + right) / 2f
        val arch = Path().apply {
            moveTo(left, base)
            lineTo(left, base - archHeight * 0.45f)
            // pointed (ogival) arch: two quadratic curves meeting at the apex
            quadraticBezierTo(left, base - archHeight, mid, base - archHeight * 1.15f)
            quadraticBezierTo(right, base - archHeight, right, base - archHeight * 0.45f)
            lineTo(right, base)
        }
        drawPath(arch, gold.copy(alpha = 0.32f), style = Stroke(width = line * 0.8f))
    }
    val starRadius = 6.dp.toPx()
    drawStar(Offset(starRadius + 6.dp.toPx(), base - archHeight * 0.6f), starRadius, gold.copy(alpha = 0.8f))
    drawStar(Offset(size.width - starRadius - 6.dp.toPx(), base - archHeight * 0.6f), starRadius, gold.copy(alpha = 0.8f))
}

/** Thin gold line with a centred eight-pointed star; shown between sections in the Qıblio theme. */
@Composable
fun GoldOrnamentDivider(modifier: Modifier = Modifier) {
    val gold = LocalQiblioColors.current.gold
    Canvas(modifier.fillMaxWidth().height(10.dp)) {
        val cy = size.height / 2f
        val r = 4.dp.toPx()
        drawLine(gold.copy(alpha = 0.6f), Offset(0f, cy), Offset(size.width / 2f - r * 2.2f, cy), strokeWidth = 1.dp.toPx())
        drawLine(gold.copy(alpha = 0.6f), Offset(size.width / 2f + r * 2.2f, cy), Offset(size.width, cy), strokeWidth = 1.dp.toPx())
        drawStar(Offset(size.width / 2f, cy), r, gold)
    }
}

/** Card shape of the Qıblio theme: a window with an arched top. */
val ArchedWindowShape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp, bottomStart = 14.dp, bottomEnd = 14.dp)

/** Emerald gradient header with the geometric pattern, drawn behind the status bar. */
@Composable
fun GradientHeader(
    modifier: Modifier = Modifier,
    bottomRadius: Dp = 28.dp,
    /** Optional background image layer (§16 prayer-time header images); drawn above the gradient. */
    backdrop: (@Composable BoxScope.() -> Unit)? = null,
    /** The star pattern is left out over a header image, so the picture is not covered by a grid. */
    showPattern: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val brand = LocalQiblioColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = bottomRadius, bottomEnd = bottomRadius))
            .background(brand.heroBrush),
    ) {
        backdrop?.invoke(this)
        if (showPattern) IslamicPattern(Modifier.matchParentSize())
        if (LocalQiblioOrnaments.current) {
            Canvas(Modifier.matchParentSize()) { drawArchWindows(brand.gold) }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .padding(bottom = if (LocalQiblioOrnaments.current) 14.dp else 0.dp),
            content = content,
        )
    }
}

@Composable
fun QiblioTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val brand = LocalQiblioColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(brand.headerBrush),
    ) {
        IslamicPattern(Modifier.matchParentSize(), cell = 40.dp)
        if (LocalQiblioOrnaments.current) {
            Canvas(Modifier.matchParentSize()) { drawArchWindows(brand.gold) }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(if (LocalQiblioOrnaments.current) 72.dp else 64.dp)
                .padding(bottom = if (LocalQiblioOrnaments.current) 8.dp else 0.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back), tint = brand.onHeader)
                }
            } else {
                Spacer(Modifier.width(16.dp))
            }
            Column(Modifier.weight(1f)) {
                // §24: one line; shrinks a little on narrow screens / long translations before ellipsizing.
                AutoSizeText(
                    title,
                    style = MaterialTheme.typography.titleLarge,
                    color = brand.onHeader,
                    maxLines = 1,
                    minScale = 0.78f,
                )
                if (subtitle != null) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = brand.onHeaderMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, content = actions)
        }
    }
}

/** Centres content and limits its width on large screens. */
@Composable
fun Constrained(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = ContentMaxWidth).fillMaxWidth(), content = content)
    }
}

@Composable
fun QiblioCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val brand = LocalQiblioColors.current
    val ornaments = LocalQiblioOrnaments.current
    val shape = if (ornaments) ArchedWindowShape else MaterialTheme.shapes.large
    val frame = if (ornaments) {
        Modifier.border(1.2.dp, Brush.verticalGradient(listOf(brand.gold, brand.goldSoft.copy(alpha = 0.9f), brand.gold.copy(alpha = 0.7f))), shape)
    } else {
        Modifier.border(1.dp, brand.cardBorder, shape)
    }
    // §27: soft, low shadow in the light theme (none in dark mode, where borders carry the separation).
    val base = modifier
        .fillMaxWidth()
        .then(
            if (brand.isDark) Modifier
            else Modifier.shadow(3.dp, shape, clip = false, ambientColor = brand.navy.copy(alpha = 0.10f), spotColor = brand.navy.copy(alpha = 0.16f)),
        )
        .clip(shape)
        .then(frame)
    Card(
        modifier = if (onClick != null) base.clickable(onClick = onClick) else base,
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.padding(contentPadding).animateContentSize(), content = content)
    }
}

/** [art]: a §17 3D feature icon (drawable), shown untinted instead of [icon]. */
@Composable
fun SectionTitle(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    @DrawableRes art: Int? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (art != null) {
            Image(painterResource(art), contentDescription = null, modifier = Modifier.size(32.dp))
            Spacer(Modifier.width(10.dp))
        } else if (icon != null) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(10.dp))
        }
        if (icon == null && art == null && LocalQiblioOrnaments.current) {
            val gold = LocalQiblioColors.current.gold
            Canvas(Modifier.size(14.dp)) { drawStar(Offset(size.width / 2f, size.height / 2f), size.minDimension / 2f, gold) }
            Spacer(Modifier.width(8.dp))
        }
        AutoSizeText(
            text,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            fallbackMaxLines = 2,
            minScale = 0.85f,
        )
        trailing?.invoke()
    }
}

/** Arabic (Quranic) text block, always right-to-left. */
@Composable
fun ArabicText(text: String, modifier: Modifier = Modifier, scale: Float = 1f, color: Color = MaterialTheme.colorScheme.onSurface, textAlign: TextAlign = TextAlign.Start) {
    Text(
        text = text,
        modifier = modifier.fillMaxWidth(),
        style = arabicTextStyle(LocalArabicFontFamily.current, scale, color),
        textAlign = textAlign,
    )
}

/** Ayah number inside an eight-pointed star. */
@Composable
fun AyahNumberBadge(number: Int, modifier: Modifier = Modifier, size: Dp = 38.dp, highlighted: Boolean = false) {
    val brand = LocalQiblioColors.current
    val stroke = if (highlighted) brand.gold else MaterialTheme.colorScheme.primary
    val fill = if (highlighted) brand.gold.copy(alpha = 0.18f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val path = octagramPath(this.size, inset = 2f)
            drawPath(path, fill)
            drawPath(path, stroke, style = Stroke(width = 1.6.dp.toPx()))
        }
        Text(
            text = number.toString(),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, fontSize = if (number > 99) 10.sp else 12.sp),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

enum class BannerTone { INFO, WARNING, SUCCESS }

@Composable
fun InfoBanner(
    text: String,
    modifier: Modifier = Modifier,
    tone: BannerTone = BannerTone.INFO,
    icon: ImageVector = Icons.Rounded.Info,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val brand = LocalQiblioColors.current
    val (bg, fg) = when (tone) {
        BannerTone.INFO -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) to MaterialTheme.colorScheme.onPrimaryContainer
        BannerTone.WARNING -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        BannerTone.SUCCESS -> brand.success.copy(alpha = 0.14f) to MaterialTheme.colorScheme.onSurface
    }
    Surface(modifier = modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = bg) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(text, style = MaterialTheme.typography.bodySmall, color = fg, modifier = Modifier.weight(1f))
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.width(8.dp))
                Text(
                    actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.small)
                        .clickable(onClick = onAction)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
fun LoadingState(modifier: Modifier = Modifier, message: String? = null, progress: Float? = null) {
    Column(
        modifier = modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (progress != null) {
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth(0.7f).clip(CircleShape))
        } else {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        if (message != null) {
            Spacer(Modifier.height(14.dp))
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun EmptyState(
    title: String,
    message: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(72.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(18.dp))
            FilledTonalButton(onClick = onAction) { Text(actionLabel) }
        }
    }
}

@Composable
fun ErrorState(message: String, onRetry: (() -> Unit)?, modifier: Modifier = Modifier) {
    EmptyState(
        title = stringResource(R.string.error_title),
        message = message,
        icon = Icons.Rounded.CloudOff,
        modifier = modifier,
        actionLabel = if (onRetry != null) stringResource(R.string.action_retry) else null,
        onAction = onRetry,
    )
}

/** Pill-shaped segmented control. */
@Composable
fun SegmentedTabs(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(Modifier.padding(4.dp)) {
            options.forEachIndexed { index, label ->
                val isSelected = index == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                        .clickable { onSelect(index) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun SettingRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
    /** §17: a 3D feature icon (drawable), shown untinted instead of [icon]. */
    @DrawableRes art: Int? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (art != null) {
            Image(painterResource(art), contentDescription = null, modifier = Modifier.size(40.dp))
            Spacer(Modifier.width(12.dp))
        } else if (icon != null) {
            Box(
                modifier = Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        when {
            trailing != null -> trailing()
            onClick != null -> Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun SwitchRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit, subtitle: String? = null, icon: ImageVector? = null) {
    SettingRow(
        title = title,
        subtitle = subtitle,
        icon = icon,
        onClick = { onCheckedChange(!checked) },
        trailing = { Switch(checked = checked, onCheckedChange = onCheckedChange) },
    )
}

@Composable
fun QiblioLogo(modifier: Modifier = Modifier, showTagline: Boolean = true, light: Boolean = true) {
    val brand = LocalQiblioColors.current
    val textColor = if (light) Color.White else MaterialTheme.colorScheme.onBackground
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Image(painter = painterResource(R.drawable.ic_qiblio_mark), contentDescription = null, modifier = Modifier.size(38.dp))
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp),
                color = textColor,
            )
            if (showTagline) {
                Text(
                    text = stringResource(R.string.app_tagline),
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.sp),
                    color = brand.gold,
                )
            }
        }
    }
}

/** Compact player shown at the bottom of Quran screens while audio is active. */
@Composable
fun MiniPlayer(
    state: PlayerUiState,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onStop: () -> Unit,
    onSpeed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(visible = state.hasMedia, modifier = modifier) {
        val brand = LocalQiblioColors.current
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            shape = MaterialTheme.shapes.large,
            color = Color.Transparent,
            shadowElevation = 6.dp,
        ) {
            Column(Modifier.background(brand.headerBrush)) {
                if (state.durationMs > 0) {
                    LinearProgressIndicator(
                        progress = { (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(2.dp),
                        color = brand.gold,
                        trackColor = Color.White.copy(alpha = 0.15f),
                    )
                }
                Row(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(start = 8.dp)) {
                        Text(state.title, color = Color.White, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(state.subtitle, color = brand.onHeaderMuted, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(
                        text = "${state.speed}x",
                        color = brand.gold,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.clip(CircleShape).clickable(onClick = onSpeed).padding(8.dp),
                    )
                    IconButton(onClick = onPrevious, enabled = state.hasPrevious) {
                        Icon(Icons.Rounded.SkipPrevious, contentDescription = stringResource(R.string.action_previous), tint = Color.White)
                    }
                    IconButton(onClick = onPlayPause) {
                        if (state.isBuffering) {
                            CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Icon(
                                if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(if (state.isPlaying) R.string.action_pause else R.string.action_play),
                                tint = Color.White,
                            )
                        }
                    }
                    IconButton(onClick = onNext, enabled = state.hasNext) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = stringResource(R.string.action_next), tint = Color.White)
                    }
                    IconButton(onClick = onStop) {
                        Icon(Icons.Rounded.Stop, contentDescription = stringResource(R.string.action_stop), tint = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
fun SmallCaption(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text, modifier = modifier, style = MaterialTheme.typography.labelMedium, color = color)
}

@Composable
fun FullScreenBox(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), content = content)
}


// ---------------------------------------------------------------------------------------------- §24 auto-size text

/**
 * Title text that stays on [maxLines] lines: it first shrinks step by step (down to [minScale] of the
 * style's size), then — if it still does not fit — uses up to [fallbackMaxLines] lines broken only between
 * words (never letter by letter), and only as a last resort ellipsizes. Measured with [TextMeasurer], so
 * there is no measure-recompose loop; works for every script (Turkish, Arabic, Urdu, Bengali …).
 */
@Composable
fun AutoSizeText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    textAlign: TextAlign? = null,
    maxLines: Int = 1,
    fallbackMaxLines: Int = maxLines,
    minScale: Float = 0.8f,
) {
    val measurer = rememberTextMeasurer()
    val base = style.copy(lineBreak = LineBreak.Heading, hyphens = Hyphens.None)
    BoxWithConstraints(modifier) {
        val width = constraints.maxWidth
        val fit = remember(text, base, width, maxLines, fallbackMaxLines, minScale) {
            fitText(measurer, text, base, width, maxLines, fallbackMaxLines, minScale)
        }
        Text(
            text,
            style = fit.style,
            color = color,
            textAlign = textAlign,
            maxLines = fit.lines,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private class FittedText(val style: TextStyle, val lines: Int)

private fun fitText(measurer: TextMeasurer, text: String, style: TextStyle, width: Int, maxLines: Int, fallback: Int, minScale: Float): FittedText {
    val most = maxOf(maxLines, fallback)
    if (width == Constraints.Infinity || width <= 0 || !style.fontSize.isSpecified || text.isEmpty()) return FittedText(style, most)
    val scales = generateSequence(1f) { it - 0.05f }.takeWhile { it >= minScale - 0.001f }.toList()
    for (lines in listOf(maxLines, fallback).distinct()) {
        for (scale in scales) {
            val candidate = scaledStyle(style, scale)
            val layout = measurer.measure(text, candidate, maxLines = lines, constraints = Constraints(maxWidth = width))
            if (!layout.hasVisualOverflow && !breaksInsideWord(layout, text)) return FittedText(candidate, lines)
        }
    }
    return FittedText(scaledStyle(style, minScale), most)
}

private fun scaledStyle(style: TextStyle, scale: Float): TextStyle = if (scale >= 0.999f) style else style.copy(
    fontSize = style.fontSize * scale,
    lineHeight = if (style.lineHeight.isSpecified) style.lineHeight * scale else style.lineHeight,
)

/** True when a line ends inside a word — the "letters falling under each other" case on narrow screens. */
private fun breaksInsideWord(layout: TextLayoutResult, text: String): Boolean {
    for (i in 0 until layout.lineCount - 1) {
        val end = layout.getLineEnd(i)
        if (end in 1 until text.length && text[end - 1].isLetterOrDigit() && text[end].isLetterOrDigit()) return true
    }
    return false
}
