package io.nekohasekai.sfa.compose.screen.setup

import android.Manifest
import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import io.nekohasekai.sfa.BuildConfig
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.theme.LocalAshPalette
import io.nekohasekai.sfa.compose.topbar.LocalScaffoldPadding
import kotlinx.coroutines.delay

/** Плюсы продукта: то, что человек видит на первом экране. */
private val WELCOME_POINTS = listOf(
    "YouTube без рекламы",
    "Блокировка рекламы и трекеров",
    "Не нужно включать и выключать: российские сервисы идут напрямую, мимо VPN",
    "Стабильная работа — и по Wi-Fi, и на мобильном интернете",
    "5 дней сразу + 5 дней за подписку на канал — без карты",
    "Поддержка в Telegram",
)

/**
 * Общий каркас трёх экранов онбординга: логотип всегда на одном уровне
 * сверху, содержимое по центру, три точки-индикатора — в самом низу экрана.
 */
@Composable
internal fun OnboardingScaffold(
    activePage: Int,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalAshPalette.current
    val insets = LocalScaffoldPadding.current
    val isTv = BuildConfig.IS_TV
    val heroSize = if (isTv) 110.dp else 156.dp

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(palette.bgTop, palette.bgMid, palette.bgBottom)),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = if (isTv) 560.dp else 1200.dp)
                .fillMaxSize()
                .padding(top = insets.calculateTopPadding() + if (isTv) 12.dp else 44.dp)
                .padding(horizontal = 24.dp, vertical = if (isTv) 8.dp else 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            OnboardingEmblem(heroSize)
            if (isTv) {
                // На телевизоре (540 dp по высоте при плотности 320) экран
                // оплаты со всеми кнопками не всегда влезает целиком:
                // прокручиваем содержимое, пока оно больше области, и
                // центрируем, пока влезает (как было в 1.18.76–1.18.77).
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    val viewportHeight = maxHeight
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .heightIn(min = viewportHeight),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        content = content,
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    content = content,
                )
            }
            OnboardingDots(activePage)
        }
    }
}

@Composable
private fun OnboardingEmblem(size: Dp) {
    val palette = LocalAshPalette.current
    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        listOf(
                            palette.accent.copy(alpha = 0.28f),
                            palette.accent.copy(alpha = 0.06f),
                            Color.Transparent,
                        ),
                    ),
                    CircleShape,
                ),
        )
        Image(
            painter = painterResource(R.drawable.onboarding_emblem),
            contentDescription = "LinkPath",
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun OnboardingDots(activePage: Int) {
    val palette = LocalAshPalette.current
    Row(
        modifier = Modifier.padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(5) { index ->
            val active = index == activePage
            Box(
                Modifier
                    .size(if (active) 8.dp else 7.dp)
                    .background(if (active) palette.accent else palette.outline, CircleShape),
            )
        }
    }
}

@Composable
fun WelcomeScreen(onNext: () -> Unit, modifier: Modifier = Modifier) {
    val palette = LocalAshPalette.current
    val isTv = BuildConfig.IS_TV

    OnboardingScaffold(activePage = 0, modifier = modifier) {
        Text(
            text = "LinkPath",
            color = palette.textPrimary,
            fontSize = if (isTv) 28.sp else 34.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 2.sp,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "VPN, который просто работает",
            color = palette.textMuted,
            fontSize = if (isTv) 12.sp else 14.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(if (isTv) 10.dp else 16.dp))
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(if (isTv) 6.dp else 9.dp),
        ) {
            WELCOME_POINTS.forEach { point ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            palette.surfaceVariant.copy(alpha = 0.45f),
                            RoundedCornerShape(14.dp),
                        )
                        .border(
                            BorderStroke(1.dp, palette.outlineVariant.copy(alpha = 0.7f)),
                            RoundedCornerShape(14.dp),
                        )
                        .padding(horizontal = if (isTv) 12.dp else 14.dp, vertical = if (isTv) 7.dp else 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Outlined.Check,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(if (isTv) 16.dp else 19.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = point,
                        color = palette.textPrimary,
                        fontSize = if (isTv) 12.sp else 13.5.sp,
                        lineHeight = if (isTv) 16.sp else 18.sp,
                    )
                }
            }
        }
        Spacer(Modifier.height(if (isTv) 10.dp else 16.dp))
        Button(
            onClick = onNext,
            modifier = if (isTv) {
                Modifier.width(420.dp).height(50.dp)
            } else {
                Modifier.fillMaxWidth().height(56.dp)
            },
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.accent,
                contentColor = palette.onAccent,
            ),
        ) {
            Text("Далее", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}

/** Второй экран онбординга: анимированная подсказка про режимы «В России» и «За границей». */
@Composable
fun ModeIntroScreen(onNext: () -> Unit, modifier: Modifier = Modifier) {
    val palette = LocalAshPalette.current
    val isTv = BuildConfig.IS_TV
    var inRussia by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(3000)
            inRussia = !inRussia
        }
    }

    OnboardingScaffold(activePage = 1, modifier = modifier) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = palette.surface.copy(alpha = 0.92f)),
            border = BorderStroke(1.dp, palette.outline.copy(alpha = 0.7f)),
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Outlined.Public,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Режим работы",
                            color = palette.textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        AnimatedContent(
                            targetState = inRussia,
                            transitionSpec = { fadeIn(tween(350)) togetherWith fadeOut(tween(350)) },
                            label = "modeIntroLabel",
                        ) { ru ->
                            Text(
                                text = if (ru) "В России" else "За границей",
                                color = palette.accent,
                                fontSize = 13.sp,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ModePill("В России", active = inRussia, modifier = Modifier.weight(1f))
                    ModePill("За границей", active = !inRussia, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                AnimatedContent(
                    targetState = inRussia,
                    transitionSpec = { fadeIn(tween(350)) togetherWith fadeOut(tween(350)) },
                    label = "modeIntroButton",
                ) { ru ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, palette.outline, RoundedCornerShape(14.dp))
                            .padding(vertical = 11.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Outlined.SwapHoriz,
                            contentDescription = null,
                            tint = palette.textPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (ru) "Переключить на «За границей»" else "Переключить на «В России»",
                            color = palette.textPrimary,
                            fontSize = 14.sp,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(if (isTv) 12.dp else 16.dp))
        Text(
            text = "Если вы находитесь в России, используйте режим «В России»: " +
                "российские сайты будут работать напрямую — VPN не нужно выключать.",
            color = palette.textMuted,
            fontSize = if (isTv) 12.sp else 13.5.sp,
            lineHeight = if (isTv) 16.sp else 19.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(if (isTv) 4.dp else 6.dp))
        Text(
            text = "Если вы за пределами России — включите в настройках режим «За границей».",
            color = palette.textMuted,
            fontSize = if (isTv) 12.sp else 13.5.sp,
            lineHeight = if (isTv) 16.sp else 19.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(if (isTv) 12.dp else 18.dp))
        Button(
            onClick = onNext,
            modifier = if (isTv) {
                Modifier.width(420.dp).height(50.dp)
            } else {
                Modifier.fillMaxWidth().height(56.dp)
            },
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.accent,
                contentColor = palette.onAccent,
            ),
        ) {
            Text("Далее", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}

@Composable
private fun ModePill(title: String, active: Boolean, modifier: Modifier = Modifier) {
    val palette = LocalAshPalette.current
    val bg by animateColorAsState(
        targetValue = if (active) palette.accentContainer.copy(alpha = 0.85f) else palette.surfaceVariant.copy(alpha = 0.4f),
        animationSpec = tween(450),
        label = "modePillBg",
    )
    val fg by animateColorAsState(
        targetValue = if (active) palette.accent else palette.textMuted,
        animationSpec = tween(450),
        label = "modePillFg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (active) palette.accent else palette.outlineVariant,
        animationSpec = tween(450),
        label = "modePillBorder",
    )
    Box(
        modifier = modifier
            .height(44.dp)
            .background(bg, RoundedCornerShape(14.dp))
            .border(if (active) 2.dp else 1.dp, borderColor, RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = title,
            color = fg,
            fontSize = 14.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
        )
    }
}

/** Четвёртый экран онбординга: напоминание, где продлить подписку. */
@Composable
fun RenewalInfoScreen(onNext: () -> Unit, modifier: Modifier = Modifier) {
    val palette = LocalAshPalette.current
    val isTv = BuildConfig.IS_TV

    OnboardingScaffold(activePage = 3, modifier = modifier) {
        Text(
            text = "Продление подписки",
            color = palette.textPrimary,
            fontSize = if (isTv) 22.sp else 26.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(if (isTv) 10.dp else 14.dp))
        Text(
            text = "Вы всегда можете продлить подписку",
            color = palette.textPrimary,
            fontSize = if (isTv) 15.sp else 17.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "В настройках в разделе «Подписка» или в нашем Telegram-боте.",
            color = palette.textMuted,
            fontSize = if (isTv) 12.sp else 14.sp,
            lineHeight = if (isTv) 17.sp else 20.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(if (isTv) 14.dp else 22.dp))
        Button(
            onClick = onNext,
            modifier = if (isTv) {
                Modifier.width(420.dp).height(50.dp)
            } else {
                Modifier.fillMaxWidth().height(56.dp)
            },
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.accent,
                contentColor = palette.onAccent,
            ),
        ) {
            Text("Далее", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}

@Composable
fun PermissionsScreen(onDone: () -> Unit, modifier: Modifier = Modifier) {
    val palette = LocalAshPalette.current
    val request = rememberPermissionRequest(onFinished = onDone)
    val isTv = BuildConfig.IS_TV

    OnboardingScaffold(activePage = 4, modifier = modifier) {
        Text(
            text = "Разрешения",
            color = palette.textPrimary,
            fontSize = if (isTv) 20.sp else 22.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(if (isTv) 8.dp else 10.dp))
        Column(modifier = Modifier.fillMaxWidth()) {
            PermissionRow(icon = Icons.Outlined.Shield, title = "VPN-подключение", isTv = isTv)
            PermissionRow(icon = Icons.Outlined.Notifications, title = "Уведомления", isTv = isTv)
            PermissionRow(icon = Icons.Outlined.Wifi, title = "Локальная сеть", isTv = isTv)
            PermissionRow(icon = Icons.Outlined.Layers, title = "Плитка в шторке", isTv = isTv)
            PermissionRow(icon = Icons.Outlined.BatteryChargingFull, title = "Работа в фоне", isTv = isTv)
        }
        Spacer(Modifier.height(if (isTv) 10.dp else 14.dp))
        Button(
            onClick = request,
            modifier = if (isTv) {
                Modifier.width(420.dp).height(48.dp)
            } else {
                Modifier.fillMaxWidth().height(50.dp)
            },
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.accent,
                contentColor = palette.onAccent,
            ),
        ) {
            Text("Разрешить", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
        Spacer(Modifier.height(6.dp))
        OutlinedButton(
            onClick = onDone,
            modifier = if (isTv) {
                Modifier.width(420.dp).height(44.dp)
            } else {
                Modifier.fillMaxWidth().height(46.dp)
            },
            border = BorderStroke(1.dp, palette.outline),
        ) {
            Text("Пропустить", color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun PermissionRow(icon: ImageVector, title: String, isTv: Boolean = false) {
    val palette = LocalAshPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = if (isTv) 3.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(if (isTv) 18.dp else 20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(title, color = palette.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Напоминание на главном экране, если разрешения так и не выдали. */
@Composable
fun MissingPermissionsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val request = rememberPermissionRequest(
        onFinished = {
            if (!hasMissingPermissions(context)) onDismiss()
        },
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Дайте разрешение приложению") },
        text = {
            Text(
                "Без системных разрешений VPN может отключаться в фоне, " +
                    "а уведомления о сроке не придут.",
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (hasMissingPermissions(context)) request() else onDismiss()
                },
            ) { Text("Разрешить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Пропустить") }
        },
    )
}

fun notificationsGranted(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED

fun localNetworkGranted(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.CINNAMON_BUN ||
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_LOCAL_NETWORK,
        ) == PackageManager.PERMISSION_GRANTED

fun vpnConsentGranted(context: Context): Boolean = VpnService.prepare(context) == null

fun batteryOptimizationIgnored(context: Context): Boolean {
    val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
    return power.isIgnoringBatteryOptimizations(context.packageName)
}

fun hasMissingPermissions(context: Context): Boolean =
    !localNetworkGranted(context) ||
        !vpnConsentGranted(context) ||
        !notificationsGranted(context)

/**
 * По очереди показывает системные диалоги: уведомления → VPN → батарея → плитка.
 * Возвращает лямбду запуска. Отказы не блокируют: идём к следующему шагу.
 */
@Composable
fun rememberPermissionRequest(onFinished: () -> Unit = {}): () -> Unit {
    val context = LocalContext.current
    val finished by rememberUpdatedState(onFinished)
    var step by remember { mutableIntStateOf(0) }

    val notificationsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { step = 2 }
    val localNetworkLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { step = 3 }
    val vpnLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { step = 4 }
    val batteryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { step = 5 }

    LaunchedEffect(step) {
        when (step) {
            1 -> {
                if (!notificationsGranted(context) &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                ) {
                    notificationsLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    step = 2
                }
            }

            2 -> {
                if (!localNetworkGranted(context) &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN
                ) {
                    localNetworkLauncher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
                } else {
                    step = 3
                }
            }

            3 -> {
                val intent = VpnService.prepare(context)
                if (intent != null) vpnLauncher.launch(intent) else step = 4
            }

            4 -> {
                if (!batteryOptimizationIgnored(context)) {
                    runCatching {
                        batteryLauncher.launch(
                            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                        )
                    }.onFailure { step = 5 }
                } else {
                    step = 5
                }
            }

            5 -> {
                requestAddTile(context)
                step = 0
                finished()
            }
        }
    }

    return { if (step == 0) step = 1 }
}

/** Системный диалог «Добавить плитку в шторку?» (Android 13+). */
private fun requestAddTile(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val activity = context as? Activity ?: return
    runCatching {
        val statusBar = activity.getSystemService(android.app.StatusBarManager::class.java)
        val component = ComponentName(activity, io.nekohasekai.sfa.bg.TileService::class.java)
        val icon = android.graphics.drawable.Icon.createWithResource(activity, R.drawable.ic_qs_shield)
        statusBar.requestAddTileService(
            component,
            "LinkPath",
            icon,
            ContextCompat.getMainExecutor(activity),
        ) { _ -> }
    }
}
