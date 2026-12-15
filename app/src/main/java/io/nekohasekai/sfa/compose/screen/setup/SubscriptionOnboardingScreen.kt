package io.nekohasekai.sfa.compose.screen.setup

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.nekohasekai.sfa.BuildConfig
import io.nekohasekai.sfa.ash.AshActivation
import io.nekohasekai.sfa.ash.AshDevice
import io.nekohasekai.sfa.ash.AshKeyApi
import io.nekohasekai.sfa.compose.theme.LocalAshPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Второй экран онбординга «Подписка»: три одинаковые кнопки —
 * «Попробовать бесплатно», «Купить подписку» (оплата в приложении) и
 * «Ввести ключ».
 */
@Composable
fun SubscriptionOnboardingScreen(
    onTrialDone: () -> Unit,
    onBuy: () -> Unit,
    onEnterKey: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAshPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isTv = BuildConfig.IS_TV

    var trialDays by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var hasSubscription by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val config = runCatching { withContext(Dispatchers.IO) { AshKeyApi.trialConfig() } }.getOrNull()
        if (config?.enabled == true) trialDays = config.days.coerceAtLeast(1)
        val device = runCatching {
            withContext(Dispatchers.IO) { AshKeyApi.deviceInfo(AshDevice.id(context)) }
        }.getOrNull()
        hasSubscription = device is AshKeyApi.Result.Ok && device.info.daysLeft > 0
    }

    fun startTrial() {
        if (busy) return
        busy = true
        error = ""
        scope.launch {
            val outcome = runCatching {
                withContext(Dispatchers.IO) { AshActivation.startTrial(context) }
            }.getOrNull() ?: AshActivation.Outcome.Failed("Не удалось выдать пробный период. Попробуйте ещё раз.")
            busy = false
            when (outcome) {
                is AshActivation.Outcome.Success -> onTrialDone()
                is AshActivation.Outcome.Failed -> {
                    if (outcome.code == "trial_used" || hasSubscription) onTrialDone()
                    else error = outcome.message
                }
            }
        }
    }

    OnboardingScaffold(activePage = 1, modifier = modifier) {
        Text(
            text = "Подписка",
            color = palette.textPrimary,
            fontSize = if (isTv) 22.sp else 26.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.sp,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Выберите, как начать: бесплатно, оплатить в приложении или ввести ключ",
            color = palette.textMuted,
            fontSize = if (isTv) 12.sp else 13.5.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(if (isTv) 16.dp else 24.dp))

        Button(
            onClick = { startTrial() },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.accent,
                contentColor = palette.onAccent,
            ),
        ) {
            if (busy) {
                CircularProgressIndicator(
                    color = palette.onAccent,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(10.dp))
            }
            Text(
                text = when {
                    busy -> "Активируем…"
                    trialDays > 0 -> "Попробовать бесплатно $trialDays дней"
                    else -> "Попробовать бесплатно"
                },
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
            )
        }
        Spacer(Modifier.height(12.dp))

        Button(
            onClick = onBuy,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.accent,
                contentColor = palette.onAccent,
            ),
        ) {
            Text(
                text = "Купить подписку",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
            )
        }
        Spacer(Modifier.height(12.dp))

        Button(
            onClick = onEnterKey,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.accent,
                contentColor = palette.onAccent,
            ),
        ) {
            Text(
                text = "Ввести ключ",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
            )
        }

        if (error.isNotBlank()) {
            Spacer(Modifier.height(14.dp))
            Text(
                text = error,
                color = palette.error,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}
