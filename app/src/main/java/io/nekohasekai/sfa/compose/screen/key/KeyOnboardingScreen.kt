package io.nekohasekai.sfa.compose.screen.key

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.nekohasekai.sfa.BuildConfig
import io.nekohasekai.sfa.ash.AshActivation
import io.nekohasekai.sfa.ash.AshKey
import io.nekohasekai.sfa.ash.AshKeyApi
import io.nekohasekai.sfa.ash.AshKeyStore
import io.nekohasekai.sfa.compose.component.qr.QRScanSheet
import io.nekohasekai.sfa.compose.screen.qrscan.QRScanResult
import io.nekohasekai.sfa.compose.theme.LocalAshPalette
import io.nekohasekai.sfa.compose.topbar.LocalScaffoldPadding
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val SUPPORT_BOT_URL = "https://t.me/LinkPath_Support_bot"
private const val ACTIVATION_TIMEOUT_MS = 45_000L

/**
 * Первый запуск без ключа: вместо кнопки подключения показываем ввод ключа.
 *
 * @param showTrial на экранах первого запуска показываем кнопку
 * «Попробовать бесплатно» (в кабинете «Ввести другой ключ» она не нужна).
 */
@Composable
fun KeyOnboardingScreen(
    onActivated: () -> Unit,
    modifier: Modifier = Modifier,
    /** Вызывается, если подставили ссылку-подписку: профили есть, дни не добавлены. */
    onLinked: (() -> Unit)? = null,
    showTrial: Boolean = false,
    /** Кнопка «Продлить подписку» сверху экрана ввода ключа (прямые платежи). */
    onSubscribe: (() -> Unit)? = null,
    /** Кнопка «Назад» сверху (из онбординга — обратно на экран «Подписка»). */
    onBack: (() -> Unit)? = null,
) {
    val palette = LocalAshPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val insets = LocalScaffoldPadding.current
    val isTv = BuildConfig.IS_TV

    var manual by remember { mutableStateOf(false) }
    var typed by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var clipboardValue by remember { mutableStateOf<String?>(null) }
    var pendingKey by remember { mutableStateOf<String?>(null) }
    var pendingLink by remember { mutableStateOf<String?>(null) }
    var showScanner by remember { mutableStateOf(false) }
    var trialDays by remember { mutableIntStateOf(0) }
    var keyText by remember { mutableStateOf<String?>(null) }
    var keyExpiresAt by remember { mutableLongStateOf(0L) }
    var keyStatus by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        keyText = AshKeyStore.loadKey()
        keyExpiresAt = AshKeyStore.activeExpiresAt()
        keyStatus = AshKeyStore.status()
    }

    val subscriptionActive = keyExpiresAt > System.currentTimeMillis() / 1000

    LaunchedEffect(showTrial) {
        if (!showTrial) return@LaunchedEffect
        val config = runCatching { AshKeyApi.trialConfig() }.getOrNull()
        if (config?.enabled == true) trialDays = config.days.coerceAtLeast(1)
    }

    fun startTrial() {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                val outcome = withTimeoutOrNull(ACTIVATION_TIMEOUT_MS) {
                    AshActivation.startTrial(context)
                } ?: AshActivation.Outcome.Failed(
                    "Сервер не отвечает. Проверьте интернет и повторите.",
                )
                when (outcome) {
                    is AshActivation.Outcome.Success -> onActivated()

                    is AshActivation.Outcome.Failed ->
                        error = if (outcome.code == "trial_used") {
                            "Пробный период на этом устройстве уже использован. " +
                                if (onSubscribe != null) {
                                    "Нажмите «Продлить подписку» или введите ключ доступа."
                                } else {
                                    "Введите ключ доступа."
                                }
                        } else {
                            outcome.message
                        }
                }
            } catch (e: Throwable) {
                android.util.Log.e("AshKeyUi", "trial failed", e)
                error = "Не удалось начать пробный период. Проверьте интернет и повторите."
            } finally {
                busy = false
            }
        }
    }

    fun startActivation(action: suspend () -> AshActivation.Outcome) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                val outcome = withTimeoutOrNull(ACTIVATION_TIMEOUT_MS) { action() }
                    ?: AshActivation.Outcome.Failed(
                        "Сервер не отвечает. Проверьте интернет и повторите.",
                    )
                when (outcome) {
                    is AshActivation.Outcome.Success ->
                        if (outcome.activatedKey) onActivated() else (onLinked ?: onActivated)()

                    is AshActivation.Outcome.Failed -> error = outcome.message
                }
            } catch (e: Throwable) {
                android.util.Log.e("AshKeyUi", "activation failed", e)
                error = e.message ?: "Не удалось активировать ключ."
            } finally {
                busy = false
            }
        }
    }

    fun applyScannedValue(raw: String) {
        val value = raw.trim()
        val key = AshKey.parse(value)
        when {
            key != null -> {
                pendingKey = key
                pendingLink = null
                clipboardValue = key
                manual = false
                startActivation {
                    AshActivation.activateWithKey(context, key)
                }
            }

            AshKey.isSubscriptionLink(value) -> {
                pendingKey = null
                pendingLink = value
                clipboardValue = value
                manual = false
                startActivation {
                    AshActivation.connectWithLink(context, value)
                }
            }

            else -> error = "В QR-коде нет ключа или ссылки-подписки."
        }
    }

    fun readClipboard() {
        error = null
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val text = manager?.primaryClip
            ?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)
            ?.coerceToText(context)
            ?.toString()

        val key = AshKey.parse(text)
        when {
            key != null -> {
                clipboardValue = key
                pendingKey = key
                pendingLink = null
                manual = false
            }

            AshKey.isSubscriptionLink(text) -> {
                clipboardValue = text?.trim()
                pendingLink = text?.trim()
                pendingKey = null
                manual = false
            }

            else -> {
                clipboardValue = null
                pendingKey = null
                pendingLink = null
                manual = true
                error = "Не удалось распознать ключ в буфере. Вставьте его вручную."
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(palette.bgTop, palette.bgMid, palette.bgBottom),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = if (BuildConfig.IS_TV) 560.dp else 1200.dp)
                .fillMaxSize()
                .padding(top = insets.calculateTopPadding() + 8.dp)
                .padding(horizontal = 20.dp, vertical = 10.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (onBack != null) {
                Spacer(Modifier.height(if (isTv) 8.dp else 24.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Start,
                ) {
                    OutlinedButton(
                        onClick = onBack,
                        modifier = Modifier.height(44.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, palette.outline),
                    ) {
                        Text(
                            "← Назад",
                            color = palette.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .size(if (isTv) 64.dp else 88.dp)
                    .background(palette.accentContainer.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.VpnKey,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(if (isTv) 30.dp else 42.dp),
                )
            }

            Spacer(Modifier.height(if (isTv) 8.dp else 12.dp))

            Text(
                text = "Ключ доступа",
                color = palette.textPrimary,
                fontSize = if (isTv) 20.sp else 24.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.5.sp,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(6.dp))

            Text(
                text = "Вставьте ключ доступа, который выдал бот LinkPath " +
                    "(ASH-XXXX-XXXX-XXXX), или ссылку-подписку.",
                color = palette.textMuted,
                fontSize = if (isTv) 12.sp else 13.sp,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(if (isTv) 8.dp else 14.dp))

            if (keyExpiresAt > 0L && pendingKey == null && pendingLink == null) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.outline.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(
                            text = "У вас уже есть ключ?",
                            color = palette.textMuted,
                            fontSize = 11.sp,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = keyText?.let(::maskKeyForCard)
                                ?: "Пробный период",
                            color = palette.textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Действует до " + formatCardDate(keyExpiresAt),
                            color = palette.textMuted,
                            fontSize = 13.sp,
                        )
                        Text(
                            text = if (subscriptionActive) {
                                "Осталось дней: " + cardDaysLeft(keyExpiresAt)
                            } else {
                                "Срок закончился"
                            },
                            color = palette.textMuted,
                            fontSize = 13.sp,
                        )
                        Text(
                            text = "Статус: " + cardStatusLabel(
                                if (subscriptionActive) "active" else "expired",
                            ),
                            color = if (subscriptionActive) palette.accent else palette.error,
                            fontSize = 13.sp,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            val foundKey = pendingKey
            val foundLink = pendingLink
            if (foundKey != null || foundLink != null) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.outline.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            text = if (foundKey != null) "Найден ключ" else "Найдена ссылка-подписка",
                            color = palette.textMuted,
                            fontSize = 12.sp,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = foundKey ?: foundLink.orEmpty(),
                            color = palette.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = {
                                android.util.Log.d(
                                    "AshKeyUi",
                                    "card connect: key=${foundKey != null} link=${foundLink != null}",
                                )
                                if (foundKey != null) {
                                    startActivation {
                                        AshActivation.activateWithKey(context, foundKey)
                                    }
                                } else {
                                    startActivation {
                                        AshActivation.connectWithLink(context, foundLink.orEmpty())
                                    }
                                }
                            },
                            enabled = !busy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.onAccent,
                            ),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            if (busy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = palette.onAccent,
                                )
                            } else {
                                Text("Подключить", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }

            if (!manual) {
                // На телевизоре нет ни камеры, ни удобного буфера — только
                // «Попробовать бесплатно» и ручной ввод с экранной клавиатуры.
                if (!isTv) {
                    OutlinedButton(
                        onClick = { readClipboard() },
                        enabled = !busy && foundKey == null && foundLink == null,
                        border = BorderStroke(1.dp, palette.outline),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Icon(
                            Icons.Outlined.ContentPaste,
                            contentDescription = null,
                            tint = palette.textPrimary,
                        )
                        Spacer(Modifier.size(10.dp))
                        Text(
                            "Вставить из буфера",
                            color = palette.textPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    OutlinedButton(
                        onClick = {
                            error = null
                            showScanner = true
                        },
                        enabled = !busy,
                        border = BorderStroke(1.dp, palette.outline),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Icon(
                            Icons.Filled.QrCodeScanner,
                            contentDescription = null,
                            tint = palette.textPrimary,
                        )
                        Spacer(Modifier.size(10.dp))
                        Text(
                            "Сканировать QR",
                            color = palette.textPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    Spacer(Modifier.height(8.dp))
                }

                OutlinedButton(
                    onClick = {
                        manual = true
                        error = null
                    },
                    enabled = !busy,
                    border = BorderStroke(1.dp, palette.outline),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Icon(
                        Icons.Outlined.Keyboard,
                        contentDescription = null,
                        tint = palette.textPrimary,
                    )
                    Spacer(Modifier.size(10.dp))
                    Text(
                        "Ввести вручную",
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                }

                if (showTrial && trialDays > 0 && foundKey == null && foundLink == null) {
                    Spacer(Modifier.height(12.dp))

                    Button(
                        onClick = { startTrial() },
                        enabled = !busy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent,
                        ),
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                    ) {
                        if (busy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = palette.onAccent,
                            )
                        } else {
                            Text(
                                "Попробовать бесплатно $trialDays ${daysWord(trialDays)}",
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                if (onSubscribe != null && foundKey == null && foundLink == null) {
                    Spacer(Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = onSubscribe,
                        enabled = !busy,
                        border = BorderStroke(1.dp, palette.gold.copy(alpha = 0.85f)),
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                    ) {
                        Icon(
                            Icons.Outlined.CreditCard,
                            contentDescription = null,
                            tint = palette.gold,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.size(10.dp))
                        Text(
                            "Продлить подписку",
                            color = palette.gold,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            } else {
                OutlinedTextField(
                    value = typed,
                    onValueChange = { value ->
                        typed = if (AshKey.isSubscriptionLink(value)) {
                            value
                        } else {
                            AshKey.filterRaw(value)
                        }
                        error = null
                    },
                    label = { Text("Ключ или ссылка") },
                    placeholder = { Text("ASH-XXXX-XXXX-XXXX") },
                    singleLine = true,
                    enabled = !busy,
                    visualTransformation = if (AshKey.isSubscriptionLink(typed)) {
                        VisualTransformation.None
                    } else {
                        AshKeyVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary,
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.outline,
                        focusedLabelColor = palette.accent,
                        unfocusedLabelColor = palette.textMuted,
                        cursorColor = palette.accent,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            manual = false
                            typed = ""
                            error = null
                        },
                        enabled = !busy,
                        border = BorderStroke(1.dp, palette.outline),
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Text("Назад", color = palette.textMuted)
                    }
                    Button(
                        onClick = {
                            val key = AshKey.parse(typed)
                            when {
                                key != null -> startActivation {
                                    AshActivation.activateWithKey(context, key)
                                }

                                AshKey.isSubscriptionLink(typed) -> startActivation {
                                    AshActivation.connectWithLink(context, typed)
                                }

                                else -> error =
                                    "Нужен ключ ASH-XXXX-XXXX-XXXX или ссылка-подписка."
                            }
                        },
                        enabled = !busy &&
                            (AshKey.isComplete(typed) || AshKey.isSubscriptionLink(typed)),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent,
                        ),
                        modifier = Modifier.weight(1.4f).height(48.dp),
                    ) {
                        if (busy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = palette.onAccent,
                            )
                        } else {
                            Text("Активировать", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            error?.let { message ->
                Spacer(Modifier.height(14.dp))
                Text(
                    text = message,
                    color = palette.error,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(Modifier.height(8.dp))

            TextButton(
                onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse(SUPPORT_BOT_URL))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                },
            ) {
                Text(
                    "Нет ключа? Напишите в поддержку в Telegram",
                    color = palette.gold,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }

        if (showScanner) {
            QRScanSheet(
                onDismiss = { showScanner = false },
                allowPlainText = true,
                onScanResult = { result ->
                    showScanner = false
                    when (result) {
                        is QRScanResult.Text -> applyScannedValue(result.value)

                        is QRScanResult.RemoteProfile ->
                            applyScannedValue(result.uri.toString())

                        is QRScanResult.QRSData -> error =
                            "Этот QR-код не подходит. Нужен ключ или ссылка-подписка."
                    }
                },
            )
        }
    }
}

private fun daysWord(days: Int): String = when {
    days % 10 == 1 && days % 100 != 11 -> "день"
    days % 10 in 2..4 && days % 100 !in 12..14 -> "дня"
    else -> "дней"
}

private fun maskKeyForCard(key: String): String {
    val parts = key.split("-")
    if (parts.size < 4) return "ASH-••••"
    return "${parts[0]}-${parts[1]}-••••-••••"
}

private fun formatCardDate(timestampSeconds: Long): String =
    java.text.SimpleDateFormat("dd.MM.yyyy", java.util.Locale.getDefault())
        .format(java.util.Date(timestampSeconds * 1000))

private fun cardDaysLeft(expiresAtSeconds: Long): Int {
    val remaining = expiresAtSeconds * 1000 - System.currentTimeMillis()
    if (remaining <= 0) return 0
    return ((remaining + 86_399_999L) / 86_400_000L).toInt()
}

private fun cardStatusLabel(status: String): String = when (status.lowercase()) {
    "active" -> "активен"
    "expired" -> "истёк"
    "disabled" -> "отключён"
    "limited" -> "лимит исчерпан"
    else -> status
}
