package io.nekohasekai.sfa.compose.screen.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.VpnKey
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import io.nekohasekai.sfa.ash.AshDevice
import io.nekohasekai.sfa.ash.AshKeyApi
import io.nekohasekai.sfa.ash.AshKeyStore
import io.nekohasekai.sfa.compose.screen.setup.SubscriptionPayScreen
import io.nekohasekai.sfa.compose.theme.LocalAshPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Раздел настроек «Подписка»: кнопка «Ввести ключ» (QR / буфер / вручную,
 * статус, срок, трафик, «Обновить статус», «Отвязать»), при наличии оплат —
 * кнопка «Чек об оплате» со списком всех чеков устройства, затем тарифы
 * 1/3/6/12 мес с кнопкой «Оплатить».
 */
@Composable
fun SubscriptionSettingsScreen(navController: NavController) {
    val palette = LocalAshPalette.current
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    var receipts by remember { mutableStateOf<List<AshKeyApi.ReceiptInfo>>(emptyList()) }
    var showReceipts by remember { mutableStateOf(false) }
    var accessKey by remember { mutableStateOf<String?>(null) }
    var showAccessKey by remember { mutableStateOf(false) }
    var keyDevicesCount by remember { mutableIntStateOf(1) }
    var keyMaxDevices by remember { mutableIntStateOf(3) }

    LaunchedEffect(Unit) {
        val device = AshDevice.id(context)
        val deviceId = AshKeyStore.deviceId()
        val info = withContext(Dispatchers.IO) {
            runCatching { AshKeyApi.deviceInfo(device, deviceId) }.getOrNull()
        }
        val serverKey = (info as? AshKeyApi.Result.Ok)?.info?.key.orEmpty()
        if (info is AshKeyApi.Result.Ok) {
            keyDevicesCount = if (info.info.devicesCount > 0) info.info.devicesCount else 1
            keyMaxDevices = if (info.info.maxDevices > 0) info.info.maxDevices else 3
        }
        if (serverKey.isNotBlank()) {
            AshKeyStore.saveKey(serverKey)
            accessKey = serverKey
        } else {
            accessKey = AshKeyStore.loadKey()
        }
        receipts = withContext(Dispatchers.IO) {
            runCatching { AshKeyApi.paymentReceipts(device) }.getOrDefault(emptyList())
        }
    }

    SettingsPage(title = "Подписка", navController = navController) {
        Button(
            onClick = { navController.navigate("settings/key") },
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.accent,
                contentColor = palette.onAccent,
            ),
        ) {
            Icon(
                Icons.Outlined.VpnKey,
                contentDescription = null,
                tint = palette.onAccent,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Ввести ключ",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
            )
        }

        if (accessKey != null) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { showAccessKey = true },
                modifier = Modifier.fillMaxWidth().height(44.dp),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.7f)),
            ) {
                Icon(
                    Icons.Outlined.VpnKey,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Посмотреть ключ",
                    color = palette.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                )
            }
        }

        if (receipts.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { showReceipts = true },
                modifier = Modifier.fillMaxWidth().height(44.dp),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.7f)),
            ) {
                Text(
                    text = "🧾 Чек об оплате",
                    color = palette.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        SubscriptionPayScreen(
            onPaid = { navController.popBackStack("settings", false) },
            embedded = true,
            compact = true,
        )

        Spacer(Modifier.height(8.dp))
    }

    if (showReceipts) {
        AlertDialog(
            onDismissRequest = { showReceipts = false },
            title = { Text("Чеки об оплате") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    receipts.forEach { receipt ->
                        OutlinedButton(
                            onClick = {
                                showReceipts = false
                                runCatching { uriHandler.openUri(receipt.receiptUrl) }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, palette.outline),
                        ) {
                            val date = if (receipt.paidAt > 0L) {
                                SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
                                    .format(Date(receipt.paidAt * 1000))
                            } else {
                                "чек"
                            }
                            val tariff = if (receipt.months > 0) " · ${receipt.months} мес" else ""
                            Text(
                                text = "$date — ${receipt.amount} ₽$tariff",
                                color = palette.textPrimary,
                                fontSize = 13.5.sp,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showReceipts = false }) { Text("Закрыть") }
            },
        )
    }

    val keyForDialog = accessKey
    if (showAccessKey && keyForDialog != null) {
        AccessKeyDialog(
            key = keyForDialog,
            devicesCount = keyDevicesCount,
            maxDevices = keyMaxDevices,
            onDismiss = { showAccessKey = false },
        )
    }
}
