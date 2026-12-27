package com.tiris.apsms.demo.sms

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

/**
 * Classifies one stored SMS in the background.
 *
 * DeepSeek is preferred whenever an API key and network are available. If the key is
 * missing, the device is offline, or the API keeps failing, the deterministic local
 * classifier is used so the message never stays stuck in a pending state.
 */
class SmsClassifierWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val messageId = inputData.getString(KEY_MESSAGE_ID) ?: return Result.failure()
        val appContext = applicationContext
        val message = SmsInbox.getMessage(appContext, messageId) ?: return Result.success()
        if (message.source != ClassificationSource.PENDING && message.level != SmsLevel.UNKNOWN) {
            return Result.success()
        }

        val shouldNotify = inputData.getBoolean(KEY_NOTIFY, true)
        val classification = if (!DeepSeekConfig.isConfigured || !hasInternet(appContext)) {
            LocalSmsClassifier.classify(message)
        } else {
            when (val result = SmsClassifier.classifyWithDeepSeek(message)) {
                is DeepSeekClassificationResult.Success -> result.classification
                is DeepSeekClassificationResult.RetryableFailure -> {
                    Log.w(TAG, "DeepSeek retryable failure: ${result.reason}, attempt=$runAttemptCount")
                    if (runAttemptCount < MAX_RETRY_ATTEMPTS) {
                        return Result.retry()
                    }
                    LocalSmsClassifier.classify(message)
                }
                is DeepSeekClassificationResult.NonRetryableFailure -> {
                    Log.w(TAG, "DeepSeek non-retryable failure: ${result.reason}")
                    LocalSmsClassifier.classify(message)
                }
            }
        }

        val updated = SmsInbox.applyClassification(appContext, messageId, classification)
            ?: return Result.success()
        if (shouldNotify && (updated.level == SmsLevel.URGENT || updated.level == SmsLevel.TODO)) {
            SmsNotifications.show(appContext, updated)
        }
        return Result.success()
    }

    private fun hasInternet(context: Context): Boolean {
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return true
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    companion object {
        const val KEY_MESSAGE_ID = "message_id"
        const val KEY_NOTIFY = "notify"
        private const val TAG = "SmsClassifierWorker"
        private const val MAX_RETRY_ATTEMPTS = 2
    }
}

/**
 * Enqueues classification work. WorkManager persists the queue, so a message received while
 * the app is not running is still analysed when the process is started for the receiver.
 */
object SmsClassifierScheduler {
    private const val TAG = "SmsClassifierScheduler"
    private const val WORK_PREFIX = "sms-classify-"
    private const val BACKOFF_SECONDS = 15L

    fun enqueue(context: Context, messageId: String, notify: Boolean = true) {
        val request = OneTimeWorkRequestBuilder<SmsClassifierWorker>()
            .setInputData(
                workDataOf(
                    SmsClassifierWorker.KEY_MESSAGE_ID to messageId,
                    SmsClassifierWorker.KEY_NOTIFY to notify,
                ),
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_SECONDS, TimeUnit.SECONDS)
            .addTag(TAG)
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(uniqueWorkName(messageId), ExistingWorkPolicy.KEEP, request)
    }

    /**
     * Classifies messages left pending by an earlier version of the app without posting
     * notifications for those historical messages.
     */
    fun enqueuePending(context: Context) {
        val pending = SmsInbox.getPendingMessages(context)
        if (pending.isEmpty()) return
        pending.forEach { message ->
            enqueue(context, message.id, notify = false)
        }
    }

    private fun uniqueWorkName(messageId: String): String = WORK_PREFIX + messageId.take(64)
}
