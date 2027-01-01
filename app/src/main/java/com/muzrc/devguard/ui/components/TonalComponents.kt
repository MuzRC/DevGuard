package com.muzrc.devguard.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.muzrc.devguard.ui.theme.AccentPrimary
import com.muzrc.devguard.ui.theme.AmoledBlack
import com.muzrc.devguard.ui.theme.OutlineDark
import com.muzrc.devguard.ui.theme.SemanticSuccess
import com.muzrc.devguard.ui.theme.SurfaceDark
import com.muzrc.devguard.ui.theme.SurfaceElevated
import com.muzrc.devguard.ui.theme.TextPrimary
import com.muzrc.devguard.ui.theme.TextSecondary

/**
 * 1. TonalDarkCard — Kad gelap bertona dengan sempadan bergradasi halus apabila aktif.
 */
@Composable
fun TonalDarkCard(
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
    isActive: Boolean = accentColor != null,
    cornerRadius: Dp = 16.dp,
    contentPadding: PaddingValues = PaddingValues(14.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val bgBrush = if (isActive && accentColor != null) {
        Brush.linearGradient(
            colors = listOf(
                accentColor.copy(alpha = 0.12f),
                SurfaceDark
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                SurfaceElevated.copy(alpha = 0.65f),
                SurfaceDark
            )
        )
    }
    val borderBrush = if (isActive && accentColor != null) {
        Brush.linearGradient(
            colors = listOf(
                accentColor.copy(alpha = 0.50f),
                OutlineDark
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                OutlineDark,
                OutlineDark.copy(alpha = 0.7f)
            )
        )
    }

    val clickableModifier = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else {
        Modifier
    }

    Column(
        modifier = modifier
            .clip(shape)
            .background(brush = bgBrush, shape = shape)
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .then(clickableModifier)
            .padding(contentPadding),
        content = content
    )
}

/**
 * 2. StatusPillBadge — Kapsul status ringkas (1 baris, tidak pecah) dengan pilihan titik berdenyut.
 */
@Composable
fun StatusPillBadge(
    text: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    pulsing: Boolean = false
) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier = modifier
            .clip(shape)
            .background(accentColor.copy(alpha = 0.16f), shape)
            .border(1.dp, accentColor.copy(alpha = 0.38f), shape)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (pulsing) {
            val transition = rememberInfiniteTransition(label = "status_pulse")
            val pulseAlpha by transition.animateFloat(
                initialValue = 0.35f,
                targetValue = 1.0f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "pulse_alpha"
            )
            val pulseScale by transition.animateFloat(
                initialValue = 0.80f,
                targetValue = 1.15f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "pulse_scale"
            )
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .scale(pulseScale)
                    .alpha(pulseAlpha)
                    .clip(CircleShape)
                    .background(accentColor)
            )
        }
        Text(
            text = text,
            color = accentColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 12.sp,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * 3. SegmentedPillRow — Penapis pantas / pilihan mod berbentuk kapsul sebaris.
 */
@Composable
fun <T> SegmentedPillRow(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = AccentPrimary
) {
    val containerShape = RoundedCornerShape(50)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(containerShape)
            .background(SurfaceDark, containerShape)
            .border(1.dp, OutlineDark, containerShape)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            val itemShape = RoundedCornerShape(50)
            val bgModifier = if (isSelected) {
                Modifier
                    .background(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.24f),
                                accentColor.copy(alpha = 0.12f)
                            )
                        ),
                        shape = itemShape
                    )
                    .border(
                        width = 1.dp,
                        color = accentColor.copy(alpha = 0.55f),
                        shape = itemShape
                    )
            } else {
                Modifier
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(itemShape)
                    .then(bgModifier)
                    .clickable { onSelect(value) }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = if (isSelected) accentColor else TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/**
 * 4. GradientActionButton — Butang tindakan utama bergradasi (teks hitam tebal 1 baris).
 */
@Composable
fun GradientActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
    startColor: Color = AccentPrimary,
    endColor: Color = SemanticSuccess,
    height: Dp = 44.dp
) {
    val shape = RoundedCornerShape(12.dp)
    val canClick = enabled && !loading
    val bgBrush = if (canClick) {
        Brush.horizontalGradient(colors = listOf(startColor, endColor))
    } else {
        Brush.horizontalGradient(
            colors = listOf(
                OutlineDark,
                SurfaceElevated
            )
        )
    }

    Row(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(brush = bgBrush, shape = shape)
            .clickable(enabled = canClick, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = if (canClick) AmoledBlack else TextSecondary
            )
            Spacer(modifier = Modifier.width(8.dp))
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (canClick) AmoledBlack else TextSecondary,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = text,
            color = if (canClick) AmoledBlack else TextSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Butang sekunder gelap bertona untuk tindakan sampingan (Pin, Batal, Pelayar, dll.).
 */
@Composable
fun TonalOutlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accentColor: Color = AccentPrimary,
    enabled: Boolean = true,
    loading: Boolean = false,
    height: Dp = 42.dp
) {
    val shape = RoundedCornerShape(12.dp)
    val canClick = enabled && !loading
    val fgColor = if (canClick) accentColor else TextSecondary

    Row(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(SurfaceElevated, shape)
            .border(
                width = 1.dp,
                color = if (canClick) accentColor.copy(alpha = 0.42f) else OutlineDark,
                shape = shape
            )
            .clickable(enabled = canClick, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(15.dp),
                strokeWidth = 2.dp,
                color = fgColor
            )
            Spacer(modifier = Modifier.width(8.dp))
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = text,
            color = fgColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * 5. MinimalSwitchRow — Baris tetapan hidup/mati kemas dengan suis SemanticSuccess & ikon ? pilihan.
 */
@Composable
fun MinimalSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    badgeText: String? = null,
    badgeColor: Color = SemanticSuccess,
    badgePulsing: Boolean = false,
    leadingIcon: ImageVector? = null,
    leadingTint: Color = AccentPrimary,
    enabled: Boolean = true,
    helpTitle: String? = null,
    helpDescription: String? = null,
    trailingAction: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (leadingIcon != null) {
            TonalIconBadge(icon = leadingIcon, tint = leadingTint)
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (helpTitle != null && helpDescription != null) {
                    InfoHelpIconButton(title = helpTitle, description = helpDescription)
                }
            }

            if (subtitle != null || badgeText != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (badgeText != null) {
                        StatusPillBadge(
                            text = badgeText,
                            accentColor = badgeColor,
                            pulsing = badgePulsing
                        )
                    }
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                }
            }
        }

        if (trailingAction != null) {
            trailingAction()
        }

        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = AmoledBlack,
                checkedTrackColor = SemanticSuccess,
                checkedBorderColor = SemanticSuccess,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = SurfaceElevated,
                uncheckedBorderColor = OutlineDark,
                disabledCheckedThumbColor = AmoledBlack.copy(alpha = 0.6f),
                disabledCheckedTrackColor = SemanticSuccess.copy(alpha = 0.35f),
                disabledUncheckedThumbColor = TextSecondary.copy(alpha = 0.45f),
                disabledUncheckedTrackColor = SurfaceDark
            )
        )
    }
}

/**
 * 6. CompactStepperRow — Pelaras angka ringkas (- nilai +) tanpa teks terpotong di skrin kecil.
 */
@Composable
fun CompactStepperRow(
    label: String,
    valueText: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier,
    canDecrement: Boolean = true,
    canIncrement: Boolean = true,
    subtitle: String? = null,
    helpTitle: String? = null,
    helpDescription: String? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (helpTitle != null && helpDescription != null) {
                    InfoHelpIconButton(title = helpTitle, description = helpDescription)
                }
            }
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StepperCircleButton(
                icon = Icons.Rounded.Remove,
                contentDescription = "Kurangkan",
                enabled = canDecrement,
                onClick = onDecrement
            )
            Text(
                text = valueText,
                color = AccentPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                textAlign = TextAlign.Center,
                modifier = Modifier.defaultMinSize(minWidth = 52.dp)
            )
            StepperCircleButton(
                icon = Icons.Rounded.Add,
                contentDescription = "Tambahkan",
                enabled = canIncrement,
                onClick = onIncrement
            )
        }
    }
}

@Composable
private fun StepperCircleButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(if (enabled) SurfaceElevated else SurfaceDark, CircleShape)
            .border(
                width = 1.dp,
                color = if (enabled) AccentPrimary.copy(alpha = 0.45f) else OutlineDark,
                shape = CircleShape
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) TextPrimary else TextSecondary.copy(alpha = 0.4f),
            modifier = Modifier.size(16.dp)
        )
    }
}

/**
 * 7. InfoHelpIconButton — Ikon '?' bulat halus yang memaparkan kad terapung bertona apabila diketik.
 */
@Composable
fun InfoHelpIconButton(
    title: String,
    description: String,
    modifier: Modifier = Modifier
) {
    var showDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(SurfaceElevated, CircleShape)
            .border(1.dp, OutlineDark, CircleShape)
            .clickable { showDialog = true },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.HelpOutline,
            contentDescription = "Info $title",
            tint = TextSecondary,
            modifier = Modifier.size(14.dp)
        )
    }

    if (showDialog) {
        Dialog(
            onDismissRequest = { showDialog = false },
            properties = DialogProperties(
                dismissOnBackPress = true,
                dismissOnClickOutside = true
            )
        ) {
            TonalDarkCard(
                accentColor = AccentPrimary,
                isActive = true,
                cornerRadius = 18.dp,
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = AccentPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { showDialog = false },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Tutup",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )
            }
        }
    }
}

/**
 * Lencana ikon bulat gelap bertona untuk baris status/tetapan.
 */
@Composable
fun TonalIconBadge(
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.14f), CircleShape)
            .border(1.dp, tint.copy(alpha = 0.30f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(19.dp)
        )
    }
}
