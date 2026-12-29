package com.dastora.documentvault

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
private fun LogoHeader() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 16.dp), // Adjust vertical padding as needed
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        DastoraLogo(modifier = Modifier.size(45.dp))

        Column {
            Text(
                text = "Dastora",
                color = Color(0xFF0288D1),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "DOCUMENT VAULT",
                color = Color(0xFF6A7B86),
                fontSize = 10.sp,
                letterSpacing = 2.2.sp
            )
        }
    }
}
@Composable
fun SettingsScreen(
    currentTheme: AppTheme,
    onThemeChange: (AppTheme) -> Unit,
    onChangePin: () -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background), // Optional: ensures background fills screen
        verticalArrangement = Arrangement.Top, // 👈 Changed from Center to Top
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. Logo is now pinned to the top
        LogoHeader()

        // The rest of the content gets its own padding
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp), // 👈 Apply horizontal padding here instead
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center // Centers the settings forms in the remaining space
        ) {
            Text(
                text = "Dastora Settings",
                style = MaterialTheme.typography.headlineSmall
            )

            Spacer(modifier = Modifier.height(24.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "App Theme",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        AppTheme.entries.forEach { theme ->
                            FilterChip(
                                selected = currentTheme == theme,
                                onClick = { onThemeChange(theme) },
                                label = {
                                    Text(
                                        when (theme) {
                                            AppTheme.SYSTEM -> "System"
                                            AppTheme.LIGHT -> "Light"
                                            AppTheme.DARK -> "Dark"
                                        }
                                    )
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Button(onClick = onChangePin, modifier = Modifier.fillMaxWidth()) {
                Text("Change PIN")
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(onClick = onBackup, modifier = Modifier.fillMaxWidth()) {
                Text("Backup Documents")
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(onClick = onRestore, modifier = Modifier.fillMaxWidth()) {
                Text("Restore Documents")
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                Text("Back")
            }
        }
    }
}