package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AegisCardBackground
import com.example.ui.theme.AegisCardBorder
import com.example.ui.theme.AegisGoldBorder
import com.example.ui.theme.AegisGoldBright
import com.example.ui.theme.AegisLavenderBorder
import com.example.ui.theme.AegisLavenderSoft
import com.example.ui.theme.AegisPrimaryCyan
import com.example.ui.theme.AegisPurple
import com.example.ui.theme.AegisTextMuted
import com.example.ui.theme.AegisTextPrimary
import com.example.ui.theme.AegisTextSecondary
import com.example.ui.theme.ClassicalBodyFont
import com.example.ui.theme.ClassicalDisplayFont

/**
 * Shared animated countdown ring in Luminous Sky, Lavender & Gold (with clean Discreet Mode fallback).
 */
@Composable
fun AnimatedCountdownRing(
    progress: Float,
    countdownText: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    subtitle: String? = null,
    countdownTestTag: String? = null,
    ringSize: Dp = 154.dp,
    strokeWidth: Dp = 10.dp,
    countdownFontSize: TextUnit? = null,
    discreetMode: Boolean = false,
    accentStart: Color = AegisPrimaryCyan,
    accentMid: Color = AegisPurple,
    accentEnd: Color = AegisGoldBright
) {
    val clampedProgress = progress.coerceIn(0.03f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = clampedProgress,
        animationSpec = spring(
            dampingRatio = 0.80f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "CountdownRingProgress"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "CountdownRingMotion")
    val ringHaloPulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "CountdownRingHalo"
    )
    val sweepShimmerRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "CountdownShimmerRotation"
    )

    val isCompact = ringSize < 100.dp
    val effectiveCountdownSize = countdownFontSize ?: when {
        ringSize <= 64.dp -> 13.sp
        ringSize <= 96.dp -> 18.sp
        ringSize <= 136.dp -> 26.sp
        else -> 32.sp
    }

    val ringColors = if (discreetMode) {
        listOf(Color(0xFF475569), Color(0xFF64748B), Color(0xFF334155))
    } else {
        listOf(accentStart, accentMid, accentEnd, accentStart)
    }
    val trackColor = if (discreetMode) Color(0xFFE2E8F0) else accentStart.copy(alpha = 0.14f)
    val innerFill = if (discreetMode) Color.White else Color.White.copy(alpha = 0.78f)
    val inkColor = if (discreetMode) Color(0xFF1E293B) else AegisTextPrimary
    val mutedInk = if (discreetMode) Color(0xFF64748B) else AegisTextMuted

    Box(
        modifier = modifier.size(ringSize),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val strokePx = strokeWidth.toPx()
            val outerR = (size.minDimension / 2f) - strokePx * 0.65f
            val innerR = outerR - strokePx * 0.55f

            if (!discreetMode && !isCompact) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentStart.copy(alpha = 0.14f + 0.08f * ringHaloPulse),
                            accentMid.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = size.minDimension * 0.5f
                    ),
                    radius = size.minDimension * 0.5f,
                    center = center
                )
            }

            // Frosted core disc
            drawCircle(
                color = innerFill,
                radius = innerR.coerceAtLeast(1f),
                center = center
            )

            val arcTopLeft = Offset(center.x - outerR, center.y - outerR)
            val arcSize = Size(outerR * 2f, outerR * 2f)

            // Track ring
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            // Rotating shimmer highlight underneath active arc
            if (!discreetMode) {
                rotate(degrees = sweepShimmerRotation, pivot = center) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                Color.Transparent,
                                accentEnd.copy(alpha = 0.28f),
                                Color.White.copy(alpha = 0.55f),
                                Color.Transparent
                            ),
                            center = center
                        ),
                        startAngle = 0f,
                        sweepAngle = 110f,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx * 0.45f, cap = StrokeCap.Round)
                    )
                }
            }

            // Active countdown progress arc
            drawArc(
                brush = Brush.sweepGradient(
                    colors = ringColors,
                    center = center
                ),
                startAngle = -90f,
                sweepAngle = 360f * animatedProgress,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = if (isCompact) 6.dp else 14.dp)
        ) {
            if (!label.isNullOrBlank() && !isCompact) {
                Text(
                    text = label,
                    color = mutedInk,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    fontFamily = ClassicalBodyFont,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
            }
            Text(
                text = countdownText,
                color = inkColor,
                fontSize = effectiveCountdownSize,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = if (countdownText.any { it.isDigit() }) FontFamily.Monospace else ClassicalDisplayFont,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = if (countdownTestTag != null) Modifier.testTag(countdownTestTag) else Modifier
            )
            if (!subtitle.isNullOrBlank() && !isCompact) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = if (discreetMode) Color(0xFF475569) else AegisPurple,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = ClassicalBodyFont,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Calm, centered expandable toggle pill keeping resting block screens uncluttered while preserving
 * full forensic/rule details one tap away.
 */
@Composable
fun ExpandableDetailsPill(
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    collapsedLabel: String = "Details",
    expandedLabel: String = "Hide details",
    toggleTestTag: String? = null,
    contentTestTag: String? = null,
    discreetMode: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        label = "DetailsPillChevron"
    )
    val pillBg = if (discreetMode) Color.White else AegisCardBackground.copy(alpha = 0.90f)
    val pillBorder = if (discreetMode) Color(0xFFCBD5E1) else AegisCardBorder
    val pillInk = if (discreetMode) Color(0xFF334155) else AegisTextPrimary

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.fillMaxWidth()
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = pillBg,
            border = BorderStroke(1.dp, pillBorder),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(50))
                .clickable(
                    role = Role.Button,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true),
                    onClick = onToggle
                )
                .let { if (toggleTestTag != null) it.testTag(toggleTestTag) else it }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
            ) {
                Text(
                    text = if (expanded) expandedLabel else collapsedLabel,
                    color = pillInk,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = ClassicalBodyFont
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = if (expanded) expandedLabel else collapsedLabel,
                    tint = if (discreetMode) Color(0xFF475569) else AegisPrimaryCyan,
                    modifier = Modifier
                        .size(18.dp)
                        .graphicsLayer { rotationZ = chevronRotation }
                )
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(200)) + expandVertically(
                animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)
            ),
            exit = fadeOut(tween(150)) + shrinkVertically(tween(180))
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (discreetMode) Color.White else AegisLavenderSoft.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, if (discreetMode) Color(0xFFD8E0EA) else AegisLavenderBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
                    .let { if (contentTestTag != null) it.testTag(contentTestTag) else it }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    content = content
                )
            }
        }
    }
}

/**
 * Tiny accessible (?) info button for PiqoraX policy & rule rows. Maintains 48dp minimum touch
 * target while staying visually compact.
 */
@Composable
fun CompactPolicyInfoToggle(
    expanded: Boolean,
    onToggle: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .clip(CircleShape)
            .clickable(
                role = Role.Button,
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = 20.dp),
                onClick = onToggle
            )
            .let { if (testTag != null) it.testTag(testTag) else it },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(if (expanded) AegisPrimaryCyan else AegisLavenderSoft)
                .border(
                    1.dp,
                    if (expanded) AegisPrimaryCyan else AegisLavenderBorder,
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.HelpOutline,
                contentDescription = contentDescription,
                tint = if (expanded) Color.White else AegisPurple,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
fun CompactPolicyExplanationBanner(
    visible: Boolean,
    text: String,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)) + expandVertically(
            animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)
        ),
        exit = fadeOut(tween(140)) + shrinkVertically(tween(160))
    ) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.78f))
                .border(1.dp, AegisGoldBorder.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 9.dp)
                .let { if (testTag != null) it.testTag(testTag) else it }
        ) {
            Text(
                text = text,
                color = AegisTextSecondary,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                fontFamily = ClassicalBodyFont
            )
        }
    }
}
