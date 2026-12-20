package com.kailashkhatiwada.kazo.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.kailashkhatiwada.kazo.model.MusicItem
import com.kailashkhatiwada.kazo.ui.player.KazoCyan
import com.kailashkhatiwada.kazo.ui.player.KazoMagenta
import com.kailashkhatiwada.kazo.ui.player.KazoViolet
import com.kailashkhatiwada.kazo.ui.playlist.rememberPlaylistDominantColor
import com.kailashkhatiwada.kazo.ui.theme.PureBlack
import com.kailashkhatiwada.kazo.ui.theme.Zinc950

/**
 * Kazo disc-player backdrop: a full-screen gradient built from the artwork's
 * dominant colour (falling back to the violet/magenta/cyan signature), the
 * blurred artwork washed over it, two soft colour glows, and a dark vignette
 * at the bottom so the glass controls stay readable on budget phones.
 */
@Composable
internal fun PlayerBlurredBackground(
    currentTrack: MusicItem?,
    isLoading: Boolean
) {
    val dominant = rememberPlaylistDominantColor(
        coverUrl = currentTrack?.thumbnailUrl.orEmpty(),
        fallbackColor = MaterialTheme.colorScheme.primary
    )

    AnimatedVisibility(
        visible = true,
        enter = fadeIn(tween(500)),
        exit = fadeOut(tween(250))
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = currentTrack,
                transitionSpec = {
                    fadeIn(animationSpec = tween(700)) togetherWith fadeOut(animationSpec = tween(700))
                },
                label = "BackgroundTransition"
            ) { track ->
                Box(modifier = Modifier.fillMaxSize()) {
                    // Dominant-colour gradient base.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        lerp(dominant, KazoViolet, 0.35f).copy(alpha = 0.95f),
                                        lerp(dominant, Zinc950, 0.55f),
                                        Zinc950,
                                        PureBlack
                                    )
                                )
                            )
                    )

                    if (track != null) {
                        val isAndroid12 = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S
                        AsyncImage(
                            model = if (isAndroid12) {
                                track.thumbnailUrl
                            } else {
                                coil.request.ImageRequest.Builder(LocalContext.current)
                                    .data(track.thumbnailUrl)
                                    .transformations(
                                        com.kailashkhatiwada.kazo.utils.BlurTransformation(LocalContext.current, radius = 25, sampling = 6f)
                                    )
                                    .build()
                            },
                            contentDescription = null,
                            modifier = Modifier
                                .fillMaxSize()
                                .then(if (isAndroid12) Modifier.blur(radius = 60.dp) else Modifier),
                            contentScale = ContentScale.Crop,
                            alpha = 0.55f
                        )
                    }

                    // Signature glows (radial gradients, no extra blur pass).
                    Box(
                        modifier = Modifier
                            .size(340.dp)
                            .offset(x = (-110).dp, y = (-90).dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(KazoMagenta.copy(alpha = 0.32f), Color.Transparent)
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .size(320.dp)
                            .align(Alignment.BottomEnd)
                            .offset(x = 120.dp, y = 110.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(KazoCyan.copy(alpha = 0.26f), Color.Transparent)
                                )
                            )
                    )

                    // Readability vignette.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.18f),
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.55f)
                                    )
                                )
                            )
                    )
                }
            }

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.4f))
                ) {
                    com.kailashkhatiwada.kazo.ui.components.SkeletonPlayer()
                }
            }
        }
    }
}
