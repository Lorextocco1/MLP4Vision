package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.CelestialMode
import com.example.ui.theme.CelestialThemeSpec
import com.example.ui.title.drawProceduralEclipseLighting
import com.example.ui.title.drawSoftAmbientPillGlow

fun Modifier.proceduralEclipseLighting(
    intensity: Float,
    lightSourceRoot: Offset,
    elementCenterRoot: Offset,
    timeSec: Float,
    cornerRadius: Dp
): Modifier = this.drawBehind {
    drawProceduralEclipseLighting(
        intensity = intensity,
        lightSourceRoot = lightSourceRoot,
        elementCenterRoot = elementCenterRoot,
        timeSec = timeSec,
        cornerRadiusPx = cornerRadius.toPx()
    )
}

fun Modifier.softAmbientBacklight(
    mode: CelestialMode,
    intensity: Float,
    pulse: Float,
    cornerRadius: Dp
): Modifier = this.drawBehind {
    drawSoftAmbientPillGlow(
        mode = mode,
        intensity = intensity,
        pulse = pulse,
        cornerRadiusPx = cornerRadius.toPx()
    )
}

@Composable
fun CelestialAudioToggleButton(
    soundEnabled: Boolean,
    themeSpec: CelestialThemeSpec,
    lightSourceRoot: Offset,
    timeSec: Float,
    glowPulse: Float,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    var audioCenter by remember { mutableStateOf(Offset.Zero) }
    Surface(
        color = themeSpec.surfaceColor.copy(
            alpha = if (themeSpec.isDark) 0.92f else 0.88f
        ),
        shape = CircleShape,
        border = BorderStroke(1.2.dp, themeSpec.surfaceBorderColor.copy(alpha = 0.72f)),
        modifier = modifier
            .onGloballyPositioned { coords ->
                val pos = coords.positionInRoot()
                audioCenter = Offset(
                    pos.x + coords.size.width / 2f,
                    pos.y + coords.size.height / 2f
                )
            }
            .softAmbientBacklight(
                mode = themeSpec.mode,
                intensity = 0.52f * (1f - themeSpec.solarBacklightIntensity),
                pulse = glowPulse,
                cornerRadius = 24.dp
            )
            .proceduralEclipseLighting(
                intensity = themeSpec.solarBacklightIntensity,
                lightSourceRoot = lightSourceRoot,
                elementCenterRoot = audioCenter,
                timeSec = timeSec,
                cornerRadius = 24.dp
            )
    ) {
        IconButton(
            onClick = onToggle,
            modifier = Modifier.testTag("audio_toggle_button")
        ) {
            Icon(
                imageVector = if (soundEnabled) {
                    CelestialIcons.VolumeUp
                } else {
                    CelestialIcons.VolumeOff
                },
                contentDescription = stringResource(
                    if (soundEnabled) R.string.title_audio_on else R.string.title_audio_off
                ),
                tint = if (soundEnabled) {
                    themeSpec.accentColor
                } else {
                    themeSpec.onSurfaceColor.copy(alpha = 0.55f)
                },
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
