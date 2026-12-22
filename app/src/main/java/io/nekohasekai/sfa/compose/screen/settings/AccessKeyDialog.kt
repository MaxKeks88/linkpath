package io.nekohasekai.sfa.compose.screen.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.nekohasekai.sfa.compose.theme.LocalAshPalette

private fun devicesWord(count: Int): String {
    val mod10 = count % 10
    val mod100 = count % 100
    return when {
        mod10 == 1 && mod100 != 11 -> "устройство"
        mod10 in 2..4 && mod100 !in 12..14 -> "устройства"
        else -> "устройств"
    }
}

/**
 * Диалог «Ваш ключ»: показывает ключ ASH-…, сколько ещё устройств можно
 * подключить, и копирует ключ в буфер обмена.
 */
@Composable
fun AccessKeyDialog(
    key: String,
    devicesCount: Int = 1,
    maxDevices: Int = 3,
    onDismiss: () -> Unit,
) {
    val palette = LocalAshPalette.current
    val context = LocalContext.current
    val total = maxDevices.coerceAtLeast(1)
    val used = devicesCount.coerceIn(0, total)
    val left = (total - used).coerceAtLeast(0)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ваш ключ") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = key,
                    color = palette.accent,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (left > 0) {
                        "Можно подключить ещё $left ${devicesWord(left)}"
                    } else {
                        "Свободных мест для устройств нет ($used из $total)"
                    },
                    color = palette.gold,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Введите этот ключ на других устройствах — один ключ действует до $total устройств, срок и трафик общие.",
                    color = palette.textMuted,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = {
                        val shareText = buildString {
                            append("Ключ LinkPath: ")
                            append(key)
                            append("\n\nВведите его в приложении LinkPath: Настройки → Подписка → «Ввести ключ».")
                            append("\nОдин ключ действует до $total устройств, срок и трафик общие.")
                            append("\nПриложение: https://linkpath.ru/apk/LinkPath-latest.apk")
                        }
                        runCatching {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Ключ LinkPath")
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            val chooser = Intent.createChooser(send, "Поделиться ключом")
                            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(chooser)
                        }
                    },
                ) {
                    Icon(
                        Icons.Default.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Поделиться")
                }
                TextButton(
                    onClick = {
                        runCatching {
                            val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            manager?.setPrimaryClip(ClipData.newPlainText("LinkPath key", key))
                        }
                        Toast.makeText(context, "Ключ скопирован", Toast.LENGTH_SHORT).show()
                    },
                ) { Text("Копировать") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Закрыть") }
        },
    )
}
