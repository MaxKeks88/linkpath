package io.nekohasekai.sfa.ash

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Клиент серверного API ключей (`/key/...`) через [LinkPathHttp]. */
object AshKeyApi {
    private const val BASE_PATH = "/key"

    data class KeyInfo(
        val status: String,
        val expiresAt: Long,
        val daysLeft: Int,
        val subscriptionUrl: String,
        val usedTraffic: Long,
        val trial: Boolean = false,
        val addedDays: Int = 0,
        val bonusAvailable: Boolean = false,
        val bonusDays: Int = 0,
        val bonusUrl: String = "",
        val trialBonusDays: Int = 0,
        val key: String = "",
        val devicesCount: Int = 0,
        val maxDevices: Int = 3,
    )

    /** Настройки пробного периода с сервера. */
    data class TrialConfig(val enabled: Boolean, val days: Int)

    /** Чек НПД по успешному платежу устройства. */
    data class ReceiptInfo(
        val paymentId: String,
        val amount: Int,
        val months: Int,
        val days: Int,
        val paidAt: Long,
        val receiptUuid: String,
        val receiptUrl: String,
    )

    /** Список чеков устройства (для экрана «Подписка»). */
    suspend fun paymentReceipts(device: String): List<ReceiptInfo> = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply { put("device", device) }.toString()
        val text = try {
            LinkPathHttp.post("$BASE_PATH/pay/receipts", payload)
        } catch (e: Exception) {
            return@withContext emptyList()
        }
        val json = runCatching { JSONObject(text) }.getOrNull() ?: return@withContext emptyList()
        if (!json.optBoolean("ok")) return@withContext emptyList()
        val arr = json.optJSONArray("receipts") ?: return@withContext emptyList()
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val url = o.optString("receipt_url", "")
                if (url.isBlank()) continue
                add(
                    ReceiptInfo(
                        paymentId = o.optString("payment_id", ""),
                        amount = o.optInt("amount", 0),
                        months = o.optInt("months", 0),
                        days = o.optInt("days", 0),
                        paidAt = o.optLong("paid_ts", 0L),
                        receiptUuid = o.optString("receipt_uuid", ""),
                        receiptUrl = url,
                    ),
                )
            }
        }
    }

    /** Оплата через ЮKassa из приложения. */
    sealed interface PayResult {
        data class Created(val paymentId: String, val paymentUrl: String) : PayResult

        data class Paid(
            val subscriptionUrl: String,
            val expiresAt: Long,
            val daysLeft: Int,
            val receiptUrl: String = "",
            val paidDays: Int = 0,
            val trialBonusDays: Int = 0,
            val key: String = "",
        ) : PayResult

        data class Waiting(val paymentId: String) : PayResult

        data class Cancelled(val paymentId: String) : PayResult

        data class Failure(val code: String, val message: String) : PayResult
    }

    suspend fun createPayment(
        months: Int,
        device: String,
        method: String = "",
        deviceId: String? = null,
    ): PayResult = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("months", months)
            put("device", device)
            if (method.isNotBlank()) put("method", method)
            if (!deviceId.isNullOrBlank()) put("device_id", deviceId)
        }.toString()
        val text = try {
            LinkPathHttp.post("$BASE_PATH/pay/app", payload)
        } catch (e: Exception) {
            return@withContext PayResult.Failure(
                "network",
                "Нет связи с сервером оплаты. Проверьте интернет и попробуйте ещё раз.",
            )
        }
        val json = runCatching { JSONObject(text) }.getOrNull()
        if (json?.optBoolean("ok") == true) {
            val id = json.optString("payment_id", "")
            val url = json.optString("payment_url", "")
            if (id.isNotBlank() && url.isNotBlank()) return@withContext PayResult.Created(id, url)
        }
        PayResult.Failure(
            json?.optString("error").orEmpty().ifEmpty { "payment_error" },
            json?.optString("message").orEmpty().ifEmpty {
                "Не удалось создать оплату. Попробуйте ещё раз."
            },
        )
    }

    suspend fun checkPayment(paymentId: String): PayResult = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply { put("payment_id", paymentId) }.toString()
        val text = try {
            LinkPathHttp.post("$BASE_PATH/pay/check", payload)
        } catch (e: Exception) {
            return@withContext PayResult.Failure(
                "network",
                "Нет связи с сервером оплаты. Проверьте интернет.",
            )
        }
        val json = runCatching { JSONObject(text) }.getOrNull()
        if (json?.optBoolean("ok") != true) {
            return@withContext PayResult.Failure(
                json?.optString("error").orEmpty().ifEmpty { "payment_error" },
                json?.optString("message").orEmpty().ifEmpty { "Сервер не ответил." },
            )
        }
        when (json.optString("status", "")) {
            "succeeded" -> PayResult.Paid(
                subscriptionUrl = json.optString("subscription_url", ""),
                expiresAt = json.optLong("expires_at", 0L),
                daysLeft = json.optInt("days_left", 0),
                receiptUrl = json.optString("receipt_url", ""),
                paidDays = json.optInt("paid_days", 0),
                trialBonusDays = json.optInt("trial_bonus_days", 0),
                key = json.optString("key", ""),
            )
            "canceled" -> PayResult.Cancelled(paymentId)
            else -> PayResult.Waiting(paymentId)
        }
    }

    sealed interface Result {
        data class Ok(val info: KeyInfo) : Result

        data class Failure(val code: String, val message: String) : Result
    }

    suspend fun activate(
        key: String,
        deviceId: String,
        device: String? = null,
    ): Result = call("/activate", key, deviceId, device)

    suspend fun status(
        key: String,
        deviceId: String,
        device: String? = null,
    ): Result = call("/status", key, deviceId, device)

    suspend fun unbind(key: String, deviceId: String, device: String? = null): Result =
        call("/unbind", key, deviceId, device)

    /** Отвязать устройство без ключа (подписка оплачена/взят триал в приложении). */
    suspend fun unbindDevice(device: String, deviceId: String? = null): Result =
        call("/unbind", null, deviceId, device)

    suspend fun trial(deviceId: String): Result =
        call("/trial", null, deviceId, null)

    /** Подписка, привязанная к устройству (восстановление после переустановки). */
    suspend fun deviceInfo(device: String, deviceId: String? = null): Result =
        call("/device", null, deviceId, device)

    suspend fun trialConfig(): TrialConfig? = withContext(Dispatchers.IO) {
        val text = runCatching { LinkPathHttp.get("$BASE_PATH/health") }.getOrNull()
            ?: return@withContext null
        val json = runCatching { JSONObject(text) }.getOrNull()
            ?: return@withContext null
        TrialConfig(
            enabled = json.optBoolean("trial_enabled", false),
            days = json.optInt("trial_days", 0),
        )
    }

    private suspend fun call(
        path: String,
        key: String?,
        deviceId: String?,
        device: String?,
    ): Result = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            if (deviceId != null) put("device_id", deviceId)
            if (device != null) put("device", device)
            if (key != null) put("key", key)
        }.toString()
        val text = try {
            LinkPathHttp.post("$BASE_PATH$path", payload)
        } catch (e: Exception) {
            return@withContext Result.Failure(
                "network",
                "Нет связи с сервером ключей. Проверьте интернет и попробуйте ещё раз.",
            )
        }
        parse(text)
    }

    private fun parse(text: String): Result {
        val json = runCatching { JSONObject(text) }.getOrNull()
        if (json?.optBoolean("ok") == true) {
            return Result.Ok(
                KeyInfo(
                    status = json.optString("status", "active"),
                    expiresAt = json.optLong("expires_at", 0L),
                    daysLeft = json.optInt("days_left", 0),
                    subscriptionUrl = json.optString("subscription_url", ""),
                    usedTraffic = json.optLong("used_traffic", 0L),
                    trial = json.optBoolean("trial", false),
                    addedDays = json.optInt("added_days", 0),
                    bonusAvailable = json.optBoolean("bonus_available", false),
                    bonusDays = json.optInt("bonus_days", 0),
                    bonusUrl = json.optString("bonus_url", ""),
                    trialBonusDays = json.optInt("trial_bonus_days", 0),
                    key = json.optString("key", ""),
                    devicesCount = json.optInt("devices_count", 0),
                    maxDevices = json.optInt("max_devices", 3),
                ),
            )
        }
        val errorCode = json?.optString("error").orEmpty().ifEmpty { "http_error" }
        val message = json?.optString("message").orEmpty()
            .ifEmpty { "Сервер ключей вернул ошибку. Попробуйте ещё раз." }
        return Result.Failure(errorCode, message)
    }
}
