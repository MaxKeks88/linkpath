package io.nekohasekai.sfa.compose.screen.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import io.nekohasekai.sfa.compose.screen.setup.SubscriptionPayScreen
import io.nekohasekai.sfa.compose.theme.LocalAshPalette

/**
 * Раздел настроек «Подписка»: кнопка «Ввести ключ» (QR / буфер / вручную,
 * статус, срок, трафик, «Обновить статус», «Отвязать») и сразу под ней —
 * тарифы 1/3/6/12 мес с кнопкой «Оплатить».
 */
@Composable
fun SubscriptionSettingsScreen(navController: NavController) {
    val palette = LocalAshPalette.current
    SettingsPage(title = "Подписка", navController = navController) {
        Button(
            onClick = { navController.navigate("settings/key") },
            modifier = Modifier.fillMaxWidth().height(52.dp),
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

        Spacer(Modifier.height(16.dp))

        SubscriptionPayScreen(
            onPaid = { navController.popBackStack("settings", false) },
            embedded = true,
        )

        Spacer(Modifier.height(16.dp))
    }
}
