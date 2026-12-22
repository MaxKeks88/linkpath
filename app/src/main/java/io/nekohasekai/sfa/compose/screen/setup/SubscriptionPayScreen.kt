package io.nekohasekai.sfa.compose.screen.setup

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.nekohasekai.sfa.BuildConfig
import io.nekohasekai.sfa.ash.AshActivation
import io.nekohasekai.sfa.ash.AshDevice
import io.nekohasekai.sfa.ash.AshKeyApi
import io.nekohasekai.sfa.ash.AshKeyStore
import io.nekohasekai.sfa.compose.theme.LocalAshPalette
import io.nekohasekai.sfa.compose.topbar.LocalScaffoldPadding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Тарифы: месяцев -> цена в рублях (сумму на сервере считает он сам). */
private val PAY_TARIFFS = listOf(1 to 199, 3 to 499, 6 to 899, 12 to 1490)

/** Способы оплаты в нужном порядке: СБП первый, затем карта, затем остальные. */
private val PAY_METHODS = listOf("sbp" to "СБП", "card" to "Карта", "other" to "Другие")

private fun tariffDays(months: Int): Int = when (months) {
    1 -> 30
    3 -> 90
    6 -> 180
    12 -> 365
    else -> months * 30
}

private fun tariffTitle(months: Int): String = when {
    months % 10 == 1 && months % 100 != 11 -> "$months месяц"
    months % 10 in 2..4 && months % 100 !in 12..14 -> "$months месяца"
    else -> "$months месяцев"
}

/**
 * Экран «Тарифы и оплата»: выбор тарифа, создание платежа в ЮKassa и
 * автоматическая проверка оплаты (без похода в Telegram).
 */
@Composable
fun SubscriptionPayScreen(
    onPaid: () -> Unit,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    /** Встроенный вид: без полноэкранного фона, заголовка-шапки и кнопки «Назад». */
    embedded: Boolean = false,
    /** Онбординг: компактная сетка тарифов 2×2 и жёлтая кнопка пробного периода. */
    onboarding: Boolean = false,
    /** Компактный вид для экрана «Подписка»: сетка тарифов 2×2 и меньше отступов. */
    compact: Boolean = false,
    trialButton: (@Composable () -> Unit)? = null,
    /** В онбординге — кнопка «Ввести ключ» под кнопкой пробного периода. */
    onEnterKey: (() -> Unit)? = null,
) {
    val palette = LocalAshPalette.current
    val insets = LocalScaffoldPadding.current
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val isTv = BuildConfig.IS_TV
    val compactLayout = onboarding || compact

    var selected by remember { mutableIntStateOf(12) }
    var payMethod by remember { mutableStateOf("sbp") }
    var paymentId by remember { mutableStateOf("") }
    var paymentUrl by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var paid by remember { mutableStateOf(false) }
    var receiptUrl by remember { mutableStateOf("") }
    var showReceiptDialog by remember { mutableStateOf(false) }
    var resumeTick by remember { mutableIntStateOf(0) }

    // При возврате из браузера (в т. ч. по кнопке «Вернуться в приложение»
    // после оплаты) сразу проверяем статус платежа, не дожидаясь 3 с.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { resumeTick++ }

    fun pay() {
        if (busy) return
        busy = true
        error = ""
        status = "Создаём оплату…"
        scope.launch {
            val device = AshDevice.id(context)
            val deviceId = AshKeyStore.deviceId()
            val method = payMethod
            val result = withContext(Dispatchers.IO) {
                runCatching { AshKeyApi.createPayment(selected, device, method, deviceId) }.getOrNull()
            } ?: AshKeyApi.PayResult.Failure("network", "Нет связи. Проверьте интернет.")
            busy = false
            when (result) {
                is AshKeyApi.PayResult.Created -> {
                    paymentId = result.paymentId
                    paymentUrl = result.paymentUrl
                    status = "Открыли страницу оплаты в браузере. После оплаты вернитесь сюда."
                    runCatching { uriHandler.openUri(result.paymentUrl) }
                }
                is AshKeyApi.PayResult.Failure -> {
                    status = ""
                    error = result.message
                }
                else -> {
                    status = ""
                }
            }
        }
    }

    LaunchedEffect(paymentId, resumeTick) {
        if (paymentId.isBlank()) return@LaunchedEffect
        var attempts = 0
        while (attempts < 200) {
            attempts++
            val check = withContext(Dispatchers.IO) {
                runCatching { AshKeyApi.checkPayment(paymentId) }.getOrNull()
            }
            when (check) {
                is AshKeyApi.PayResult.Paid -> {
                    val url = check.subscriptionUrl
                    if (url.isBlank()) {
                        status = "Оплата получена. Откройте «Мой ключ» и нажмите «Обновить статус»."
                        return@LaunchedEffect
                    }
                    val applied = withContext(Dispatchers.IO) {
                        runCatching { AshActivation.applyPaidSubscription(context, url) }.getOrNull()
                    }
                    if (applied is AshActivation.Outcome.Success) {
                        paid = true
                        receiptUrl = check.receiptUrl
                        if (check.key.isNotBlank()) {
                            AshKeyStore.saveKey(check.key)
                        }
                        if (check.trialBonusDays > 0) {
                            AshKeyStore.setPendingPaidFree(
                                paidDays = check.paidDays,
                                bonusDays = check.trialBonusDays,
                            )
                        }
                        status = "Оплата получена, подписка активна."
                        showReceiptDialog = true
                    } else {
                        status = (applied as? AshActivation.Outcome.Failed)?.message
                            ?: "Оплата получена, но профиль не загрузился. Нажмите «Проверить» ещё раз."
                    }
                    return@LaunchedEffect
                }
                is AshKeyApi.PayResult.Cancelled -> {
                    status = "Платёж отменён. Можно выбрать тариф и оплатить снова."
                    paymentId = ""
                    return@LaunchedEffect
                }
                is AshKeyApi.PayResult.Failure -> {
                    status = check.message
                }
                else -> {
                    status = "Ждём оплату… (проверено ${attempts})"
                }
            }
            delay(3000)
        }
        status = "Оплата не поступила. Нажмите «Проверить оплату» или попробуйте снова."
    }

    val containerModifier = if (embedded) {
        modifier
    } else {
        modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.bgTop, palette.bgMid, palette.bgBottom)))
    }
    val columnModifier = if (embedded) {
        Modifier.fillMaxWidth().padding(vertical = if (compact) 2.dp else 6.dp)
    } else {
        Modifier
            .widthIn(max = if (isTv) 520.dp else 560.dp)
            .fillMaxSize()
            .padding(top = insets.calculateTopPadding())
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 18.dp)
    }

    Box(
        modifier = containerModifier,
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = columnModifier,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (paid) {
                Text(
                    text = "Оплата прошла",
                    color = palette.textPrimary,
                    fontSize = if (isTv) 21.sp else 24.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = status.ifBlank { "Оплата получена, подписка активна." },
                    color = palette.textMuted,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                )
                if (receiptUrl.isNotBlank()) {
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = { runCatching { uriHandler.openUri(receiptUrl) } },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent,
                        ),
                    ) {
                        Text("🧾 Чек об оплате", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onPaid,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, palette.outline),
                ) {
                    Text(
                        if (onboarding) "Продолжить" else if (embedded) "Готово" else "Продолжить",
                        color = palette.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                    )
                }
            } else {
                Text(
                    text = "Тарифы и оплата",
                    color = palette.textPrimary,
                    fontSize = if (compactLayout) {
                        if (isTv) 20.sp else 21.sp
                    } else {
                        if (isTv) 21.sp else 24.sp
                    },
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp,
                )
                Spacer(Modifier.height(if (compactLayout) 4.dp else 6.dp))
                Text(
                    text = "Оплата через СБП, картой или другими способами на странице ЮKassa. Подписка активируется автоматически.",
                    color = palette.textMuted,
                    fontSize = if (compactLayout) 12.sp else 13.sp,
                    lineHeight = if (compactLayout) 16.sp else 18.sp,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(if (onboarding) 10.dp else if (compact) 8.dp else 14.dp))

                if (compactLayout) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else if (isTv) 6.dp else 8.dp),
                    ) {
                        PAY_TARIFFS.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                pair.forEach { (months, price) ->
                                    val active = months == selected
                                    OutlinedButton(
                                        onClick = { if (paymentId.isBlank()) selected = months },
                                        modifier = Modifier.weight(1f).height(if (compact) 44.dp else if (isTv) 44.dp else 48.dp),
                                        shape = RoundedCornerShape(14.dp),
                                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                                            horizontal = 6.dp,
                                            vertical = 2.dp,
                                        ),
                                        border = BorderStroke(
                                            if (active) 2.dp else 1.dp,
                                            if (active) palette.accent else palette.outlineVariant,
                                        ),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = if (active) {
                                                palette.accentContainer.copy(alpha = 0.55f)
                                            } else {
                                                palette.surfaceVariant.copy(alpha = 0.35f)
                                            },
                                        ),
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = tariffTitle(months),
                                                color = palette.textPrimary,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 13.sp,
                                            )
                                            Text(
                                                text = "$price ₽",
                                                color = if (active) palette.accent else palette.textPrimary,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    PAY_TARIFFS.forEach { (months, price) ->
                        val active = months == selected
                        OutlinedButton(
                            onClick = { if (paymentId.isBlank()) selected = months },
                            modifier = Modifier.fillMaxWidth().height(58.dp),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(
                                if (active) 2.dp else 1.dp,
                                if (active) palette.accent else palette.outlineVariant,
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (active) palette.accentContainer.copy(alpha = 0.55f) else palette.surfaceVariant.copy(alpha = 0.35f),
                            ),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = tariffTitle(months),
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp,
                                )
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "$price ₽",
                                        color = if (active) palette.accent else palette.textPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                    )
                                    Text(
                                        text = "${Math.round(price * 1.0 / months)} ₽/мес",
                                        color = palette.textMuted,
                                        fontSize = 11.sp,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(9.dp))
                    }
                }

                Spacer(Modifier.height(if (compactLayout) 4.dp else 6.dp))
                Text(
                    text = "Способ оплаты",
                    color = palette.textMuted,
                    fontSize = 12.sp,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(if (compactLayout) 4.dp else 6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PAY_METHODS.forEach { (key, title) ->
                        val active = key == payMethod
                        OutlinedButton(
                            onClick = { if (paymentId.isBlank()) payMethod = key },
                            enabled = paymentId.isBlank(),
                            modifier = Modifier.weight(1f).height(if (compactLayout) 40.dp else 44.dp),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp),
                            border = BorderStroke(
                                if (active) 2.dp else 1.dp,
                                if (active) palette.accent else palette.outlineVariant,
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (active) palette.accentContainer.copy(alpha = 0.55f) else palette.surfaceVariant.copy(alpha = 0.35f),
                                contentColor = if (active) palette.accent else palette.textPrimary,
                            ),
                        ) {
                            Text(
                                text = title,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                                fontSize = 13.5.sp,
                                maxLines = 1,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(if (compactLayout) 6.dp else 10.dp))
                Button(
                    onClick = { pay() },
                    enabled = !busy && paymentId.isBlank(),
                    modifier = Modifier.fillMaxWidth().height(if (compactLayout) 50.dp else 56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent,
                    ),
                ) {
                    if (busy) {
                        CircularProgressIndicator(color = palette.onAccent, strokeWidth = 2.dp, modifier = Modifier.height(20.dp))
                        Spacer(Modifier.height(0.dp))
                    }
                    Text(
                        text = if (busy) "Создаём оплату…" else "Оплатить ${PAY_TARIFFS.first { it.first == selected }.second} ₽",
                        fontWeight = FontWeight.Bold,
                        fontSize = if (compactLayout) 15.sp else 16.sp,
                    )
                }

                if (paymentId.isNotBlank()) {
                    Spacer(Modifier.height(if (onboarding) 8.dp else 10.dp))
                    OutlinedButton(
                        onClick = { runCatching { uriHandler.openUri(paymentUrl) } },
                        modifier = Modifier.fillMaxWidth().height(if (onboarding) 42.dp else 48.dp),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.7f)),
                    ) {
                        Text("Открыть оплату ещё раз", color = palette.textPrimary, fontSize = 14.sp)
                    }
                }

                if (trialButton != null) {
                    Spacer(Modifier.height(if (onboarding) 8.dp else 10.dp))
                    trialButton()
                }

                if (onboarding && onEnterKey != null) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onEnterKey,
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.7f)),
                    ) {
                        Text(
                            text = "Ввести ключ",
                            color = palette.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                        )
                    }
                }

                if (status.isNotBlank()) {
                    Spacer(Modifier.height(if (onboarding) 8.dp else 12.dp))
                    Text(status, color = palette.textMuted, fontSize = 13.sp, textAlign = TextAlign.Center)
                }
                if (error.isNotBlank()) {
                    Spacer(Modifier.height(if (onboarding) 8.dp else 12.dp))
                    Text(error, color = palette.error, fontSize = 13.sp, textAlign = TextAlign.Center)
                }
            }

            if (!embedded && onBack != null) {
                Spacer(Modifier.height(14.dp))
                TextButton(onClick = onBack) {
                    Text("Назад", color = palette.textMuted, fontSize = 14.sp)
                }
            }
            if (!embedded) Spacer(Modifier.height(10.dp))
        }
    }

    if (showReceiptDialog) {
        AlertDialog(
            onDismissRequest = { showReceiptDialog = false },
            title = { Text("Оплата прошла") },
            text = {
                Text(
                    if (receiptUrl.isNotBlank()) {
                        "Подписка активна. Чек об оплате сформирован."
                    } else {
                        "Подписка активна. Чек пока формируется."
                    },
                )
            },
            confirmButton = {
                if (receiptUrl.isNotBlank()) {
                    TextButton(
                        onClick = {
                            showReceiptDialog = false
                            runCatching { uriHandler.openUri(receiptUrl) }
                        },
                    ) { Text("Показать чек") }
                }
            },
            dismissButton = {
                TextButton(onClick = { showReceiptDialog = false }) {
                    Text(if (receiptUrl.isNotBlank()) "Отмена" else "Закрыть")
                }
            },
        )
    }
}
