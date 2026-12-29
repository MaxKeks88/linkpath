package io.nekohasekai.sfa.compose.screen.settings

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.SystemUpdateAlt
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import io.nekohasekai.sfa.ash.AshDevice
import io.nekohasekai.sfa.ash.AshKeyApi
import io.nekohasekai.sfa.ash.AshKeyStore
import io.nekohasekai.sfa.bg.BoxService
import io.nekohasekai.sfa.compose.component.BonusInstructionDialog
import io.nekohasekai.sfa.compose.screen.dashboard.DashboardViewModel
import io.nekohasekai.sfa.compose.screen.home.AshUpdateState
import io.nekohasekai.sfa.compose.screen.key.openSupportBot
import io.nekohasekai.sfa.compose.theme.LocalAshPalette
import io.nekohasekai.sfa.constant.Profiles
import io.nekohasekai.sfa.database.ProfileManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(
    navController: NavController,
    showStatusBar: Boolean = false,
) {
    val context = LocalContext.current
    val update = AshUpdateState.available
    val activity = context as? ComponentActivity
    val dashboard: DashboardViewModel? = activity?.let { viewModel<DashboardViewModel>(it) }
    val scope = rememberCoroutineScope()

    var subscriptionActive by remember {
        mutableStateOf(AshKeyStore.activeExpiresAt() * 1000L > System.currentTimeMillis())
    }
    var daysLeft by remember {
        mutableIntStateOf(daysUntilLocal(AshKeyStore.activeExpiresAt()))
    }
    var bonusAvailable by remember { mutableStateOf(false) }
    var showBonusInstruction by remember { mutableStateOf(false) }
    var savedKey by remember { mutableStateOf<String?>(null) }
    var showAccessKeyDialog by remember { mutableStateOf(false) }
    var keyDevicesCount by remember { mutableIntStateOf(1) }
    var keyMaxDevices by remember { mutableIntStateOf(3) }
    // Подписка, привязанная к устройству (оплата/триал прямо в приложении, без ключа).
    var deviceSubscribed by remember { mutableStateOf(false) }
    var showUnbindConfirm by remember { mutableStateOf(false) }
    var unbindBusy by remember { mutableStateOf(false) }
    var unbindResult by remember { mutableStateOf<String?>(null) }
    var unbindFailed by remember { mutableStateOf(false) }

    fun refreshDeviceState() {
        scope.launch {
            savedKey = AshKeyStore.loadKey()
            val device = AshDevice.id(context)
            val deviceId = AshKeyStore.deviceId()
            val result = withContext(Dispatchers.IO) {
                runCatching { AshKeyApi.deviceInfo(device, deviceId) }.getOrNull()
            }
            when (result) {
                is AshKeyApi.Result.Ok -> {
                    val info = result.info
                    deviceSubscribed = true
                    if (info.key.isNotBlank() && info.key != savedKey) {
                        AshKeyStore.saveKey(info.key)
                        savedKey = info.key
                    }
                    keyDevicesCount = if (info.devicesCount > 0) info.devicesCount else 1
                    keyMaxDevices = if (info.maxDevices > 0) info.maxDevices else 3
                    val activeByExpiry = info.expiresAt * 1000L > System.currentTimeMillis()
                    subscriptionActive = when {
                        info.status.equals("expired", ignoreCase = true) -> false
                        info.status.equals("active", ignoreCase = true) -> info.daysLeft > 0 || activeByExpiry
                        else -> info.daysLeft > 0 && activeByExpiry
                    }
                    daysLeft = if (subscriptionActive) {
                        if (info.daysLeft > 0) info.daysLeft else daysUntilLocal(info.expiresAt)
                    } else {
                        0
                    }
                    bonusAvailable = info.bonusAvailable
                }

                is AshKeyApi.Result.Failure -> {
                    if (result.code == "device_not_found" || result.code == "subscription_revoked") {
                        deviceSubscribed = false
                    }
                    subscriptionActive = AshKeyStore.activeExpiresAt() * 1000L > System.currentTimeMillis()
                    daysLeft = if (subscriptionActive) daysUntilLocal(AshKeyStore.activeExpiresAt()) else 0
                }

                null -> {
                    subscriptionActive = AshKeyStore.activeExpiresAt() * 1000L > System.currentTimeMillis()
                    daysLeft = if (subscriptionActive) daysUntilLocal(AshKeyStore.activeExpiresAt()) else 0
                }
            }
        }
    }

    LaunchedEffect(Unit) { refreshDeviceState() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refreshDeviceState() }

    fun unbindCurrentDevice() {
        if (unbindBusy) return
        val current = savedKey
        showUnbindConfirm = false
        if (current == null && !deviceSubscribed) {
            unbindFailed = true
            unbindResult = "На этом устройстве нет сохранённого ключа."
            return
        }
        unbindBusy = true
        scope.launch {
            val device = AshDevice.id(context)
            val deviceId = AshKeyStore.deviceId()
            val error = withContext(Dispatchers.IO) {
                val result = runCatching {
                    if (current != null) {
                        AshKeyApi.unbind(current, deviceId, device)
                    } else {
                        AshKeyApi.unbindDevice(device, deviceId)
                    }
                }.getOrNull()
                if (result !is AshKeyApi.Result.Ok) {
                    val failure = result as? AshKeyApi.Result.Failure
                    failure?.message
                        ?: "Не удалось отвязать устройство. Проверьте интернет и попробуйте ещё раз."
                } else {
                    runCatching { BoxService.stop() }
                    runCatching { delay(350) }
                    val cleanup = runCatching {
                        val existing = ProfileManager.list().filter {
                            it.name == Profiles.RU || it.name == Profiles.WORLD
                        }
                        if (existing.isNotEmpty()) ProfileManager.delete(existing)
                    }
                    runCatching { AshKeyStore.clear() }
                    if (cleanup.isSuccess) {
                        null
                    } else {
                        "Устройство отвязано, но не удалось удалить профили. Перезапустите приложение."
                    }
                }
            }
            unbindBusy = false
            if (error == null) {
                savedKey = null
                showAccessKeyDialog = false
                deviceSubscribed = false
                subscriptionActive = false
                daysLeft = 0
                bonusAvailable = false
                unbindFailed = false
                unbindResult = "Устройство отвязано. Профили и данные подписки удалены с этого телефона. " +
                    "Чтобы подключиться снова, введите ключ или оформите подписку."
            } else {
                unbindFailed = true
                unbindResult = error
            }
        }
    }

    SettingsPage(
        title = "Настройки",
        navController = navController,
        showStatusBar = showStatusBar,
    ) {
        StatusCard(
            active = subscriptionActive,
            daysLeft = daysLeft,
            keyText = savedKey,
            canUnbind = (savedKey != null || deviceSubscribed) && !unbindBusy,
            unbindBusy = unbindBusy,
            onShowKey = { showAccessKeyDialog = true },
            onUnbind = { showUnbindConfirm = true },
        )

        if (bonusAvailable) {
            GiftCard(
                onClick = { showBonusInstruction = true },
            )
        }

        SettingsCard {
            SettingRow(
                title = "Подписка",
                icon = { Icon(Icons.Outlined.VpnKey, null, tint = AshAccent) },
                shape = SettingsCardShapeTop,
            ) { navController.navigate("settings/subscription") }

            SettingRow(
                title = "Приложение",
                icon = { Icon(Icons.Outlined.Info, null, tint = AshAccent) },
                shape = SettingsCardShapeTop,
            ) { navController.navigate("settings/app") }

            SettingRow(
                title = "Уведомления",
                icon = { Icon(Icons.Outlined.Notifications, null, tint = AshAccent) },
            ) { navController.navigate("settings/notifications") }

            SettingRow(
                title = "Обновления",
                icon = { Icon(Icons.Outlined.SystemUpdateAlt, null, tint = AshAccent) },
                badge = if (update != null) {
                    { Badge(containerColor = AshGold) }
                } else {
                    null
                },
            ) { navController.navigate("settings/updates") }

            SettingRow(
                title = "Темы",
                icon = { Icon(Icons.Outlined.Palette, null, tint = AshAccent) },
            ) { navController.navigate("settings/themes") }

            SettingRow(
                title = "Telegram-канал",
                icon = { Icon(Icons.AutoMirrored.Filled.Send, null, tint = AshAccent) },
                shape = SettingsCardShapeBottom,
            ) {
                runCatching {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/LinkPathNews"))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        if (dashboard != null) {
            ModeSettingsCard(dashboard)
            Spacer(Modifier.height(8.dp))
        }
    }

    if (showUnbindConfirm) {
        AlertDialog(
            onDismissRequest = { showUnbindConfirm = false },
            title = { Text("Отвязать это устройство?") },
            text = {
                Text(
                    "Отвязать это устройство? Подписка останется активной (для ключа — на других " +
                        "устройствах, до 3). На этом телефоне ключ и профили будут удалены, " +
                        "VPN выключится — для подключения снова введите ключ или оформите подписку.",
                )
            },
            confirmButton = {
                TextButton(onClick = { unbindCurrentDevice() }) { Text("Отвязать") }
            },
            dismissButton = {
                TextButton(onClick = { showUnbindConfirm = false }) { Text("Отмена") }
            },
        )
    }

    unbindResult?.let { message ->
        AlertDialog(
            onDismissRequest = { if (unbindFailed) unbindResult = null },
            title = { Text(if (unbindFailed) "Не удалось отвязать" else "Устройство отвязано") },
            text = { Text(message) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val wasOk = !unbindFailed
                        unbindResult = null
                        if (wasOk) (context as? Activity)?.recreate()
                    },
                ) { Text("Понятно") }
            },
        )
    }

    if (showBonusInstruction) {
        BonusInstructionDialog(
            onDismiss = { showBonusInstruction = false },
            onOpenBot = {
                showBonusInstruction = false
                openSupportBot(context, "bonus_${AshDevice.id(context)}")
            },
        )
    }

    val keyForDialog = savedKey
    if (showAccessKeyDialog && keyForDialog != null) {
        AccessKeyDialog(
            key = keyForDialog,
            devicesCount = keyDevicesCount,
            maxDevices = keyMaxDevices,
            onDismiss = { showAccessKeyDialog = false },
        )
    }
}

/** Рамка со статусом подписки устройства: активен / неактивен и остаток дней. */
@Composable
private fun StatusCard(
    active: Boolean,
    daysLeft: Int,
    keyText: String?,
    canUnbind: Boolean,
    unbindBusy: Boolean,
    onShowKey: () -> Unit,
    onUnbind: () -> Unit,
) {
    val palette = LocalAshPalette.current
    SettingsCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (active) Icons.Outlined.CheckCircle else Icons.Outlined.Shield,
                contentDescription = null,
                tint = if (active) palette.glowGreen else palette.textMuted,
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (active) "Статус активен" else "Статус неактивен",
                    color = if (active) palette.glowGreen else palette.textMuted,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                if (active) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Осталось дней: $daysLeft",
                        color = palette.textMuted,
                        fontSize = 13.sp,
                    )
                }
            }
            if (keyText != null) {
                TextButton(
                    onClick = onShowKey,
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.VpnKey,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Ключ",
                        color = palette.accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            if (unbindBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = palette.textMuted,
                )
            } else if (canUnbind) {
                TextButton(
                    onClick = onUnbind,
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.LinkOff,
                        contentDescription = null,
                        tint = palette.error,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Отвязать",
                        color = palette.error,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

/** Остаток до окончания подписки в днях (округление вверх, как на сервере). */
private fun daysUntilLocal(expiresAtSeconds: Long): Int {
    val remaining = expiresAtSeconds * 1000L - System.currentTimeMillis()
    if (remaining <= 0L) return 0
    return ((remaining + 86_399_999L) / 86_400_000L).toInt()
}

/** Мигающая жёлтая рамка «Получить подарок»; скрывается после получения. */
@Composable
private fun GiftCard(onClick: () -> Unit) {
    val brightYellow = Color(0xFFFFD84D)
    val transition = rememberInfiniteTransition(label = "giftBlink")
    val blinkAlpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "giftBlinkAlpha",
    )
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = AshCardColor),
        border = BorderStroke(1.dp, brightYellow.copy(alpha = 0.55f * blinkAlpha)),
        shape = RoundedCornerShape(18.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.CardGiftcard,
                contentDescription = null,
                tint = brightYellow.copy(alpha = blinkAlpha),
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Получить подарок",
                color = brightYellow.copy(alpha = blinkAlpha),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

/** Режим «В России / За границей», перенесённый с главного экрана. */
@Composable
private fun ModeSettingsCard(dashboard: DashboardViewModel) {
    val uiState by dashboard.uiState.collectAsState()
    val selectedIsRu = uiState.selectedProfileName == Profiles.RU
    val ruProfile = uiState.profiles.find { it.name == Profiles.RU }
    val worldProfile = uiState.profiles.find { it.name == Profiles.WORLD }
    val targetProfile = if (selectedIsRu) worldProfile else ruProfile
    val ready = targetProfile != null && !uiState.isLoading

    SettingsCard {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Public,
                    contentDescription = null,
                    tint = AshAccent,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Режим работы",
                        color = AshTitle,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = when {
                            !ready && !uiState.isLoading -> "Режим не выбран"
                            selectedIsRu -> "В России"
                            else -> "За границей"
                        },
                        color = AshAccent,
                        fontSize = 13.sp,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = { targetProfile?.let { dashboard.selectProfile(it.id) } },
                enabled = ready,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.SwapHoriz,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (selectedIsRu) {
                        "Переключить на «За границей»"
                    } else {
                        "Переключить на «В России»"
                    },
                )
            }
        }
    }
}

@Composable
private fun SettingRow(
    title: String,
    icon: @Composable () -> Unit,
    shape: RoundedCornerShape = RoundedCornerShape(0.dp),
    badge: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(title, style = MaterialTheme.typography.bodyLarge) },
        leadingContent = icon,
        trailingContent = badge,
        modifier = Modifier
            .clip(shape)
            .clickable(onClick = onClick),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}
