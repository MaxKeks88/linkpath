package io.nekohasekai.sfa.compose.screen.setup

import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Alignment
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
import io.nekohasekai.sfa.ash.AshKeyStore
import io.nekohasekai.sfa.compose.theme.LocalAshPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Третий экран онбординга: тарифы и оплата прямо в окне (как в настройках)
 * плюс жёлтая кнопка пробного периода под ними.
 */
@Composable
fun OnboardingPayScreen(
    onDone: () -> Unit,
    onEnterKey: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAshPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isTv = BuildConfig.IS_TV

    var trialDays by remember { mutableStateOf(0) }
    var trialBusy by remember { mutableStateOf(false) }
    var trialError by remember { mutableStateOf("") }
    var hasSubscription by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val config = runCatching { withContext(Dispatchers.IO) { AshKeyApi.trialConfig() } }.getOrNull()
        if (config?.enabled == true) trialDays = config.days.coerceAtLeast(1)
        val device = runCatching {
            withContext(Dispatchers.IO) {
                AshKeyApi.deviceInfo(AshDevice.id(context), AshKeyStore.deviceId())
            }
        }.getOrNull()
        hasSubscription = device is AshKeyApi.Result.Ok && device.info.daysLeft > 0
    }

    fun startTrial() {
        if (trialBusy) return
        trialBusy = true
        trialError = ""
        scope.launch {
            val outcome = runCatching {
                withContext(Dispatchers.IO) { AshActivation.startTrial(context) }
            }.getOrNull() ?: AshActivation.Outcome.Failed("Не удалось выдать пробный период. Попробуйте ещё раз.")
            trialBusy = false
            when (outcome) {
                is AshActivation.Outcome.Success -> onDone()
                is AshActivation.Outcome.Failed -> {
                    if (outcome.code == "trial_used" || hasSubscription) onDone()
                    else trialError = outcome.message
                }
            }
        }
    }

    OnboardingScaffold(activePage = 2, modifier = modifier) {
        SubscriptionPayScreen(
            onPaid = onDone,
            embedded = true,
            onboarding = true,
            onEnterKey = onEnterKey,
            trialButton = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Button(
                        onClick = { startTrial() },
                        enabled = !trialBusy,
                        modifier = Modifier.fillMaxWidth().height(if (isTv) 44.dp else 48.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.gold,
                            contentColor = palette.onGold,
                        ),
                    ) {
                        if (trialBusy) {
                            CircularProgressIndicator(
                                color = palette.onGold,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            text = when {
                                trialBusy -> "Активируем…"
                                trialDays > 0 -> "Попробовать бесплатно $trialDays дней"
                                else -> "Попробовать бесплатно"
                            },
                            fontWeight = FontWeight.Bold,
                            fontSize = if (isTv) 13.sp else 14.sp,
                        )
                    }
                    if (trialError.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = trialError,
                            color = palette.error,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            },
        )
    }
}
