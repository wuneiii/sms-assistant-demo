package com.tiris.apsms.demo.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import java.util.UUID

/**
 * Receives new SMS messages while the app is in the background.
 *
 * This is a manifest-declared receiver for the system SMS_RECEIVED broadcast, which is
 * exempt from Android's implicit-broadcast background restrictions.
 */
class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val parts = runCatching {
            Telephony.Sms.Intents.getMessagesFromIntent(intent)
        }.onFailure { error ->
            Log.w(TAG, "Unable to parse incoming SMS broadcast", error)
        }.getOrNull() ?: return

        if (parts.isEmpty()) return

        val appContext = context.applicationContext ?: context
        val receivedAt = System.currentTimeMillis()

        parts.groupBy { part ->
            part.displayOriginatingAddress?.takeIf { it.isNotBlank() }
                ?: part.originatingAddress?.takeIf { it.isNotBlank() }
                ?: UNKNOWN_SENDER
        }.forEach { (sender, senderParts) ->
            val body = senderParts.joinToString(separator = "") { part ->
                part.displayMessageBody.orEmpty()
            }
            if (body.isBlank()) return@forEach

            val timestamp = senderParts.maxOfOrNull { it.timestampMillis }
                ?.takeIf { it > 0L }
                ?: receivedAt

            val message = SmsMessage(
                id = UUID.randomUUID().toString(),
                sender = sender,
                body = body,
                timestamp = timestamp,
            )
            SmsInbox.add(context = appContext, message = message)
            SmsClassifierScheduler.enqueue(context = appContext, messageId = message.id)
            Log.i(
                TAG,
                "Stored incoming SMS and enqueued analysis, senderLength=${sender.length}, bodyLength=${body.length}",
            )
        }
    }

    private companion object {
        const val TAG = "SmsReceiver"
        const val UNKNOWN_SENDER = "未知号码"
    }
}
