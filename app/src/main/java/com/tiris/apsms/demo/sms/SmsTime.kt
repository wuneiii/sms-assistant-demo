package com.tiris.apsms.demo.sms

import java.util.Calendar

/**
 * Returns the local-time midnight of the day that contains [timestampMillis].
 * java.time is avoided so the helper works on minSdk 24 without desugaring.
 */
fun startOfLocalDay(timestampMillis: Long): Long {
    val calendar = Calendar.getInstance()
    calendar.timeInMillis = timestampMillis
    calendar.set(Calendar.HOUR_OF_DAY, 0)
    calendar.set(Calendar.MINUTE, 0)
    calendar.set(Calendar.SECOND, 0)
    calendar.set(Calendar.MILLISECOND, 0)
    return calendar.timeInMillis
}
