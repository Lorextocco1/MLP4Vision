package com.example.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.CelestialIcons
import com.example.ui.theme.CelestialThemeSpec
import kotlin.math.roundToInt

@Composable
fun PlayerStreamStatusOverlay(
    streamState: PlayerStreamState,
    themeSpec: CelestialThemeSpec,
    onDownloadCurrentEpisode: () -> Unit,
    onCancelCurrentDownload: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    when (streamState) {
        is PlayerStreamState.Ready -> Unit

        is PlayerStreamState.Loading -> {
            PlayerStatusCard(
                themeSpec = themeSpec,
                modifier = modifier
                    .padding(horizontal = 28.dp)
                    .testTag("player_loading_card")
            ) {
                CircularProgressIndicator(
                    color = themeSpec.accentColor,
                    trackColor = themeSpec.surfaceBorderColor.copy(alpha = 0.22f),
                    strokeWidth = 3.5.dp,
                    modifier = Modifier.size(44.dp)
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.player_loading_title),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    ),
                    color = themeSpec.onSurfaceColor,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.player_loading_sub),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                    color = themeSpec.hintTextColor,
                    textAlign = TextAlign.Center
                )
            }
        }

        is PlayerStreamState.NotDownloaded -> {
            PlayerStatusCard(
                themeSpec = themeSpec,
                modifier = modifier
                    .padding(horizontal = 28.dp)
                    .testTag("player_not_downloaded_card")
            ) {
                Icon(
                    imageVector = CelestialIcons.Download,
                    contentDescription = null,
                    tint = themeSpec.accentColor,
                    modifier = Modifier.size(40.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.player_not_downloaded_title),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    ),
                    color = themeSpec.onSurfaceColor,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.player_not_downloaded_sub),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = themeSpec.hintTextColor,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))
                PlayerPrimaryPillButton(
                    icon = CelestialIcons.Download,
                    label = stringResource(R.string.player_download_now),
                    themeSpec = themeSpec,
                    onClick = onDownloadCurrentEpisode,
                    modifier = Modifier.testTag("player_download_now_button")
                )
            }
        }

        is PlayerStreamState.Downloading -> {
            val pct = streamState.progressPercent.roundToInt().coerceIn(0, 100)
            PlayerStatusCard(
                themeSpec = themeSpec,
                modifier = modifier
                    .padding(horizontal = 28.dp)
                    .testTag("player_downloading_card")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (pct > 0) {
                        CircularProgressIndicator(
                            progress = { pct / 100f },
                            color = themeSpec.accentColor,
                            trackColor = themeSpec.surfaceBorderColor.copy(alpha = 0.24f),
                            strokeWidth = 4.dp,
                            modifier = Modifier.size(56.dp)
                        )
                    } else {
                        CircularProgressIndicator(
                            color = themeSpec.accentColor,
                            trackColor = themeSpec.surfaceBorderColor.copy(alpha = 0.24f),
                            strokeWidth = 4.dp,
                            modifier = Modifier.size(56.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.episode_downloading_percent, pct),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp
                        ),
                        color = themeSpec.onSurfaceColor
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.player_downloading_title),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.5.sp
                    ),
                    color = themeSpec.onSurfaceColor,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))
                PlayerSecondaryPillButton(
                    icon = CelestialIcons.Close,
                    label = stringResource(R.string.player_downloading_cancel),
                    themeSpec = themeSpec,
                    onClick = onCancelCurrentDownload,
                    modifier = Modifier.testTag("player_cancel_download_button")
                )
            }
        }

        is PlayerStreamState.Error -> {
            PlayerStatusCard(
                themeSpec = themeSpec,
                modifier = modifier
                    .padding(horizontal = 28.dp)
                    .testTag("player_error_card")
            ) {
                Icon(
                    imageVector = CelestialIcons.CloudOff,
                    contentDescription = null,
                    tint = themeSpec.accentColor,
                    modifier = Modifier.size(38.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.player_error_title),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    ),
                    color = themeSpec.onSurfaceColor,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = streamState.message,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                    color = themeSpec.hintTextColor,
                    textAlign = TextAlign.Center,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(16.dp))
                PlayerPrimaryPillButton(
                    icon = CelestialIcons.Refresh,
                    label = stringResource(R.string.player_retry),
                    themeSpec = themeSpec,
                    onClick = onRetry,
                    modifier = Modifier.testTag("player_retry_button")
                )
            }
        }
    }
}

@Composable
private fun PlayerPrimaryPillButton(
    icon: ImageVector,
    label: String,
    themeSpec: CelestialThemeSpec,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        themeSpec.ctaTopColor,
                        themeSpec.ctaMidColor,
                        themeSpec.ctaBottomColor
                    )
                )
            )
            .border(1.4.dp, themeSpec.ctaBorderTopColor, shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = Color.White),
                onClick = onClick
            )
            .padding(horizontal = 22.dp, vertical = 10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = themeSpec.ctaBorderTopColor,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            ),
            color = Color.White
        )
    }
}

@Composable
private fun PlayerSecondaryPillButton(
    icon: ImageVector,
    label: String,
    themeSpec: CelestialThemeSpec,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(themeSpec.surfaceElevatedColor.copy(alpha = 0.86f))
            .border(1.2.dp, themeSpec.surfaceBorderColor.copy(alpha = 0.72f), shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = themeSpec.accentColor),
                onClick = onClick
            )
            .padding(horizontal = 20.dp, vertical = 10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = themeSpec.accentColor,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp
            ),
            color = themeSpec.onSurfaceColor
        )
    }
}

@Composable
private fun PlayerStatusCard(
    themeSpec: CelestialThemeSpec,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .widthIn(max = 380.dp)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        themeSpec.surfaceElevatedColor.copy(alpha = 0.94f),
                        themeSpec.surfaceColor.copy(alpha = 0.90f)
                    )
                )
            )
            .border(
                width = 1.4.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        themeSpec.ctaBorderTopColor,
                        themeSpec.surfaceBorderColor.copy(alpha = 0.72f),
                        themeSpec.ctaBorderBottomColor
                    )
                ),
                shape = shape
            )
            .padding(24.dp)
    ) {
        content()
    }
}
