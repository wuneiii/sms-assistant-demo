package com.tiris.apsms.demo.sms

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class LocalSmsClassifierTest {

    private fun classify(body: String): SmsClassification =
        LocalSmsClassifier.classify(
            SmsMessage(
                id = "test-message",
                sender = "10086",
                body = body,
                timestamp = System.currentTimeMillis(),
            ),
        )

    @Test
    fun otpIsUrgentAndSummaryDoesNotLeakCode() {
        val result = classify("【示例银行】您的验证码是 482913，5 分钟内有效，请勿泄露。")

        assertEquals(SmsLevel.URGENT, result.level)
        assertEquals("验证码", result.category)
        assertEquals(ClassificationSource.LOCAL_FALLBACK, result.source)
        assertNotNull(result.confidence)
        assertFalse(result.summary.contains("482913"))
    }

    @Test
    fun accountRiskIsUrgent() {
        val result = classify("您的账户存在异常交易，已被冻结，请立即核实。")

        assertEquals(SmsLevel.URGENT, result.level)
        assertEquals("账户安全", result.category)
    }

    @Test
    fun parcelPickupIsTodo() {
        val result = classify("您的快递已到 3 号驿站，请及时取件。")

        assertEquals(SmsLevel.TODO, result.level)
        assertEquals("快递取件", result.category)
        assertTrue(result.action.isNotBlank())
    }

    @Test
    fun creditCardBillIsTodo() {
        val result = classify("本期信用卡账单已出，应还 1280 元，请按时还款。")

        assertEquals(SmsLevel.TODO, result.level)
        assertEquals("账单还款", result.category)
    }

    @Test
    fun operatorTrafficInfoIsNotice() {
        val result = classify("您本月套餐剩余流量 12.5GB，详情请登录官方 App 查询。")

        assertEquals(SmsLevel.NOTICE, result.level)
        assertEquals("运营商服务", result.category)
    }

    @Test
    fun promotionIsSuppressedMarketing() {
        val result = classify("限时优惠券已到账，回 T 退订。")

        assertEquals(SmsLevel.MARKETING, result.level)
        assertTrue(result.level.isSuppressed)
        assertTrue(result.action.isEmpty())
    }

    @Test
    fun brushingScamIsSuppressedSpam() {
        val result = classify("兼职刷单日赚 500，加微信了解。")

        assertEquals(SmsLevel.SPAM, result.level)
        assertTrue(result.level.isSuppressed)
        assertTrue(result.action.isEmpty())
    }

    @Test
    fun levelParsingRejectsUnknownApiValueAndKeepsStorageFallback() {
        assertEquals(SmsLevel.URGENT, SmsLevel.fromApi(" urgent "))
        assertEquals(SmsLevel.TODO, SmsLevel.fromApi("TODO"))
        assertNull(SmsLevel.fromApi("UNKNOWN"))
        assertNull(SmsLevel.fromApi("not-a-level"))
        assertEquals(SmsLevel.UNKNOWN, SmsLevel.fromStored("not-a-level"))
        assertEquals(SmsLevel.SPAM, SmsLevel.fromStored("spam"))
    }

    @Test
    fun startOfLocalDayZeroesTimeFields() {
        val start = startOfLocalDay(System.currentTimeMillis())
        val calendar = Calendar.getInstance().apply { timeInMillis = start }

        assertEquals(0, calendar.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, calendar.get(Calendar.MINUTE))
        assertEquals(0, calendar.get(Calendar.SECOND))
        assertEquals(0, calendar.get(Calendar.MILLISECOND))
    }
}
