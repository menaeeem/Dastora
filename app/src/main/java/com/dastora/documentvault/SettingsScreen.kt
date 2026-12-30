package com.dastora.documentvault

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

// Yahan apni email likhein
private const val CONTACT_EMAIL = "me.naeeem@gmail.com"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    currentTheme: AppTheme,
    onThemeChange: (AppTheme) -> Unit,
    onChangePin: () -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("dastora_lock", Context.MODE_PRIVATE) }
    var fingerprintOn by remember { mutableStateOf(prefs.getBoolean("fingerprint_enabled", true)) }
    var showThemeDialog by remember { mutableStateOf(false) }
    val storeLink = "https://play.google.com/store/apps/details?id=${context.packageName}"

    fun open(intent: Intent) {
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "No app found for this action.", Toast.LENGTH_SHORT).show()
        }
    }

    fun openStore() = open(Intent(Intent.ACTION_VIEW, Uri.parse(storeLink)))

    fun setFingerprint(value: Boolean) {
        fingerprintOn = value
        prefs.edit().putBoolean("fingerprint_enabled", value).apply()
    }

    BackHandler(onBack = onBack)

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(4.dp)
        ) {
            Section("Security & Vault Lock") {
                SettingRow(Icons.Outlined.Lock, "Set Password (6-Digit PIN)", "Active •••••• (PIN lock is on)") {
                    Icon(Icons.Outlined.CheckCircle, "Active", tint = MaterialTheme.colorScheme.primary)
                }
                HorizontalDivider()
                SettingRow(Icons.Outlined.LockReset, "Reset Password (6-Digit PIN)", "Change your 6-digit PIN", onChangePin)
                HorizontalDivider()
                SettingRow(
                    Icons.Outlined.Fingerprint,
                    "Use Fingerprint",
                    if (fingerprintOn) "Enabled: unlock vault with fingerprint" else "Disabled: unlock with PIN only",
                    onClick = { setFingerprint(!fingerprintOn) }
                ) {
                    Switch(checked = fingerprintOn, onCheckedChange = { setFingerprint(it) })
                }
            }

            Section("Appearance") {
                SettingRow(
                    Icons.Outlined.Palette,
                    "App Theme",
                    currentTheme.name.lowercase().replaceFirstChar { it.uppercase() },
                    { showThemeDialog = true }
                )
            }

            Section("Backup") {
                SettingRow(Icons.Outlined.CloudUpload, "Backup Documents", "Save a password-protected copy", onBackup)
                HorizontalDivider()
                SettingRow(Icons.Outlined.Restore, "Restore Documents", "Bring back files from a backup", onRestore)
            }

            Section("Help & Support") {
                SettingRow(Icons.Outlined.Email, "Contact & Support", CONTACT_EMAIL, {
                    open(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$CONTACT_EMAIL")))
                })
                HorizontalDivider()
                SettingRow(Icons.Outlined.Share, "Share App", "Invite friends to secure their files", {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "Try Dastora Document Vault: $storeLink")
                    }
                    open(Intent.createChooser(send, "Share App"))
                })
                HorizontalDivider()
                SettingRow(Icons.Outlined.StarOutline, "Rate Us", "Leave a review", { openStore() })
                HorizontalDivider()
                SettingRow(Icons.Outlined.SystemUpdate, "Check for Updates", "Open the Play Store page", { openStore() })
            }
        }
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text("App Theme") },
            text = {
                Column {
                    AppTheme.entries.forEach { theme ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onThemeChange(theme)
                                    showThemeDialog = false
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = currentTheme == theme,
                                onClick = {
                                    onThemeChange(theme)
                                    showThemeDialog = false
                                }
                            )
                            Text(theme.name.lowercase().replaceFirstChar { it.uppercase() })
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
    )
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        content = content
    )
    Spacer(Modifier.height(20.dp))
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
    }
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 14.dp)
        ) {
            Text(title, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        trailing()
    }
}