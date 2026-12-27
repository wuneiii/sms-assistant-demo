package com.tiris.apsms.demo.sms

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Snapshot exposed to the UI. Suppressed (marketing / spam) SMS are removed from
 * [messages] and only kept as per-day counters in [suppressedByDay].
 */
data class SmsInboxState(
    val messages: List<SmsMessage> = emptyList(),
    val suppressedByDay: Map<Long, Int> = emptyMap(),
)

/**
 * Stores incoming SMS messages in app-private storage and exposes them to the UI.
 *
 * SharedPreferences is used instead of an in-memory list so a message received by the
 * manifest BroadcastReceiver is still shown after the app process is recreated.
 */
object SmsInbox {
    private const val TAG = "SmsInbox"
    private const val PREFS_NAME = "sms_inbox"
    private const val KEY_MESSAGES = "messages"
    private const val KEY_SUPPRESSED_BY_DAY = "suppressed_by_day"
    private const val MAX_MESSAGES = 100
    private const val SUPPRESSED_RETENTION_DAYS = 31L
    private const val MILLIS_PER_DAY = 24L * 60L * 60L * 1000L

    private val _state = MutableStateFlow(SmsInboxState())
    val state: StateFlow<SmsInboxState> = _state.asStateFlow()

    @Volatile
    private var loaded = false

    @Synchronized
    fun observe(context: Context): StateFlow<SmsInboxState> {
        ensureLoaded(context)
        return state
    }

    @Synchronized
    fun add(context: Context, message: SmsMessage) {
        val current = currentState(context)
        val updatedMessages = (listOf(message) + current.messages).take(MAX_MESSAGES)
        persist(context, updatedMessages, current.suppressedByDay)
        _state.value = SmsInboxState(updatedMessages, current.suppressedByDay)
    }

    @Synchronized
    fun getMessage(context: Context, id: String): SmsMessage? {
        return currentState(context).messages.firstOrNull { it.id == id }
    }

    @Synchronized
    fun getPendingMessages(context: Context): List<SmsMessage> {
        return currentState(context).messages.filter { message ->
            message.source == ClassificationSource.PENDING || message.level == SmsLevel.UNKNOWN
        }
    }

    /**
     * Applies an AI / fallback classification.
     *
     * [SmsLevel.MARKETING] and [SmsLevel.SPAM] are suppressed: the message body is removed
     * from storage and only a per-day counter is incremented. For visible levels the
     * updated message is returned; for suppressed or missing messages null is returned.
     */
    @Synchronized
    fun applyClassification(
        context: Context,
        id: String,
        classification: SmsClassification,
    ): SmsMessage? {
        val current = currentState(context)
        val index = current.messages.indexOfFirst { it.id == id }
        if (index < 0) return null
        val original = current.messages[index]

        if (classification.level.isSuppressed) {
            val remaining = current.messages.toMutableList().apply { removeAt(index) }
            val day = startOfLocalDay(if (original.timestamp > 0L) original.timestamp else System.currentTimeMillis())
            val counts = current.suppressedByDay.toMutableMap()
            counts[day] = (counts[day] ?: 0) + 1
            val cutoff = day - SUPPRESSED_RETENTION_DAYS * MILLIS_PER_DAY
            counts.keys.removeAll { key -> key < cutoff }
            persist(context, remaining, counts)
            _state.value = SmsInboxState(remaining, counts)
            return null
        }

        val updatedMessage = original.copy(
            level = classification.level,
            category = classification.category,
            summary = classification.summary,
            action = classification.action,
            confidence = classification.confidence,
            source = classification.source,
        )
        val updatedMessages = current.messages.toMutableList().apply { set(index, updatedMessage) }
        persist(context, updatedMessages, current.suppressedByDay)
        _state.value = SmsInboxState(updatedMessages, current.suppressedByDay)
        return updatedMessage
    }

    @Synchronized
    fun markTodoCompleted(context: Context, id: String, completed: Boolean) {
        val current = currentState(context)
        val index = current.messages.indexOfFirst { it.id == id }
        if (index < 0) return
        val message = current.messages[index]
        if (message.todoCompleted == completed) return
        val updatedMessages = current.messages.toMutableList().apply {
            set(index, message.copy(todoCompleted = completed))
        }
        persist(context, updatedMessages, current.suppressedByDay)
        _state.value = SmsInboxState(updatedMessages, current.suppressedByDay)
    }

    @Synchronized
    private fun ensureLoaded(context: Context) {
        if (loaded) return
        val prefs = preferences(context)
        _state.value = SmsInboxState(
            messages = readMessages(prefs),
            suppressedByDay = readSuppressedCounts(prefs),
        )
        loaded = true
    }

    @Synchronized
    private fun currentState(context: Context): SmsInboxState {
        ensureLoaded(context)
        return _state.value
    }

    private fun persist(
        context: Context,
        messages: List<SmsMessage>,
        suppressedByDay: Map<Long, Int>,
    ) {
        val saved = preferences(context).edit()
            .putString(KEY_MESSAGES, serializeMessages(messages))
            .putString(KEY_SUPPRESSED_BY_DAY, serializeSuppressedCounts(suppressedByDay))
            .commit()
        if (!saved) {
            Log.w(TAG, "Failed to persist SMS state")
        }
    }

    private fun preferences(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun serializeMessages(messages: List<SmsMessage>): String {
        val array = JSONArray()
        messages.forEach { message ->
            array.put(
                JSONObject().apply {
                    put("id", message.id)
                    put("sender", message.sender)
                    put("body", message.body)
                    put("timestamp", message.timestamp)
                    put("level", message.level.apiValue)
                    put("category", message.category)
                    put("summary", message.summary)
                    put("action", message.action)
                    message.confidence?.let { confidence -> put("confidence", confidence.toDouble()) }
                    put("source", message.source.storageValue)
                    put("todoCompleted", message.todoCompleted)
                }
            )
        }
        return array.toString()
    }

    private fun serializeSuppressedCounts(counts: Map<Long, Int>): String =
        JSONObject().apply {
            counts.forEach { (day, count) -> put(day.toString(), count) }
        }.toString()

    private fun readMessages(prefs: SharedPreferences): List<SmsMessage> {
        val raw = prefs.getString(KEY_MESSAGES, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val body = item.optString("body")
                    if (body.isEmpty()) continue
                    val confidence = if (item.has("confidence") && !item.isNull("confidence")) {
                        item.optDouble("confidence").toFloat()
                    } else {
                        null
                    }
                    add(
                        SmsMessage(
                            id = item.optString("id").ifBlank { UUID.randomUUID().toString() },
                            sender = item.optString("sender").ifBlank { "未知号码" },
                            body = body,
                            timestamp = item.optLong("timestamp", 0L),
                            level = SmsLevel.fromStored(item.optString("level")),
                            category = item.optString("category"),
                            summary = item.optString("summary"),
                            action = item.optString("action"),
                            confidence = confidence,
                            source = ClassificationSource.fromStored(item.optString("source")),
                            todoCompleted = item.optBoolean("todoCompleted", false),
                        )
                    )
                }
            }
        }.getOrElse { error ->
            Log.w(TAG, "Unable to read stored SMS messages", error)
            emptyList()
        }
    }

    private fun readSuppressedCounts(prefs: SharedPreferences): Map<Long, Int> {
        val raw = prefs.getString(KEY_SUPPRESSED_BY_DAY, null) ?: return emptyMap()
        return runCatching {
            val json = JSONObject(raw)
            buildMap {
                json.keys().forEach { key ->
                    val day = key.toLongOrNull() ?: return@forEach
                    val count = json.optInt(key, 0)
                    if (count > 0) put(day, count)
                }
            }
        }.getOrElse { error ->
            Log.w(TAG, "Unable to read suppressed SMS counters", error)
            emptyMap()
        }
    }
}
