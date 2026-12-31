package com.example.domain

data class IranianBank(
    val id: String,
    val persianName: String,
    val keywords: List<String>
)

data class ParsedSmsResult(
    val sender: String,
    val body: String,
    val matchedBankName: String?,
    val isBankSms: Boolean,
    val isDeposit: Boolean,
    val isWithdrawalOnly: Boolean,
    val amountRial: Long?,
    val amountToman: Long?,
    val detectedUnitWasToman: Boolean
) {
    val shouldForwardToBot: Boolean
        get() = isBankSms && isDeposit && !isWithdrawalOnly
}

object IranianBankSmsParser {

    val supportedBanks: List<IranianBank> = listOf(
        IranianBank("melli", "ملی", listOf("melli", "بانک ملی", "bmi")),
        IranianBank("mellat", "ملت", listOf("mellat", "بانک ملت", "98200033")),
        IranianBank("tejarat", "تجارت", listOf("tejarat", "تجارت")),
        IranianBank("saderat", "صادرات", listOf("saderat", "صادرات", "bsi")),
        IranianBank("sepah", "سپه", listOf("sepah", "سپه")),
        IranianBank("pasargad", "پاسارگاد", listOf("pasargad", "پاسارگاد", "bpi")),
        IranianBank("saman", "سامان", listOf("saman", "سامان")),
        IranianBank("parsian", "پارسیان", listOf("parsian", "پارسیان")),
        IranianBank("keshavarzi", "کشاورزی", listOf("keshavarzi", "کشاورزی")),
        IranianBank("maskan", "مسکن", listOf("maskan", "مسکن")),
        IranianBank("refah", "رفاه", listOf("refah", "رفاه")),
        IranianBank("shahr", "شهر", listOf("shahr", "شهر")),
        IranianBank("ayandeh", "آینده", listOf("ayandeh", "آینده")),
        IranianBank("dey", "دی", listOf("dey", "بانک دی", "دی")),
        IranianBank("sina", "سینا", listOf("sina", "سینا")),
        IranianBank("karafarin", "کارآفرین", listOf("karafarin", "کارآفرین")),
        IranianBank("enbank", "اقتصاد نوین", listOf("enbank", "اقتصاد نوین")),
        IranianBank("sarmayeh", "سرمایه", listOf("sarmayeh", "سرمایه")),
        IranianBank("gardeshgari", "گردشگری", listOf("gardeshgari", "گردشگری")),
        IranianBank("iranzamin", "ایران زمین", listOf("iranzamin", "ایران زمین")),
        IranianBank("postbank", "پست بانک", listOf("postbank", "پست بانک")),
        IranianBank("ttbank", "توسعه تعاون", listOf("ttbank", "توسعه تعاون")),
        IranianBank("qmb", "مهر ایران", listOf("qmb", "مهر ایران")),
        IranianBank("resalat", "رسالت", listOf("resalat", "رسالت")),
        IranianBank("blu", "بلوبانک", listOf("blu", "بلو", "بلوبانک"))
    )

    private val strongDepositKeywords = listOf(
        "واریز", "افزایش", "بستانکار", "واریزی", "انتقال به حساب", "به حساب شما"
    )

    private val withdrawalKeywords = listOf(
        "برداشت", "کسر", "بدهکار", "خرید از", "پرداخت قبض", "انتقال از"
    )

    private val balancePrefixes = listOf(
        "مانده", "موجودی", "موجودي", "balance"
    )

    private val accountOrCardPrefixes = listOf(
        "حساب", "کارت", "كارت", "شماره", "پیگیری", "پيگيري", "مرجع", "کد", "ساعت", "تاریخ"
    )

    private val depositAmountRegex = Regex(
        """(?:واریز|افزایش|مبلغ|بستانکار|\+)\s*[:：]?\s*([0-9][0-9,]{2,14})"""
    )

    private val standalonePlusAmountRegex = Regex(
        """(?<!\d)\+\s*([0-9][0-9,]{2,14})(?!\d)"""
    )

    private val currencyTaggedAmountRegex = Regex(
        """([0-9][0-9,]{2,14})\s*(ریال|ريال|تومان|تومن|IRR|IRT)"""
    )

    private val genericNumberRegex = Regex("""(?<!\d)([0-9]{1,3}(?:,[0-9]{3})+|[0-9]{4,11})(?!\d)""")

    fun normalizeDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val mapped = when (ch) {
                '۰', '٠' -> '0'
                '۱', '١' -> '1'
                '۲', '٢' -> '2'
                '۳', '٣' -> '3'
                '۴', '٤' -> '4'
                '۵', '٥' -> '5'
                '۶', '٦' -> '6'
                '۷', '٧' -> '7'
                '۸', '٨' -> '8'
                '۹', '٩' -> '9'
                '٬', '،' -> ','
                'ي' -> 'ی'
                'ك' -> 'ک'
                else -> ch
            }
            sb.append(mapped)
        }
        return sb.toString()
    }

    fun parse(
        sender: String,
        body: String,
        customBankKeywords: List<String> = emptyList()
    ): ParsedSmsResult {
        val cleanSender = sender.trim()
        val cleanBody = body.trim()
        val normalizedBody = normalizeDigits(cleanBody)
        val combinedLower = normalizeDigits("$cleanSender $cleanBody").lowercase()

        var matchedBank: String? = null
        for (bank in supportedBanks) {
            val matched = bank.keywords.any { keyword ->
                val normalizedKey = normalizeDigits(keyword).lowercase()
                if (normalizedKey == "دی") {
                    Regex("""(?:^|[\s:؛،.\-])دی(?:$|[\s:؛،.\-])""").containsMatchIn(combinedLower) ||
                        combinedLower.contains("بانک دی")
                } else {
                    combinedLower.contains(normalizedKey)
                }
            }
            if (matched) {
                matchedBank = bank.persianName
                break
            }
        }

        if (matchedBank == null && customBankKeywords.isNotEmpty()) {
            val customMatch = customBankKeywords
                .map { it.trim() }
                .filter { it.length >= 2 }
                .firstOrNull { combinedLower.contains(normalizeDigits(it).lowercase()) }
            if (customMatch != null) {
                matchedBank = customMatch
            }
        }

        val isBankSms = matchedBank != null

        val hasStrongDeposit = strongDepositKeywords.any { normalizedBody.contains(it) }
        val hasPlusAmount = standalonePlusAmountRegex.find(normalizedBody)?.let { match ->
            // Ignore phone country codes like +98912...
            val raw = match.groupValues[1].replace(",", "")
            !(raw.startsWith("98") && raw.length >= 10)
        } == true

        val hasWithdrawal = withdrawalKeywords.any { normalizedBody.contains(it) }
        val isWithdrawalOnly = hasWithdrawal && !hasStrongDeposit && !hasPlusAmount
        val isDeposit = (hasStrongDeposit || hasPlusAmount) && !isWithdrawalOnly

        val (amountRial, amountToman, detectedToman) = extractAmount(normalizedBody)

        return ParsedSmsResult(
            sender = cleanSender,
            body = cleanBody,
            matchedBankName = matchedBank,
            isBankSms = isBankSms,
            isDeposit = isDeposit,
            isWithdrawalOnly = isWithdrawalOnly,
            amountRial = amountRial,
            amountToman = amountToman,
            detectedUnitWasToman = detectedToman
        )
    }

    private fun extractAmount(normalizedBody: String): Triple<Long?, Long?, Boolean> {
        if (normalizedBody.isBlank()) return Triple(null, null, false)

        val lines = normalizedBody.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val isBodyToman = normalizedBody.contains("تومان") ||
            normalizedBody.contains("تومن") ||
            normalizedBody.contains("IRT", ignoreCase = true)

        // 1. Prefer explicit deposit keyword + number on non-balance lines
        for (line in lines) {
            if (balancePrefixes.any { line.startsWith(it, ignoreCase = true) }) continue
            val match = depositAmountRegex.find(line)
            if (match != null) {
                val parsed = parseLongAmount(match.groupValues[1])
                if (parsed != null && parsed >= 100L) {
                    val lineToman = line.contains("تومان") || line.contains("تومن") ||
                        (!line.contains("ریال") && isBodyToman)
                    return toRialAndToman(parsed, lineToman)
                }
            }
        }

        // 2. Look for currency-tagged amounts on non-balance lines
        for (line in lines) {
            if (balancePrefixes.any { line.contains(it, ignoreCase = true) }) continue
            if (accountOrCardPrefixes.any { line.startsWith(it) } &&
                !line.contains("ریال") && !line.contains("تومان") && !line.contains("تومن")
            ) {
                continue
            }
            val match = currencyTaggedAmountRegex.find(line)
            if (match != null) {
                val parsed = parseLongAmount(match.groupValues[1])
                val unit = match.groupValues[2]
                if (parsed != null && parsed >= 100L) {
                    val isToman = unit.contains("تومان") || unit.contains("تومن") ||
                        unit.equals("IRT", ignoreCase = true)
                    return toRialAndToman(parsed, isToman)
                }
            }
        }

        // 3. Fallback: first plausible numeric amount on a non-balance, non-account line
        for (line in lines) {
            if (balancePrefixes.any { line.contains(it, ignoreCase = true) }) continue
            if (accountOrCardPrefixes.any { line.startsWith(it) }) continue
            val match = genericNumberRegex.find(line)
            if (match != null) {
                val parsed = parseLongAmount(match.groupValues[1])
                if (parsed != null && parsed in 1000L..99_999_999_999L) {
                    return toRialAndToman(parsed, isBodyToman)
                }
            }
        }

        return Triple(null, null, false)
    }

    private fun parseLongAmount(raw: String): Long? {
        val digits = raw.replace(",", "")
        // Skip 16-digit card numbers or very long tracking IDs
        if (digits.length > 12) return null
        return digits.toLongOrNull()
    }

    private fun toRialAndToman(value: Long, isToman: Boolean): Triple<Long?, Long?, Boolean> {
        return if (isToman) {
            Triple(value * 10L, value, true)
        } else {
            Triple(value, value / 10L, false)
        }
    }
}
