package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.PinFlowMode
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalExnessColors
import kotlin.math.roundToInt

@Composable
fun AppLockScreen(
    mode: PinFlowMode,
    enteredPinLength: Int,
    errorMessageRes: Int?,
    errorShakeTrigger: Int,
    canUseBiometric: Boolean,
    showCancelButton: Boolean,
    onDigitPressed: (Int) -> Unit,
    onBackspacePressed: () -> Unit,
    onBiometricPressed: () -> Unit,
    onCancelPressed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val exnessColors = LocalExnessColors.current
    val haptic = LocalHapticFeedback.current
    val shakeOffset = remember { Animatable(0f) }

    LaunchedEffect(errorShakeTrigger) {
        if (errorShakeTrigger > 0) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            val offsets = listOf(-22f, 22f, -16f, 16f, -8f, 8f, 0f)
            for (target in offsets) {
                shakeOffset.animateTo(target, animationSpec = tween(durationMillis = 38))
            }
        }
    }

    val titleRes = when (mode) {
        PinFlowMode.UNLOCK -> R.string.lock_title
        PinFlowMode.CREATE_NEW -> R.string.lock_create_title
        PinFlowMode.CONFIRM_NEW -> R.string.lock_confirm_title
        PinFlowMode.VERIFY_DISABLE -> R.string.lock_verify_disable_title
        PinFlowMode.VERIFY_CURRENT_FOR_CHANGE -> R.string.lock_change_current_title
    }
    val subtitleRes = when (mode) {
        PinFlowMode.UNLOCK -> R.string.lock_subtitle
        PinFlowMode.CREATE_NEW -> R.string.lock_create_subtitle
        PinFlowMode.CONFIRM_NEW -> R.string.lock_confirm_subtitle
        PinFlowMode.VERIFY_DISABLE -> R.string.lock_verify_disable_subtitle
        PinFlowMode.VERIFY_CURRENT_FOR_CHANGE -> R.string.lock_change_current_subtitle
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(exnessColors.voidBackground)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(exnessColors.goldAmbientGlow, Color.Transparent),
                        center = Offset(size.width / 2f, size.height * 0.24f),
                        radius = size.minDimension * 0.6f,
                    ),
                    center = Offset(size.width / 2f, size.height * 0.24f),
                    radius = size.minDimension * 0.6f,
                )
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp)
            .testTag("app_lock_screen"),
    ) {
        val isCompactLandscape = maxWidth > maxHeight && maxHeight < 520.dp

        if (showCancelButton) {
            TextButton(
                onClick = onCancelPressed,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .testTag("pin_cancel_button"),
            ) {
                Text(
                    text = stringResource(R.string.lock_cancel),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        if (isCompactLandscape) {
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .widthIn(max = 680.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(32.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LockHeaderSection(
                    titleRes = titleRes,
                    subtitleRes = subtitleRes,
                    enteredPinLength = enteredPinLength,
                    errorMessageRes = errorMessageRes,
                    shakeOffsetPx = shakeOffset.value,
                    logoSize = 68.dp,
                    modifier = Modifier.weight(1f),
                )
                PinKeypad(
                    keySize = 54.dp,
                    verticalSpacing = 10.dp,
                    horizontalSpacing = 14.dp,
                    canUseBiometric = canUseBiometric,
                    hasDigits = enteredPinLength > 0,
                    onDigitPressed = { digit ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onDigitPressed(digit)
                    },
                    onBackspacePressed = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onBackspacePressed()
                    },
                    onBiometricPressed = onBiometricPressed,
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .widthIn(max = 360.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                LockHeaderSection(
                    titleRes = titleRes,
                    subtitleRes = subtitleRes,
                    enteredPinLength = enteredPinLength,
                    errorMessageRes = errorMessageRes,
                    shakeOffsetPx = shakeOffset.value,
                    logoSize = 90.dp,
                )

                Spacer(modifier = Modifier.height(32.dp))

                PinKeypad(
                    keySize = 68.dp,
                    verticalSpacing = 14.dp,
                    horizontalSpacing = 22.dp,
                    canUseBiometric = canUseBiometric,
                    hasDigits = enteredPinLength > 0,
                    onDigitPressed = { digit ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onDigitPressed(digit)
                    },
                    onBackspacePressed = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onBackspacePressed()
                    },
                    onBiometricPressed = onBiometricPressed,
                )
            }
        }
    }
}

@Composable
private fun LockHeaderSection(
    titleRes: Int,
    subtitleRes: Int,
    enteredPinLength: Int,
    errorMessageRes: Int?,
    shakeOffsetPx: Float,
    logoSize: Dp,
    modifier: Modifier = Modifier,
) {
    val exnessColors = LocalExnessColors.current

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painter = painterResource(R.drawable.exness_logo),
            contentDescription = stringResource(R.string.logo_content_description),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(logoSize)
                .clip(CircleShape)
                .border(1.dp, exnessColors.goldHairline, CircleShape),
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = stringResource(titleRes),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = stringResource(subtitleRes),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(22.dp))

        Row(
            modifier = Modifier
                .offset { IntOffset(shakeOffsetPx.roundToInt(), 0) }
                .testTag("pin_dots_row"),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(4) { index ->
                val isFilled = index < enteredPinLength
                val dotScale by animateFloatAsState(
                    targetValue = if (isFilled) 1.18f else 1f,
                    animationSpec = spring(stiffness = Spring.StiffnessMedium),
                    label = "pin_dot_$index",
                )
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .scale(dotScale)
                        .clip(CircleShape)
                        .background(
                            when {
                                errorMessageRes != null -> MaterialTheme.colorScheme.error
                                isFilled -> MaterialTheme.colorScheme.primary
                                else -> Color.Transparent
                            },
                        )
                        .border(
                            width = 1.5.dp,
                            color = when {
                                errorMessageRes != null -> MaterialTheme.colorScheme.error
                                isFilled -> MaterialTheme.colorScheme.primary
                                else -> exnessColors.goldHairline
                            },
                            shape = CircleShape,
                        ),
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Box(
            modifier = Modifier.height(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (errorMessageRes != null) {
                Text(
                    text = stringResource(errorMessageRes),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("pin_error_text"),
                )
            }
        }
    }
}

@Composable
private fun PinKeypad(
    keySize: Dp,
    verticalSpacing: Dp,
    horizontalSpacing: Dp,
    canUseBiometric: Boolean,
    hasDigits: Boolean,
    onDigitPressed: (Int) -> Unit,
    onBackspacePressed: () -> Unit,
    onBiometricPressed: () -> Unit,
) {
    val rows = listOf(
        listOf(1, 2, 3),
        listOf(4, 5, 6),
        listOf(7, 8, 9),
    )

    Column(
        verticalArrangement = Arrangement.spacedBy(verticalSpacing),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        rows.forEach { rowDigits ->
            Row(horizontalArrangement = Arrangement.spacedBy(horizontalSpacing)) {
                rowDigits.forEach { digit ->
                    PinDigitKey(
                        digit = digit,
                        size = keySize,
                        onClick = { onDigitPressed(digit) },
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(horizontalSpacing),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (canUseBiometric) {
                Surface(
                    modifier = Modifier
                        .size(keySize)
                        .clip(CircleShape)
                        .clickable(onClick = onBiometricPressed)
                        .testTag("pin_biometric_button"),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Fingerprint,
                            contentDescription = stringResource(R.string.lock_use_biometric),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.width(keySize))
            }

            PinDigitKey(
                digit = 0,
                size = keySize,
                onClick = { onDigitPressed(0) },
            )

            Surface(
                modifier = Modifier
                    .size(keySize)
                    .clip(CircleShape)
                    .clickable(enabled = hasDigits, onClick = onBackspacePressed)
                    .testTag("pin_backspace_button"),
                shape = CircleShape,
                color = Color.Transparent,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Backspace,
                        contentDescription = stringResource(R.string.lock_backspace),
                        tint = if (hasDigits) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                        },
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PinDigitKey(
    digit: Int,
    size: Dp,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag("pin_key_$digit"),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = digit.toString(),
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 22.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
