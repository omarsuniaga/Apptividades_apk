package com.example.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.ApptividadesTheme
import com.example.ui.theme.ApptividadesThemeDefaults

/** Opened by Health Connect to explain the use of the readings. Shows no personal data. */
class HealthPrivacyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ApptividadesTheme {
                val colors = ApptividadesThemeDefaults.colors
                Column(
                    modifier = Modifier.fillMaxSize().background(colors.ground).systemBarsPadding().padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(stringResource(R.string.health_title), style = MaterialTheme.typography.headlineMedium, color = colors.ink)
                    Text(stringResource(R.string.health_privacy_full), style = MaterialTheme.typography.bodyLarge, color = colors.ink)
                }
            }
        }
    }
}
