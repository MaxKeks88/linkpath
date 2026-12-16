package io.nekohasekai.sfa.compose.component

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable

/**
 * Короткая инструкция перед переходом в Telegram-бот за бонусом +5 дней:
 * подписка на канал и проверка подписки в боте.
 */
@Composable
fun BonusInstructionDialog(
    onDismiss: () -> Unit,
    onOpenBot: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ещё 5 дней бесплатно") },
        text = {
            Text(
                "Откройте Telegram-бота → «📣 Перейти на канал» → подпишитесь → " +
                    "вернитесь в бота → «✅ Проверить подписку». Дни добавятся автоматически.",
            )
        },
        confirmButton = {
            TextButton(onClick = onOpenBot) { Text("Перейти в Telegram-бот") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        },
    )
}
