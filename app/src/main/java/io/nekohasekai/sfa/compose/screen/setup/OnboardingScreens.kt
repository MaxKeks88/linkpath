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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import io.nekohasekai.sfa.BuildConfig
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.theme.LocalAshPalette
import io.nekohasekai.sfa.compose.topbar.LocalScaffoldPadding

/** Плюсы продукта: то, что человек видит на первом экране. */
private val WELCOME_POINTS = listOf(
    "YouTube без рекламы",
    "Блокировка рекламы и трекеров",
    "Не нужно включать и выключать: российские сервисы идут напрямую, мимо VPN",
    "Стабильная работа — и по Wi-Fi, и на мобильном интернете",
    "5 дней сразу + 5 дней за подписку на канал — без карты",
    "Поддержка в Telegram",
)

@Composable
fun WelcomeScreen(onNext: () -> Unit, modifier: Modifier = Modifier) {
    val palette = LocalAshPalette.current
    val insets = LocalScaffoldPadding.current
    val isTv = BuildConfig.IS_TV
    val emblemSize = if (isTv) 104.dp else 124.dp
    val emblemIcon = if (isTv) 86.dp else 104.dp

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
                .padding(top = insets.calculateTopPadding())
                .padding(horizontal = 24.dp, vertical = if (isTv) 10.dp else 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Spacer(Modifier.height(if (isTv) 6.dp else 24.dp))
                Box(
                    modifier = Modifier
                        .size(emblemSize)
                        .background(palette.accentContainer.copy(alpha = 0.55f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_launcher_foreground),
                        contentDescription = "LinkPath",
                        modifier = Modifier.size(emblemIcon),
                    )
                }
                Spacer(Modifier.height(if (isTv) 10.dp else 18.dp))
                Text(
                    text = "LinkPath",
                    color = palette.textPrimary,
                    fontSize = if (isTv) 26.sp else 30.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.sp,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "VPN, который просто работает",
                    color = palette.textMuted,
                    fontSize = if (isTv) 13.sp else 14.sp,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(if (isTv) 12.dp else 22.dp))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(if (isTv) 6.dp else 10.dp),
                ) {
                    WELCOME_POINTS.forEach { point ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Outlined.Check,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(if (isTv) 16.dp else 18.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = point,
                                color = palette.textPrimary,
                                fontSize = if (isTv) 13.sp else 14.sp,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(if (isTv) 10.dp else 24.dp))
            }

            Button(
                onClick = onNext,
                modifier = if (isTv) {
                    Modifier.width(420.dp).height(50.dp)
                } else {
                    Modifier.fillMaxWidth().height(54.dp)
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
}

@Composable
fun PermissionsScreen(onDone: () -> Unit, modifier: Modifier = Modifier) {
    val palette = LocalAshPalette.current
    val insets = LocalScaffoldPadding.current
    val request = rememberPermissionRequest(onFinished = onDone)
    val isTv = BuildConfig.IS_TV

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
                .verticalScroll(rememberScrollState())
                .padding(top = insets.calculateTopPadding() + if (isTv) 8.dp else 24.dp)
                .padding(horizontal = 24.dp, vertical = if (isTv) 10.dp else 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(if (isTv) 84.dp else 112.dp)
                    .background(palette.accentContainer.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.Shield,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(if (isTv) 44.dp else 54.dp),
                )
            }
            Spacer(Modifier.height(if (isTv) 10.dp else 18.dp))
            Text(
                text = "Разрешения",
                color = palette.textPrimary,
                fontSize = if (isTv) 22.sp else 26.sp,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Приложению нужны разрешения, чтобы работать стабильно. " +
                    "Android спросит их по очереди — это займёт несколько секунд.",
                color = palette.textMuted,
                fontSize = if (isTv) 13.sp else 14.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(if (isTv) 12.dp else 20.dp))
            PermissionRow(
                icon = Icons.Outlined.Shield,
                title = "VPN-подключение",
                text = "системное разрешение на туннель — один раз",
                isTv = isTv,
            )
            PermissionRow(
                icon = Icons.Outlined.Notifications,
                title = "Уведомления",
                text = "статус подключения и напоминание о сроке",
                isTv = isTv,
            )
            PermissionRow(
                icon = Icons.Outlined.Wifi,
                title = "Локальная сеть",
                text = "чтобы VPN работал в Wi-Fi и мобильной сети",
                isTv = isTv,
            )
            PermissionRow(
                icon = Icons.Outlined.Layers,
                title = "Плитка в шторке",
                text = "включение VPN одним касанием",
                isTv = isTv,
            )
            PermissionRow(
                icon = Icons.Outlined.BatteryChargingFull,
                title = "Работа в фоне",
                text = "чтобы система не останавливала VPN",
                isTv = isTv,
            )
            Spacer(Modifier.height(if (isTv) 12.dp else 22.dp))
            Button(
                onClick = request,
                modifier = if (isTv) {
                    Modifier.width(420.dp).height(50.dp)
                } else {
                    Modifier.fillMaxWidth().height(54.dp)
                },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent,
                ),
            ) {
                Text("Разрешить", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onDone,
                modifier = if (isTv) {
                    Modifier.width(420.dp).height(48.dp)
                } else {
                    Modifier.fillMaxWidth().height(52.dp)
                },
                border = BorderStroke(1.dp, palette.outline),
            ) {
                Text("Пропустить", color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Без разрешений приложение может работать нестабильно — " +
                    "их можно выдать позже на главном экране.",
                color = palette.textMuted,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun PermissionRow(icon: ImageVector, title: String, text: String, isTv: Boolean = false) {
    val palette = LocalAshPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = if (isTv) 3.dp else 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(text, color = palette.textMuted, fontSize = 12.sp)
        }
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
        !notificationsGranted(context) ||
        !batteryOptimizationIgnored(context)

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
                    val intent = Intent(
                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:${context.packageName}"),
                    )
                    batteryLauncher.launch(intent)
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
