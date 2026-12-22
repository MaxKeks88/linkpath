package io.nekohasekai.sfa.compose.component

import android.graphics.Outline
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.view.ViewOutlineProvider
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.theme.LocalAshPalette

/**
 * Одноразовое окно после обновления: анимация-инструкция, как посмотреть
 * ключ и подключить ещё два устройства.
 */
@Composable
fun KeyGuideDialog(onDismiss: () -> Unit) {
    val palette = LocalAshPalette.current
    val cardShape = RoundedCornerShape(28.dp)
    val videoShape = RoundedCornerShape(22.dp)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(
                        elevation = 22.dp,
                        shape = cardShape,
                        ambientColor = Color(0xCC000000),
                        spotColor = Color(0xCC000000),
                    )
                    .clip(cardShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF14362F), Color(0xFF0B221D)),
                        ),
                    )
                    .border(
                        width = 2.dp,
                        brush = Brush.linearGradient(
                            listOf(
                                Color(0xFF9AF2E2),
                                Color(0xFF3A7A6B),
                                Color(0xFF1B443B),
                                Color(0xFF071613),
                            ),
                        ),
                        shape = cardShape,
                    ),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(3f / 4f)
                            .padding(6.dp)
                            .clip(videoShape)
                            .background(Color(0xFF071613)),
                    ) {
                        GuideVideo(Modifier.fillMaxSize())
                    }
                    Text(
                        text = "Теперь вы можете подключать до 3 устройств по одной подписке.",
                        color = palette.textPrimary,
                        fontSize = 17.sp,
                        lineHeight = 23.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                    )
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 20.dp)
                            .height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent,
                        ),
                    ) {
                        Text("Отлично", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                }
                // Внутренний блик сверху и тень снизу — лёгкий 3D-эффект рамки.
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(cardShape)
                        .border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.18f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.28f),
                                ),
                            ),
                            shape = cardShape,
                        ),
                )
            }
        }
    }
}

@Composable
private fun GuideVideo(modifier: Modifier = Modifier) {
    val playerRef = remember { mutableStateOf<MediaPlayer?>(null) }
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            val radiusPx = 22f * ctx.resources.displayMetrics.density
            TextureView(ctx).apply {
                clipToOutline = true
                outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(view: View, outline: Outline) {
                        outline.setRoundRect(0, 0, view.width, view.height, radiusPx)
                    }
                }
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(
                        surfaceTexture: SurfaceTexture,
                        width: Int,
                        height: Int,
                    ) {
                        runCatching {
                            playerRef.value?.release()
                            val player = MediaPlayer()
                            ctx.resources.openRawResourceFd(R.raw.update_key_guide).use { afd ->
                                player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                            }
                            player.setSurface(Surface(surfaceTexture))
                            player.isLooping = true
                            player.setVolume(0f, 0f)
                            player.setOnPreparedListener { it.start() }
                            player.prepareAsync()
                            playerRef.value = player
                        }
                    }

                    override fun onSurfaceTextureSizeChanged(
                        surfaceTexture: SurfaceTexture,
                        width: Int,
                        height: Int,
                    ) = Unit

                    override fun onSurfaceTextureDestroyed(surfaceTexture: SurfaceTexture): Boolean {
                        runCatching { playerRef.value?.release() }
                        playerRef.value = null
                        return true
                    }

                    override fun onSurfaceTextureUpdated(surfaceTexture: SurfaceTexture) = Unit
                }
            }
        },
        onRelease = {
            runCatching { playerRef.value?.release() }
            playerRef.value = null
        },
    )
}
