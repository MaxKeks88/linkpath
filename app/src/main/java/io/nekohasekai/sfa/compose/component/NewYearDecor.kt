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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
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
private const val HAT_WIDTH_TO_EMBLEM = 0.5921f
private const val HAT_X_TO_EMBLEM = 0.3041f
private const val HAT_Y_TO_EMBLEM = 0.10f

@Composable
fun NewYearDecorationsOverlay(
    screenWidth: Dp,
    screenHeight: Dp,
    modifier: Modifier = Modifier,
    emblemSize: Dp = 0.dp,
    emblemBounds: Rect? = null,
    tickerBounds: Rect? = null,
    reportButtonBounds: Rect? = null,
) {
    var overlayOrigin by remember { mutableStateOf(Offset.Zero) }
    val density = LocalDensity.current

    // На телефоне (портрет) размеры украшений привязаны к ширине экрана,
    // как в образце. На Android TV (ландшафт) ширина почти в два раза
    // больше высоты, поэтому там украшения привязаны к размеру кнопки
    // питания, иначе шапка и ёлка закрывали бы весь экран.
    val landscape = screenWidth > screenHeight
    val emblem = if (emblemSize > 0.dp) {
        emblemSize
    } else {
        minOf(screenWidth * 0.34f, 380.dp, screenHeight * 0.55f).coerceAtLeast(220.dp)
    }

    // Шапка привязана к реальным границам кнопки питания, измеренным в
    // HomeScreen: при появлении плашек обновления/подписки и на разных
    // экранах кнопка сдвигается, а шапка остаётся на ней. Пропорции взяты
    // из исходного образца (эмблема 82% ширины экрана).
    val hatAnchor = emblemBounds?.takeIf { it.width > 0f && it.height > 0f }
    val hatWidth: Dp
    val hatHeight: Dp
    val hatX: Dp
    val hatY: Dp
    if (hatAnchor != null) {
        val left = hatAnchor.left - overlayOrigin.x
        val top = hatAnchor.top - overlayOrigin.y
        val widthPx = hatAnchor.width * HAT_WIDTH_TO_EMBLEM
        val heightPx = widthPx * (559f / 668f)
        hatWidth = with(density) { widthPx.toDp() }
        hatHeight = with(density) { heightPx.toDp() }
        hatX = with(density) { (left + hatAnchor.width * HAT_X_TO_EMBLEM).toDp() }
        hatY = with(density) { (top + hatAnchor.height * HAT_Y_TO_EMBLEM).toDp() }
    } else {
        val fallbackWidth = if (landscape) emblem * 0.59f else screenWidth * 0.4855f
        hatWidth = fallbackWidth
        hatHeight = fallbackWidth * (559f / 668f)
        hatX = if (landscape) {
            screenWidth * 0.5f + emblem * 0.10f - fallbackWidth * 0.5f
        } else {
            screenWidth * 0.3394f
        }
        hatY = if (landscape) {
            screenHeight * 0.38f - emblem * 0.18f - hatHeight * 0.5f
        } else {
            screenHeight * 0.2821f
        }
    }

    val treeWidth = if (landscape) emblem * 0.315f else screenWidth * 0.2580f
    val treeHeight = treeWidth * (501f / 355f)

    // Ёлка привязана к полю бегущей строки: нижние веточки лишь слегка
    // прикрывают её верхнюю часть (на 25% высоты строки), справа — тот же
    // отступ, что в образце (4.51% ширины строки; на ТВ — пропорционально
    // кнопке питания). Если границы ещё не измерены, остаётся прежняя
    // раскладка по процентам экрана.
    val tickerAnchor = tickerBounds?.takeIf { it.width > 0f && it.height > 0f }
    val treeX: Dp
    val treeY: Dp
    if (tickerAnchor != null) {
        val tickerWidth = with(density) { tickerAnchor.width.toDp() }
        val tickerHeight = with(density) { tickerAnchor.height.toDp() }
        val tickerRight = with(density) { (tickerAnchor.right - overlayOrigin.x).toDp() }
        val tickerTop = with(density) { (tickerAnchor.top - overlayOrigin.y).toDp() }
        treeX = if (landscape) {
            tickerRight - emblem * 0.054f - treeWidth
        } else {
            tickerRight - tickerWidth * 0.0451f - treeWidth
        }
        treeY = tickerTop + tickerHeight * 0.25f - treeHeight
    } else {
        treeX = if (landscape) {
            screenWidth - emblem * 0.054f - treeWidth
        } else {
            screenWidth - screenWidth * 0.0451f - treeWidth
        }
        treeY = screenHeight - screenHeight * 0.1346f - treeHeight
    }

    // Лежачий снег на верхней кромке кнопки «Сообщить о проблеме»: привязан
    // к измеренным границам кнопки. Ширина — 93% кнопки (в образце 82.7%
    // экрана при кнопке с отступами 22 dp), по центру кнопки; сугроб слегка
    // прикрывает верхнюю часть кнопки (42% высоты выше кромки).
    val reportAnchor = reportButtonBounds?.takeIf { it.width > 0f && it.height > 0f }
    val snowWidth: Dp
    val snowHeight: Dp
    val snowX: Dp
    val snowY: Dp
    if (reportAnchor != null) {
        val buttonWidth = with(density) { reportAnchor.width.toDp() }
        val buttonLeft = with(density) { (reportAnchor.left - overlayOrigin.x).toDp() }
        val buttonTop = with(density) { (reportAnchor.top - overlayOrigin.y).toDp() }
        snowWidth = buttonWidth * 0.93f
        snowHeight = snowWidth * (81f / 1138f)
        snowX = buttonLeft + (buttonWidth - snowWidth) / 2f
        snowY = buttonTop - snowHeight * 0.42f
    } else {
        snowWidth = screenWidth * 0.8270f
        snowHeight = snowWidth * (81f / 1138f)
        snowX = screenWidth * 0.0858f
        snowY = screenHeight - screenHeight * 0.0730f - snowHeight
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { overlayOrigin = it.positionInRoot() },
    ) {
        // Шапка поверх кнопки питания: образец 668×559, x=33.9%, y=28.2%.
        Image(
            painter = painterResource(R.drawable.newyear_hat),
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = hatX, y = hatY)
                .size(width = hatWidth, height = hatHeight),
        )
        // Ёлка на поле бегущей строки справа: образец 355×501.
        Image(
            painter = painterResource(R.drawable.newyear_tree),
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = treeX, y = treeY)
                .size(width = treeWidth, height = treeHeight),
        )
        // Сугроб на верхней кромке кнопки «Сообщить о проблеме».
        Image(
            painter = painterResource(R.drawable.newyear_snow),
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = snowX, y = snowY)
                .size(width = snowWidth, height = snowHeight),
        )
    }
}
