package com.tiris.apsms.demo.sms

data class SmsMessage(
    val id: String,
    val sender: String,
    val body: String,
    val timestamp: Long,
    val level: SmsLevel = SmsLevel.UNKNOWN,
    val category: String = "",
    val summary: String = "",
    val action: String = "",
    val confidence: Float? = null,
    val source: ClassificationSource = ClassificationSource.PENDING,
    val todoCompleted: Boolean = false,
)
