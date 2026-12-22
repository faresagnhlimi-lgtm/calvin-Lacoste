package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.ThemeMode
import com.example.ui.components.FloatingMusicNotes
import com.example.ui.components.PlayingPulseRings
import com.example.ui.components.SpotymeAmbientBackdrop
import com.example.ui.theme.IndigoDeep
import com.example.ui.theme.OrchidMagenta
import com.example.ui.theme.VioletBright
import kotlinx.coroutines.delay

/**
 * Full-screen animated intro/splash view displayed when launching Spotyme.
 * Features drifting purple ambient aurora, parallax floating musical notes behind the emblem,
 * the Spotyme wordmark, and the localized tagline ("الاختيار الأفضل" / "The Best Choice").
 */
@Composable
fun SpotymeSplashScreen(
    themeMode: ThemeMode,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    var revealed by remember { mutableStateOf(false) }

    val logoScale by animateFloatAsState(
        targetValue = if (revealed) 1f else 0.62f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "splash_logo_scale"
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "splash_alpha"
    )
    val taglineOffsetY by animateFloatAsState(
        targetValue = if (revealed) 0f else 28f,
        animationSpec = tween(durationMillis = 820, delayMillis = 160, easing = FastOutSlowInEasing),
        label = "splash_tagline_offset"
    )

    LaunchedEffect(Unit) {
        revealed = true
        delay(1600L)
        onFinished()
    }

    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onFinished
            )
            .testTag("spotyme_splash_screen"),
        contentAlignment = Alignment.Center
    ) {
        // Animated deep purple / active theme aurora backdrop
        SpotymeAmbientBackdrop(
            themeMode = themeMode,
            animateOrbs = true,
            intensity = 1.35f
        )

        // Single crisp layer of floating musical notes moving behind Spotyme
        FloatingMusicNotes(
            isActive = true,
            noteCount = 10,
            alphaScale = 0.88f,
            modifier = Modifier.fillMaxSize()
        )

        // Pulsing violet halo behind the logo badge
        PlayingPulseRings(
            isPlaying = true,
            modifier = Modifier.size(280.dp)
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .padding(horizontal = 32.dp)
                .graphicsLayer { alpha = contentAlpha }
        ) {
            // Emblem badge
            Box(
                modifier = Modifier
                    .size(104.dp)
                    .graphicsLayer {
                        scaleX = logoScale
                        scaleY = logoScale
                    }
                    .shadow(
                        elevation = 32.dp,
                        shape = RoundedCornerShape(30.dp),
                        ambientColor = VioletBright.copy(alpha = 0.75f),
                        spotColor = OrchidMagenta.copy(alpha = 0.7f)
                    )
                    .clip(RoundedCornerShape(30.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(IndigoDeep, VioletBright, OrchidMagenta)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = stringResource(R.string.cd_logo),
                    tint = Color.White,
                    modifier = Modifier.size(58.dp)
                )
            }

            Spacer(modifier = Modifier.height(26.dp))

            // Spotyme brand wordmark with luminous gradient fill
            Text(
                text = stringResource(R.string.app_name),
                style = TextStyle(
                    brush = Brush.horizontalGradient(
                        listOf(
                            Color.White,
                            MaterialTheme.colorScheme.primary,
                            OrchidMagenta
                        )
                    ),
                    fontSize = 46.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.2.sp
                ),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Tagline under app name: "الاختيار الأفضل" / "The Best Choice"
            Text(
                text = stringResource(R.string.splash_tagline),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.6.sp
                ),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.9f),
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer {
                    translationY = taglineOffsetY
                }
            )
        }
    }
}
