package com.example.ui.title

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.CelestialIcons
import com.example.ui.components.proceduralEclipseLighting
import com.example.ui.components.softAmbientBacklight
import com.example.ui.theme.CelestialThemeSpec
import com.example.ui.theme.TwilightDeep

@Composable
fun CreditsOverlay(
    visible: Boolean,
    themeSpec: CelestialThemeSpec,
    lightSourceRoot: Offset,
    timeSec: Float,
    glowPulse: Float,
    onOpenExternalLink: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (visible) {
        BackHandler(onBack = onDismiss)
    }

    val uriHandler = LocalUriHandler.current
    val githubUrl = stringResource(R.string.credits_github_url)
    val loonexUrl = stringResource(R.string.credits_loonex_url)

    fun openSafeUrl(url: String) {
        onOpenExternalLink()
        runCatching {
            uriHandler.openUri(url)
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(durationMillis = 220)),
        exit = fadeOut(tween(durationMillis = 180)),
        modifier = modifier.fillMaxSize()
    ) {
        val scrimColor = if (themeSpec.isDark) {
            Color(0xFF04010D).copy(alpha = 0.62f)
        } else {
            TwilightDeep.copy(alpha = 0.34f)
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(scrimColor)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 20.dp, vertical = 20.dp)
                .testTag("credits_overlay")
        ) {
            var cardCenterRoot by remember { mutableStateOf(Offset.Zero) }
            val cardShape = RoundedCornerShape(28.dp)

            Column(
                modifier = Modifier
                    .animateEnterExit(
                        enter = scaleIn(
                            initialScale = 0.78f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        ),
                        exit = scaleOut(
                            targetScale = 0.88f,
                            animationSpec = tween(durationMillis = 180)
                        )
                    )
                    .fillMaxWidth()
                    .widthIn(max = 480.dp)
                    .onGloballyPositioned { coords ->
                        val pos = coords.positionInRoot()
                        cardCenterRoot = Offset(
                            pos.x + coords.size.width / 2f,
                            pos.y + coords.size.height / 2f
                        )
                    }
                    .softAmbientBacklight(
                        mode = themeSpec.mode,
                        intensity = 0.78f * (1f - themeSpec.solarBacklightIntensity),
                        pulse = glowPulse,
                        cornerRadius = 28.dp
                    )
                    .proceduralEclipseLighting(
                        intensity = themeSpec.solarBacklightIntensity,
                        lightSourceRoot = lightSourceRoot,
                        elementCenterRoot = cardCenterRoot,
                        timeSec = timeSec,
                        cornerRadius = 28.dp
                    )
                    .shadow(
                        elevation = 20.dp,
                        shape = cardShape,
                        ambientColor = themeSpec.accentColor,
                        spotColor = themeSpec.ctaBottomColor
                    )
                    .clip(cardShape)
                    .background(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                themeSpec.surfaceElevatedColor.copy(alpha = if (themeSpec.isDark) 0.94f else 0.96f),
                                themeSpec.surfaceColor.copy(alpha = if (themeSpec.isDark) 0.92f else 0.94f)
                            )
                        )
                    )
                    .border(
                        width = 1.6.dp,
                        brush = Brush.verticalGradient(
                            listOf(
                                themeSpec.ctaBorderTopColor,
                                themeSpec.surfaceBorderColor.copy(alpha = 0.78f),
                                themeSpec.ctaBorderBottomColor
                            )
                        ),
                        shape = cardShape
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                // Header row recalling the translucent themed glass card
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .background(
                                themeSpec.accentColor.copy(alpha = 0.16f),
                                CircleShape
                            )
                            .border(
                                1.dp,
                                themeSpec.surfaceBorderColor.copy(alpha = 0.65f),
                                CircleShape
                            )
                    ) {
                        Icon(
                            imageVector = CelestialIcons.AutoAwesome,
                            contentDescription = null,
                            tint = themeSpec.accentColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.credits_title),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        ),
                        color = themeSpec.onSurfaceColor
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Scrollable credits body
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    CreditInfoSection(
                        icon = CelestialIcons.Code,
                        heading = stringResource(R.string.credits_github_heading),
                        body = stringResource(R.string.credits_github_body),
                        themeSpec = themeSpec,
                        linkUrl = githubUrl,
                        linkTestTag = "credits_github_link",
                        onLinkClick = { openSafeUrl(githubUrl) }
                    )

                    CreditInfoSection(
                        icon = CelestialIcons.Language,
                        heading = stringResource(R.string.credits_loonex_heading),
                        body = stringResource(R.string.credits_loonex_body),
                        themeSpec = themeSpec,
                        linkUrl = loonexUrl,
                        linkTestTag = "credits_loonex_link",
                        onLinkClick = { openSafeUrl(loonexUrl) }
                    )

                    CreditInfoSection(
                        icon = CelestialIcons.OndemandVideo,
                        heading = stringResource(R.string.credits_youtube_heading),
                        body = stringResource(R.string.credits_youtube_body),
                        themeSpec = themeSpec
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Bottom return pill recalling the initial placeholder screen's back action
                val closePillShape = RoundedCornerShape(24.dp)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(closePillShape)
                        .background(
                            brush = Brush.verticalGradient(
                                listOf(
                                    themeSpec.ctaTopColor,
                                    themeSpec.ctaMidColor,
                                    themeSpec.ctaBottomColor
                                )
                            )
                        )
                        .border(
                            width = 1.4.dp,
                            brush = Brush.verticalGradient(
                                listOf(
                                    themeSpec.ctaBorderTopColor,
                                    themeSpec.ctaBorderBottomColor
                                )
                            ),
                            shape = closePillShape
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(color = Color.White),
                            onClick = onDismiss
                        )
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                        .testTag("credits_back_button")
                ) {
                    Icon(
                        imageVector = CelestialIcons.ArrowBack,
                        contentDescription = null,
                        tint = themeSpec.ctaBorderTopColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.credits_close_cta),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp
                        ),
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun CreditInfoSection(
    icon: ImageVector,
    heading: String,
    body: String,
    themeSpec: CelestialThemeSpec,
    linkUrl: String? = null,
    linkTestTag: String? = null,
    onLinkClick: (() -> Unit)? = null
) {
    val blockShape = RoundedCornerShape(18.dp)
    val blockBg = if (themeSpec.isDark) {
        Color.White.copy(alpha = 0.06f)
    } else {
        themeSpec.accentColor.copy(alpha = 0.06f)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(blockShape)
            .background(blockBg)
            .border(
                width = 1.dp,
                color = themeSpec.surfaceBorderColor.copy(alpha = 0.34f),
                shape = blockShape
            )
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = themeSpec.accentColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = heading,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.5.sp
                ),
                color = themeSpec.accentColor
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 13.5.sp,
                lineHeight = 19.sp
            ),
            color = themeSpec.onSurfaceColor.copy(alpha = 0.92f)
        )

        if (linkUrl != null && onLinkClick != null) {
            Spacer(modifier = Modifier.height(10.dp))
            val linkDescription = stringResource(R.string.cd_open_external_link, linkUrl)
            val pillShape = RoundedCornerShape(14.dp)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(pillShape)
                    .background(
                        themeSpec.accentColor.copy(alpha = if (themeSpec.isDark) 0.14f else 0.10f)
                    )
                    .border(
                        width = 1.dp,
                        color = themeSpec.accentColor.copy(alpha = 0.52f),
                        shape = pillShape
                    )
                    .semantics {
                        contentDescription = linkDescription
                        role = Role.Button
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(color = themeSpec.accentColor),
                        onClick = onLinkClick
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .let { base ->
                        if (linkTestTag != null) base.testTag(linkTestTag) else base
                    }
            ) {
                Text(
                    text = linkUrl,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = themeSpec.accentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = CelestialIcons.OpenInNew,
                    contentDescription = null,
                    tint = themeSpec.accentColor,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
