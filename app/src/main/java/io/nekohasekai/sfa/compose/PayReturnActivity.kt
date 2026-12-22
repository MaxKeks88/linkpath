package io.nekohasekai.sfa.compose

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle

/**
 * Принимает возврат из оплаты ЮKassa (App Link https://linkpath.ru/app/pay-done
 * и linkpath://pay-done). Если задача LinkPath уже есть в фоне, активность
 * открывается поверх неё и после finish() сразу возвращает пользователя в
 * приложение. Если задачи нет — запускает SetupActivity (как с иконки).
 */
class PayReturnActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (isTaskRoot) {
            val launch = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = ComponentName(packageName, "io.nekohasekai.sfa.compose.SetupActivity")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            }
            runCatching { startActivity(launch) }
        }
        finish()
    }
}
