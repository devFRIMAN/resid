package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.data.local.AppDatabase
import com.example.data.network.WebhookClient
import com.example.data.preferences.SettingsDataStore
import com.example.data.repository.ResidBanRepository
import com.example.ui.ResidBanApp
import com.example.ui.theme.ResidBanTheme
import com.example.ui.viewmodel.ResidBanViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: ResidBanViewModel by viewModels {
        val db = AppDatabase.getInstance(applicationContext)
        val settingsDataStore = SettingsDataStore(applicationContext)
        val webhookClient = WebhookClient()
        val repository = ResidBanRepository(
            smsLogDao = db.smsLogDao(),
            orderDao = db.orderDao(),
            settingsDataStore = settingsDataStore,
            webhookClient = webhookClient
        )
        ResidBanViewModel.Factory(repository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (savedInstanceState == null) {
            handleShareIntent(intent)
        }

        setContent {
            ResidBanTheme {
                ResidBanApp(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShareIntent(intent)
    }

    private fun handleShareIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
            val sharedSubject = intent.getStringExtra(Intent.EXTRA_SUBJECT)
            viewModel.handleIncomingSharedText(
                subject = sharedSubject,
                sharedText = sharedText
            )
        }
    }
}
