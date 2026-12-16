package io.nekohasekai.sfa.compose.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.nekohasekai.sfa.R
import kotlin.math.sin
import kotlin.random.Random

/**
 * Сезонное украшение главного экрана: очень плавный белый падающий снег.
 * Отключается флагом [NEW_YEAR_DECOR_ENABLED] = false (после Нового года).
 */
const val NEW_YEAR_DECOR_ENABLED = true

private data class Snowflake(
    val x: Float,
    val startY: Float,
    /** Скорость падения в долях высоты экрана за секунду. */
    val speed: Float,
    /** Радиус в dp. */
    val radiusDp: Float,
    /** Амплитуда плавного покачивания в долях ширины экрана. */
    val drift: Float,
    val swaySpeed: Float,
    val phase: Float,
    val alpha: Float,
)

@Composable
fun SnowfallOverlay(modifier: Modifier = Modifier) {
    val flakes = remember {
        val random = Random(20261216)
        List(75) {
            Snowflake(
                x = random.nextFloat(),
                startY = random.nextFloat(),
                speed = 0.016f + random.nextFloat() * 0.022f,
                radiusDp = 1.2f + random.nextFloat() * 2.1f,
                drift = 0.006f + random.nextFloat() * 0.018f,
                swaySpeed = 0.35f + random.nextFloat() * 0.45f,
                phase = random.nextFloat() * 6.28f,
                alpha = 0.38f + random.nextFloat() * 0.52f,
            )
        }
    }

    var elapsedSeconds by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var lastFrame = 0L
        while (true) {
            withFrameNanos { frameTime ->
                if (lastFrame != 0L) {
                    val dt = ((frameTime - lastFrame) / 1_000_000_000f)
                        .coerceIn(0f, 0.05f)
                    elapsedSeconds += dt
                }
                lastFrame = frameTime
            }
        }
    }

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val pad = 16.dp.toPx()
        val snowColor = Color.White
        flakes.forEach { flake ->
            // Плавное бесконечное падение: позиция зависит только от времени.
            val y = ((flake.speed * elapsedSeconds + flake.startY) % 1f) * (height + pad * 2f) - pad
            val sway = sin(elapsedSeconds * flake.swaySpeed + flake.phase) * flake.drift * width
            val rawX = flake.x * width + sway
            val x = ((rawX % width) + width) % width
            drawCircle(
                color = snowColor.copy(alpha = flake.alpha),
                radius = flake.radiusDp.dp.toPx(),
                center = Offset(x, y),
            )
        }
    }
}

/**
 * Три растровых украшения из образца (шапка, ёлка, лежачий снег на кнопке),
 * расставленные по координатам образца относительно размеров экрана.
 */
@Composable
fun NewYearDecorationsOverlay(
    screenWidth: Dp,
    screenHeight: Dp,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        // Шапка поверх кнопки питания: образец 668×559, x=33.9%, y=28.2%.
        Image(
            painter = painterResource(R.drawable.newyear_hat),
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = screenWidth * 0.3394f, y = screenHeight * 0.2821f)
                .size(
                    width = screenWidth * 0.4855f,
                    height = screenWidth * 0.4855f * (559f / 668f),
                ),
        )
        // Ёлка в правом нижнем углу: образец 355×501, справа 4.5%, снизу 13.5%.
        Image(
            painter = painterResource(R.drawable.newyear_tree),
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(
                    x = screenWidth * -0.0451f,
                    y = screenHeight * -0.1346f,
                )
                .size(
                    width = screenWidth * 0.2580f,
                    height = screenWidth * 0.2580f * (501f / 355f),
                ),
        )
        // Лежачий снег на верхней кромке кнопки «Сообщить о проблеме»:
        // образец 1138×81, слева 8.6%, снизу 7.3%, ширина 82.7% экрана.
        Image(
            painter = painterResource(R.drawable.newyear_snow),
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .offset(
                    x = screenWidth * 0.0858f,
                    y = screenHeight * -0.0730f,
                )
                .size(
                    width = screenWidth * 0.8270f,
                    height = screenWidth * 0.8270f * (81f / 1138f),
                ),
        )
    }
}
