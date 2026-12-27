package com.tiris.apsms.demo.sms

/**
 * Deterministic fallback used only when DeepSeek is not configured or temporarily unavailable.
 * Online classification always prefers the model result.
 */
object LocalSmsClassifier {
    private val whitespace = Regex("\\s+")
    private val signaturePrefix = Regex("^【[^】]{1,24}】\\s*")

    private val strongSpamKeywords = listOf(
        "刷单",
        "点赞返利",
        "日赚",
        "无抵押",
        "低息贷款",
        "贷款秒到",
        "征信修复",
        "荐股",
        "稳赚",
        "博彩",
        "赌博",
        "裸聊",
        "代开发票",
        "加微信",
        "加qq",
        "点击链接领取",
        "下载app退款",
        "安全账户",
        "中奖先交",
        "免费领取礼品",
    )

    private val otpKeywords = listOf(
        "验证码",
        "校验码",
        "动态码",
        "动态密码",
        "登录码",
        "授权码",
        "确认码",
        "安全码",
    )

    private val marketingKeywords = listOf(
        "优惠",
        "促销",
        "折扣",
        "立减",
        "满减",
        "领券",
        "优惠券",
        "特惠",
        "限时",
        "活动",
        "抽奖",
        "礼包",
        "积分兑换",
        "新品",
        "秒杀",
        "福利",
        "回馈",
        "低至",
        "专享",
        "抢先购",
        "券后",
        "退订",
    )

    private val urgentKeywords = listOf(
        "盗刷",
        "风险交易",
        "异常交易",
        "账户冻结",
        "账号冻结",
        "已被冻结",
        "扣款失败",
        "自动扣款失败",
        "即将逾期",
        "即将到期",
        "已停机",
        "即将停机",
        "余额不足",
        "欠费",
        "账户异常",
        "账号异常",
        "存在风险",
        "紧急通知",
        "立即处理",
    )

    private val todoKeywords = listOf(
        "还款",
        "账单",
        "逾期",
        "待还",
        "取件",
        "取货",
        "快递",
        "派送",
        "签收",
        "预约",
        "挂号",
        "候补",
        "改签",
        "退票",
        "缴费",
        "充值",
        "续费",
        "停机",
        "欠费",
        "余额不足",
        "办理",
        "确认",
        "审核",
        "提交",
        "核对",
        "提现",
        "到店",
        "提货",
    )

    fun classify(message: SmsMessage): SmsClassification {
        val body = message.body.trim()
        if (body.isEmpty()) {
            return SmsClassification(
                level = SmsLevel.NOTICE,
                category = "其他",
                summary = "空短信",
                source = ClassificationSource.LOCAL_FALLBACK,
                confidence = LOCAL_CONFIDENCE,
            )
        }

        if (body.containsAny(strongSpamKeywords)) {
            return suppressed(
                level = SmsLevel.SPAM,
                category = "骚扰拦截",
                summary = "疑似骚扰或高风险信息，已静默处理",
            )
        }

        if (body.containsAny(otpKeywords)) {
            return SmsClassification(
                level = SmsLevel.URGENT,
                category = "验证码",
                summary = "收到一条验证码短信，请及时查看",
                action = "查看验证码，勿向他人泄露",
                confidence = LOCAL_CONFIDENCE,
                source = ClassificationSource.LOCAL_FALLBACK,
            )
        }

        if (body.containsAny(marketingKeywords)) {
            return suppressed(
                level = SmsLevel.MARKETING,
                category = "营销推广",
                summary = "营销信息，已静默处理",
            )
        }

        if (body.containsAny(urgentKeywords)) {
            return SmsClassification(
                level = SmsLevel.URGENT,
                category = "账户安全",
                summary = summaryOf(body),
                action = "立即核实账户或交易状态",
                confidence = LOCAL_CONFIDENCE,
                source = ClassificationSource.LOCAL_FALLBACK,
            )
        }

        if (body.containsAny(todoKeywords)) {
            return SmsClassification(
                level = SmsLevel.TODO,
                category = todoCategory(body),
                summary = summaryOf(body),
                action = "按短信说明及时处理",
                confidence = LOCAL_CONFIDENCE,
                source = ClassificationSource.LOCAL_FALLBACK,
            )
        }

        return SmsClassification(
            level = SmsLevel.NOTICE,
            category = noticeCategory(body),
            summary = summaryOf(body),
            action = "",
            confidence = LOCAL_CONFIDENCE,
            source = ClassificationSource.LOCAL_FALLBACK,
        )
    }

    private fun suppressed(
        level: SmsLevel,
        category: String,
        summary: String,
    ): SmsClassification = SmsClassification(
        level = level,
        category = category,
        summary = summary,
        action = "",
        confidence = LOCAL_CONFIDENCE,
        source = ClassificationSource.LOCAL_FALLBACK,
    )

    private fun summaryOf(body: String): String {
        val normalized = body
            .replace(whitespace, " ")
            .replace(signaturePrefix, "")
            .trim()
        if (normalized.isEmpty()) return "新短信"
        return if (normalized.length > LOCAL_SUMMARY_LIMIT) {
            normalized.take(LOCAL_SUMMARY_LIMIT) + "…"
        } else {
            normalized
        }
    }

    private fun todoCategory(body: String): String = when {
        body.containsAny(listOf("还款", "账单", "逾期", "信用卡")) -> "账单还款"
        body.containsAny(listOf("取件", "取货", "快递", "派送", "签收")) -> "快递取件"
        body.containsAny(listOf("预约", "挂号", "候补", "改签", "退票")) -> "预约出行"
        body.containsAny(listOf("缴费", "充值", "续费", "停机", "欠费", "余额不足")) -> "生活缴费"
        else -> "待办事项"
    }

    private fun noticeCategory(body: String): String = when {
        body.containsAny(listOf("流量", "套餐", "话费", "积分")) -> "运营商服务"
        body.containsAny(listOf("到账", "入账", "支出", "消费", "转账")) -> "交易提醒"
        body.containsAny(listOf("快递", "签收", "派送", "揽收")) -> "快递物流"
        body.containsAny(listOf("航班", "车次", "候补", "出行")) -> "出行服务"
        else -> "服务通知"
    }

    private fun String.containsAny(keywords: List<String>): Boolean =
        keywords.any { keyword -> contains(keyword, ignoreCase = true) }

    private const val LOCAL_CONFIDENCE = 0.6f
    private const val LOCAL_SUMMARY_LIMIT = 40
}
