package com.example.banklistener

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private val smsPermissionCode = 100

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val statusText = TextView(this).apply {
            text = "شنودگر پیامک بانکی فعال است.\nفقط پیامک‌های واریز بانک‌های ایرانی به ربات ارسال می‌شوند.\nلطفاً دسترسی پیامک را تایید کنید."
            textSize = 17f
            setPadding(48, 96, 48, 48)
        }
        setContentView(statusText)

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECEIVE_SMS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.RECEIVE_SMS),
                smsPermissionCode
            )
        }
    }
}
