package io.nekohasekai.sfa.compose.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.nekohasekai.sfa.compose.theme.LocalAshPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Праздничное окно после первой оплаты или ввода ключа на новом устройстве:
 * поздравление с +5 днями и фейерверк вокруг карточки.
 */
@Composable
fun BonusCongratsDialog(
    paidDays: Int,
    bonusDays: Int,
    onDismiss: () -> Unit,
    onGetMore: () -> Unit,
) {
    val palette = LocalAshPalette.current
    val transition = rememberInfiniteTransition(label = "bonusFireworks")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "bonusFireworksProgress",
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x99000000)),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val centers = listOf(
                    Offset(size.width * 0.14f, size.height * 0.20f),
                    Offset(size.width * 0.86f, size.height * 0.24f),
                    Offset(size.width * 0.10f, size.height * 0.72f),
                    Offset(size.width * 0.90f, size.height * 0.72f),
                    Offset(size.width * 0.50f, size.height * 0.08f),
                    Offset(size.width * 0.50f, size.height * 0.92f),
                )
                val colors = listOf(palette.gold, palette.accent, palette.cyan, palette.error)
                val maxRadius = size.minDimension * 0.15f
                centers.forEachIndexed { index, center ->
                    val local = (progress + index * 0.17f) % 1f
                    val fade = (1f - local).coerceIn(0f, 1f)
                    val radius = maxRadius * (0.25f + local * 0.85f)
                    val color = colors[index % colors.size]
                    drawCircle(
                        color = color.copy(alpha = fade * 0.35f),
                        radius = radius * 0.18f,
                        center = center,
                    )
                    val particles = 14
                    for (particle in 0 until particles) {
                        val angle = (particle.toDouble() / particles) * 2.0 * PI + index * 0.4
                        val x = center.x + (cos(angle) * radius).toFloat()
                        val y = center.y + (sin(angle) * radius).toFloat() + local * local * 28f
                        drawCircle(
                            color = color.copy(alpha = fade),
                            radius = (1f - local * 0.5f) * 4.4f,
                            center = Offset(x, y),
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Card(
                    modifier = Modifier
                        .widthIn(max = 420.dp)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = palette.surface.copy(alpha = 0.98f),
                    ),
                    border = BorderStroke(1.5.dp, palette.gold.copy(alpha = 0.85f)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "🎉 Поздравляем! 🎉",
                            color = palette.gold,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Black,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Вы получили дополнительно $bonusDays дней бесплатно!",
                            color = palette.textPrimary,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Ваша подписка на $paidDays дней активна. " +
                                "Приятного пользования LinkPath!",
                            color = palette.textMuted,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(18.dp))
                        Button(
                            onClick = onGetMore,
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.onAccent,
                            ),
                        ) {
                            Text(
                                text = "Получить ещё $bonusDays бесплатных дней",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier.fillMaxWidth().height(46.dp),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, palette.gold.copy(alpha = 0.7f)),
                        ) {
                            Text(
                                text = "Отлично",
                                color = palette.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}
