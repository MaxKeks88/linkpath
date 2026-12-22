package io.nekohasekai.sfa.bg

import android.util.Log
import io.nekohasekai.libbox.LogEntry
import io.nekohasekai.sfa.constant.Alert
import io.nekohasekai.sfa.utils.CommandClient
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Кольцевой буфер последних логов sing-box и последняя ошибка службы.
 *
 * Фоновый CommandClient (ConnectionType.Log) подключается к локальному
 * CommandServer, пока служба запущена. Буфер живёт в процессе приложения,
 * поэтому отчёт «Сообщить о проблеме» получает логи и после остановки или
 * падения службы, а не только за 1,6 секунды живого сбора.
 */
object ServiceDiagnostics {
    private const val TAG = "ServiceDiagnostics"
    private const val MAX_LINES = 300
    private const val RECONNECT_DELAY_MS = 2_000L
    private const val CONNECT_TIMEOUT_MS = 5_000L

    data class Line(val level: Int, val message: String) {
        fun sameAs(other: Line): Boolean = level == other.level && message == other.message
    }

    private val lock = Any()
    private val lines = ArrayDeque<Line>()
    private var lastError: String? = null
    private var active = false
    private var scope: CoroutineScope? = null
    private var client: CommandClient? = null

    /** Новый запуск службы: старые логи и ошибка прошлой попытки больше не нужны. */
    fun beginRun() {
        stop()
        synchronized(lock) {
            lines.clear()
            lastError = null
        }
    }

    fun recordServiceError(alert: Alert, message: String?) {
        val time = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val text = buildString {
            append(time).append(' ').append(alert.name)
            if (!message.isNullOrBlank()) append(": ").append(message)
        }
        synchronized(lock) {
            lastError = text
        }
        Log.w(TAG, "service error: $text")
    }

    fun errorText(): String? = synchronized(lock) { lastError }

    fun snapshot(): List<Line> = synchronized(lock) { lines.toList() }

    private fun appendLines(entries: List<LogEntry>) {
        if (entries.isEmpty()) return
        val copy = entries.map { Line(it.level, it.message) }
        synchronized(lock) {
            for (line in copy) {
                lines.addLast(line)
                while (lines.size > MAX_LINES) lines.removeFirst()
            }
        }
    }

    /** Вызывается после успешного start() CommandServer. */
    fun start() {
        synchronized(lock) {
            if (active) return
            active = true
            val s = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            scope = s
            s.launch { loggerLoop(s) }
        }
    }

    fun stop() {
        val s: CoroutineScope?
        val c: CommandClient?
        synchronized(lock) {
            active = false
            s = scope
            scope = null
            c = client
            client = null
        }
        runCatching { c?.disconnect() }
        s?.cancel()
    }

    private suspend fun loggerLoop(scope: CoroutineScope) {
        while (scope.isActive) {
            val connected = CompletableDeferred<Boolean>()
            val disconnect = Channel<Unit>(Channel.CONFLATED)
            val handler =
                object : CommandClient.Handler {
                    override fun onConnected() {
                        connected.complete(true)
                    }

                    override fun onDisconnected() {
                        if (!connected.isCompleted) {
                            connected.complete(false)
                        } else {
                            disconnect.trySend(Unit)
                        }
                    }

                    override fun onConnectionError(message: String) {
                        if (!connected.isCompleted) {
                            connected.complete(false)
                        } else {
                            disconnect.trySend(Unit)
                        }
                    }

                    override fun appendLogs(message: List<LogEntry>) {
                        appendLines(message)
                    }
                }
            val c = CommandClient(scope, CommandClient.ConnectionType.Log, handler)
            synchronized(lock) {
                if (!active) {
                    runCatching { c.disconnect() }
                    return
                }
                client = c
            }
            runCatching { c.connect() }.onFailure { connected.complete(false) }
            val ok = withTimeoutOrNull(CONNECT_TIMEOUT_MS) { connected.await() } == true
            if (ok) {
                disconnect.receive()
            }
            synchronized(lock) {
                if (client === c) {
                    client = null
                }
            }
            runCatching { c.disconnect() }
            delay(RECONNECT_DELAY_MS)
        }
    }
}
