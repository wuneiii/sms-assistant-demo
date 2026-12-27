package com.tiris.apsms.demo.sms

/**
 * Importance levels are defined by how much attention the user needs to give an SMS.
 */
enum class SmsLevel(
    val apiValue: String,
    val isActionable: Boolean,
    val isSuppressed: Boolean,
) {
    URGENT(apiValue = "URGENT", isActionable = true, isSuppressed = false),
    TODO(apiValue = "TODO", isActionable = true, isSuppressed = false),
    NOTICE(apiValue = "NOTICE", isActionable = false, isSuppressed = false),
    MARKETING(apiValue = "MARKETING", isActionable = false, isSuppressed = true),
    SPAM(apiValue = "SPAM", isActionable = false, isSuppressed = true),
    UNKNOWN(apiValue = "UNKNOWN", isActionable = false, isSuppressed = false);

    companion object {
        fun fromApi(value: String): SmsLevel? = entries.firstOrNull { level ->
            level != UNKNOWN && level.apiValue.equals(value.trim(), ignoreCase = true)
        }

        fun fromStored(value: String): SmsLevel =
            entries.firstOrNull { level ->
                level.apiValue.equals(value.trim(), ignoreCase = true)
            } ?: UNKNOWN
    }
}

enum class ClassificationSource(val storageValue: String) {
    PENDING("PENDING"),
    DEEPSEEK("DEEPSEEK"),
    LOCAL_FALLBACK("LOCAL_FALLBACK");

    companion object {
        fun fromStored(value: String): ClassificationSource =
            entries.firstOrNull { source ->
                source.storageValue.equals(value.trim(), ignoreCase = true)
            } ?: PENDING
    }
}

data class SmsClassification(
    val level: SmsLevel,
    val category: String,
    val summary: String,
    val action: String = "",
    val confidence: Float? = null,
    val source: ClassificationSource,
)
