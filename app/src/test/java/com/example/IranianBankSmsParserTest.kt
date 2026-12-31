package com.example

import com.example.domain.IranianBankSmsParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IranianBankSmsParserTest {

    @Test
    fun parsesMellatRialDepositAndConvertsToToman() {
        val result = IranianBankSmsParser.parse(
            sender = "98200033",
            body = "بانک ملت\nواریز: 2,500,140 ریال\nحساب: 123456\nمانده: 18,400,000 ریال"
        )
        assertTrue(result.shouldForwardToBot)
        assertEquals("ملت", result.matchedBankName)
        assertEquals(2_500_140L, result.amountRial)
        assertEquals(250_014L, result.amountToman)
    }

    @Test
    fun parsesBluBankPersianDigitsTomanDeposit() {
        val result = IranianBankSmsParser.parse(
            sender = "BluBank",
            body = "بلوبانک\n۲۵۰,۳۲۰ تومان به حساب شما واریز شد."
        )
        assertTrue(result.shouldForwardToBot)
        assertEquals("بلوبانک", result.matchedBankName)
        assertEquals(250_320L, result.amountToman)
        assertEquals(2_503_200L, result.amountRial)
    }

    @Test
    fun rejectsWithdrawalSms() {
        val result = IranianBankSmsParser.parse(
            sender = "BankMelli",
            body = "بانک ملی\nبرداشت: 1,500,000 ریال\nمانده: 4,000,000 ریال"
        )
        assertTrue(result.isBankSms)
        assertTrue(result.isWithdrawalOnly)
        assertFalse(result.shouldForwardToBot)
    }

    @Test
    fun rejectsPersonalAndPromotionalSms() {
        val result = IranianBankSmsParser.parse(
            sender = "+989121234567",
            body = "سلام خوبی؟ فردا ساعت ۵ واریزت رو انجام میدم"
        )
        assertFalse(result.isBankSms)
        assertFalse(result.shouldForwardToBot)
    }
}
