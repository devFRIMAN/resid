package com.example.banklistener

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

class SmsReceiver : BroadcastReceiver() {

    private val webhookUrl = "https://your-domain.com/api/sms"
    private val secretKey = "MY_SUPER_SECRET_KEY"

    private val iranianBankKeywords = listOf(
        "melli", "بانک ملی", "bmi",
        "mellat", "بانک ملت", "98200033",
        "tejarat", "تجارت",
        "saderat", "صادرات", "bsi",
        "sepah", "سپه",
        "pasargad", "پاسارگاد", "bpi",
        "saman", "سامان",
        "parsian", "پارسیان",
        "keshavarzi", "کشاورزی",
        "maskan", "مسکن",
        "refah", "رفاه",
        "shahr", "شهر",
        "ayandeh", "آینده",
        "dey", "دی",
        "sina", "سینا",
        "karafarin", "کارآفرین",
        "enbank", "اقتصاد نوین",
        "sarmayeh", "سرمایه",
        "gardeshgari", "گردشگری",
        "iranzamin", "ایران زمین",
        "postbank", "پست بانک",
        "ttbank", "توسعه تعاون",
        "qmb", "مهر ایران",
        "resalat", "رسالت",
        "blu", "بلو", "بلوبانک"
    )

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        for (sms in messages) {
            val sender = sms.originatingAddress ?: ""
            val body = sms.messageBody ?: ""

            val combinedLower = (sender + " " + body).lowercase()
            val isBankSms = iranianBankKeywords.any { combinedLower.contains(it.lowercase()) }
            val isDeposit = body.contains("واریز") || body.contains("افزایش") || body.contains("+")

            if (isBankSms && isDeposit) {
                sendToBotWebhook(sender, body)
            }
        }
    }

    private fun sendToBotWebhook(sender: String, body: String) {
        Thread {
            try {
                val url = URL(webhookUrl)
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                conn.setRequestProperty("X-Secret-Key", secretKey)
                conn.doOutput = true

                val json = JSONObject()
                json.put("sender", sender)
                json.put("body", body)

                OutputStreamWriter(conn.outputStream).use { it.write(json.toString()) }
                conn.responseCode
                conn.disconnect()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }.start()
    }
}
