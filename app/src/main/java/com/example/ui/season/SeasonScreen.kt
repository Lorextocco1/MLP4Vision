package com.example.ui.season

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.CelestialAudioToggleButton
import com.example.ui.components.CelestialIcons
import com.example.ui.components.proceduralEclipseLighting
import com.example.ui.components.softAmbientBacklight
import com.example.ui.theme.CelestialThemeSpec

private val AllSeasons: List<Int> = (1..9).toList()

@Composable
fun SeasonStyleScreen(
    themeSpec: CelestialThemeSpec,
    lightSourceRoot: Offset,
    timeSec: Float,
    glowPulse: Float,
    soundEnabled: Boolean,
    onToggleSound: () -> Unit,
    listState: LazyListState = rememberLazyListState(),
    hiddenSeasonNumber: Int? = null,
    contentAlpha: Float = 1f,
    onSeasonBoundsUpdated: (Int, Rect) -> Unit = { _, _ -> },
    onSeasonTap: (Int, Rect) -> Unit = { _, _ -> },
    onBackCenterMeasured: (Offset) -> Unit = {},
    onBackToTitle: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackToTitle)

    var backCenterRoot by remember { mutableStateOf(Offset.Zero) }
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val seasonWord = stringResource(R.string.season_word)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = contentAlpha.coerceIn(0f, 1f) }
    ) {
        val emblemMaxWidth = (maxWidth * 0.86f).coerceAtMost(360.dp)

        // Vertical scrollable column of Seasons 1 through 9 over the persistent living sky
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("seasons_column"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = statusBarTop + 76.dp,
                bottom = navBarBottom + 32.dp
            )
        ) {
            items(
                items = AllSeasons,
                key = { seasonNumber -> seasonNumber }
            ) { seasonNumber ->
                var itemBoundsRoot by remember(seasonNumber) { mutableStateOf(Rect.Zero) }
                val itemCenterRoot = itemBoundsRoot.center
                val isHiddenForTransition = hiddenSeasonNumber == seasonNumber
                MlpSeasonEmblem(
                    seasonWord = seasonWord,
                    seasonNumber = seasonNumber.toString(),
                    contentDescriptionText = stringResource(R.string.cd_season_emblem, seasonNumber),
                    themeSpec = themeSpec,
                    lightSourceRoot = lightSourceRoot,
                    emblemCenterRoot = itemCenterRoot,
                    timeSec = timeSec,
                    glowPulse = glowPulse,
                    onClick = { onSeasonTap(seasonNumber, itemBoundsRoot) },
                    modifier = Modifier
                        .widthIn(max = emblemMaxWidth)
                        .graphicsLayer {
                            alpha = if (isHiddenForTransition) 0f else 1f
                        }
                        .onGloballyPositioned { coords ->
                            val pos = coords.positionInRoot()
                            val measured = Rect(
                                left = pos.x,
                                top = pos.y,
                                right = pos.x + coords.size.width.toFloat(),
                                bottom = pos.y + coords.size.height.toFloat()
                            )
                            itemBoundsRoot = measured
                            onSeasonBoundsUpdated(seasonNumber, measured)
                        }
                        .testTag("season_emblem_$seasonNumber")
                )
            }
        }

        // Floating Top Bar: theme-adaptive Back button on left + centered Audio toggle
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .widthIn(max = 620.dp)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Surface(
                color = themeSpec.surfaceColor.copy(
                    alpha = if (themeSpec.isDark) 0.92f else 0.88f
                ),
                shape = CircleShape,
                border = BorderStroke(
                    1.2.dp,
                    themeSpec.surfaceBorderColor.copy(alpha = 0.72f)
                ),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .onGloballyPositioned { coords ->
                        val pos = coords.positionInRoot()
                        val center = Offset(
                            pos.x + coords.size.width / 2f,
                            pos.y + coords.size.height / 2f
                        )
                        backCenterRoot = center
                        onBackCenterMeasured(center)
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
                        elementCenterRoot = backCenterRoot,
                        timeSec = timeSec,
                        cornerRadius = 24.dp
                    )
            ) {
                IconButton(
                    onClick = onBackToTitle,
                    modifier = Modifier.testTag("season_back_button")
                ) {
                    Icon(
                        imageVector = CelestialIcons.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back_to_title),
                        tint = themeSpec.accentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            CelestialAudioToggleButton(
                soundEnabled = soundEnabled,
                themeSpec = themeSpec,
                lightSourceRoot = lightSourceRoot,
                timeSec = timeSec,
                glowPulse = glowPulse,
                onToggle = onToggleSound,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}
