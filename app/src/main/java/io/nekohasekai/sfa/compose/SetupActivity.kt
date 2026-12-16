package io.nekohasekai.sfa.compose

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.lifecycle.lifecycleScope
import io.nekohasekai.sfa.ash.AshActivation
import io.nekohasekai.sfa.compose.screen.key.KeyOnboardingScreen
import io.nekohasekai.sfa.compose.screen.setup.ModeIntroScreen
import io.nekohasekai.sfa.compose.screen.setup.OnboardingPayScreen
import io.nekohasekai.sfa.compose.screen.setup.PermissionsScreen
import io.nekohasekai.sfa.compose.screen.setup.RenewalInfoScreen
import io.nekohasekai.sfa.compose.screen.setup.WelcomeScreen
import io.nekohasekai.sfa.compose.theme.LocalAshPalette
import io.nekohasekai.sfa.compose.theme.Theme
import io.nekohasekai.sfa.database.ProfileManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Первый запуск: приветствие → режимы работы → тарифы и оплата (или пробный
 * период) → где продлить → системные разрешения → главный экран. Если
 * подписка устройства уже есть, она восстанавливается в фоне, а при наличии
 * профилей приложение сразу открывает главный экран.
 */
class SetupActivity : ComponentActivity() {

    private enum class SetupStage { Loading, Welcome, Modes, Subscribe, Key, Renewal, Permissions }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            val existing = withContext(Dispatchers.IO) { ProfileManager.list() }
            if (existing.isNotEmpty()) {
                openMain()
                return@launch
            }
            setContent {
                Theme {
                    var stage by remember { mutableStateOf(SetupStage.Loading) }

                    LaunchedEffect(Unit) {
                        // Первый экран показываем сразу; восстановление подписки
                        // устройства (это сеть) идёт в фоне и не задерживает старт.
                        stage = SetupStage.Welcome
                        launch(Dispatchers.IO) {
                            runCatching { AshActivation.restoreDevice(this@SetupActivity) }
                        }
                    }

                    AnimatedContent(
                        targetState = stage,
                        transitionSpec = {
                            slideInHorizontally(animationSpec = tween(280)) { it / 3 } togetherWith
                                slideOutHorizontally(animationSpec = tween(280)) { -it / 3 }
                        },
                        label = "setup",
                        modifier = Modifier.fillMaxSize(),
                    ) { current ->
                        when (current) {
                            SetupStage.Loading -> LoadingScreen()

                            SetupStage.Welcome -> WelcomeScreen(
                                onNext = { stage = SetupStage.Modes },
                            )

                            SetupStage.Modes -> ModeIntroScreen(
                                onNext = { stage = SetupStage.Subscribe },
                            )

                            SetupStage.Subscribe -> OnboardingPayScreen(
                                onDone = { stage = SetupStage.Renewal },
                                onEnterKey = { stage = SetupStage.Key },
                            )

                            SetupStage.Key -> KeyOnboardingScreen(
                                onActivated = { stage = SetupStage.Renewal },
                                showTrial = false,
                                onBack = { stage = SetupStage.Subscribe },
                            )

                            SetupStage.Renewal -> RenewalInfoScreen(
                                onNext = { stage = SetupStage.Permissions },
                            )

                            SetupStage.Permissions -> PermissionsScreen(
                                onDone = { openMain() },
                            )
                        }
                    }
                }
            }
        }
    }

    private fun openMain() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}

@Composable
private fun LoadingScreen() {
    val palette = LocalAshPalette.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(palette.bgTop, palette.bgMid, palette.bgBottom)),
            ),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(color = palette.accent)
    }
}
