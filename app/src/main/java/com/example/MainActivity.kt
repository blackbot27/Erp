package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.MerchaiDatabase
import com.example.data.preferences.UserPreferences
import com.example.data.repository.ErpRepository
import com.example.data.repository.PlaceholderAiRepository
import com.example.ui.MerchaiApp
import com.example.ui.MerchaiViewModel
import com.example.ui.MerchaiViewModelFactory

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val db = MerchaiDatabase.getInstance(applicationContext)
        val repo = ErpRepository(db)
        val aiRepo = PlaceholderAiRepository(db)
        val prefs = UserPreferences(applicationContext)

        setContent {
            val viewModel: MerchaiViewModel = viewModel(
                factory = MerchaiViewModelFactory(repo, aiRepo, prefs)
            )
            MerchaiApp(viewModel = viewModel)
        }
    }
}
