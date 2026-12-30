package com.dastora.documentvault

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.CardDefaults.cardColors
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.content.edit
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.dastora.documentvault.ui.theme.DastoraTheme
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.UUID

private val CATEGORIES = listOf(
    "All", "Favorites", "Expiring Soon", "Expired", "General", "Identity", "Education", "Bank", "Property", "Other"
)

private val SORT_OPTIONS = listOf(
    "Newest First", "Oldest First", "Name A–Z", "Name Z–A"
)

data class DocumentItem(
    val id: String,
    val name: String,
    val category: String,
    val fileName: String,
    val expiryDate: Long? = null,
    val isFavorite: Boolean = false
)

class MainActivity : FragmentActivity() {
    override fun startActivityForResult(intent: Intent, requestCode: Int, options: Bundle?) {
        val safeRequestCode = if (requestCode != -1 && (requestCode and 0xFFFF0000.toInt()) != 0) {
            requestCode and 0xFFFF
        } else {
            requestCode
        }
        super.startActivityForResult(intent, safeRequestCode, options)
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001)
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (activityResultRegistry.dispatchResult(requestCode, resultCode, data)) return
        for (i in 0..0x7fff) {
            val candidateRc = (i shl 16) or (requestCode and 0xFFFF)
            if (activityResultRegistry.dispatchResult(candidateRc, resultCode, data)) return
        }
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        requestNotificationPermission()
        setContent {
            DocumentVaultApp()
        }
    }
}

@Composable
fun DocumentVaultApp() {
    val context = LocalContext.current
    val themePreferences = remember { ThemePreferences(context) }
    val currentTheme by themePreferences.themeFlow.collectAsState(initial = AppTheme.SYSTEM)
    val coroutineScope = rememberCoroutineScope()
    var showWelcome by rememberSaveable { mutableStateOf(true) }

    DastoraTheme(appTheme = currentTheme) {
        AppBackground(currentTheme)  {
            if (showWelcome) {
                WelcomeScreen(onFinished = { showWelcome = false })
            } else {
                DocumentVaultAppContent(
                    currentTheme = currentTheme,
                    onThemeChange = { newTheme ->
                        coroutineScope.launch {
                            themePreferences.saveTheme(newTheme)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun LogoHeader(onSettingsClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DastoraLogo(modifier = Modifier.size(45.dp))
            Column {
                Text(
                    text = "Dastora",
                    color = Color(0xFF0288D1),
                    fontSize = 20.sp,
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
        IconButton(onClick = onSettingsClick) {
            Text(text = "⚙", fontSize = 22.sp, color = Color(0xFF6A7B86))
        }
    }
}

@Composable
private fun FooterItem(
    symbol: String,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clickable { onClick() }
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = symbol, fontSize = 22.sp, color = tint)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = label, fontSize = 11.sp, color = tint, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun DocumentVaultAppContent(
    currentTheme: AppTheme,
    onThemeChange: (AppTheme) -> Unit
) {
    val context = LocalContext.current
    var scannedPdfUri by remember { mutableStateOf<Uri?>(null) }
    var scannedPdfName by remember { mutableStateOf("") }
    var scannedPageUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    val documents = remember { mutableStateListOf<DocumentItem>().apply { addAll(loadDocuments(context)) } }

    LaunchedEffect(Unit) {
        documents.forEach { doc ->
            doc.expiryDate?.let { date ->
                ExpiryReminderScheduler.schedule(context, doc.name, doc.fileName, date)
            }
        }
    }

    val scannerOptions = remember {
        GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)
            .setPageLimit(10)
            .setResultFormats(
                GmsDocumentScannerOptions.RESULT_FORMAT_JPEG,
                GmsDocumentScannerOptions.RESULT_FORMAT_PDF
            )
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .build()
    }

    val scanner = remember { GmsDocumentScanning.getClient(scannerOptions) }

    val scannerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val scanResult = GmsDocumentScanningResult.fromActivityResultIntent(result.data)
            val pdfUri = scanResult?.pdf?.uri
            val pageUris = scanResult?.pages?.map { it.imageUri }.orEmpty()
            if (pdfUri != null || pageUris.isNotEmpty()) {
                scannedPdfUri = pdfUri
                scannedPageUris = pageUris
                scannedPdfName = ""
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    val lockManager = remember { AppLockManager(context) }
    var isUnlocked by remember { mutableStateOf(false) }
    var externalScreenOpen by remember { mutableStateOf(false) }
    var leftAt by remember { mutableStateOf(0L) }

    DisposableEffect(lifecycleOwner, lockManager) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                if (externalScreenOpen) {
                    leftAt = android.os.SystemClock.elapsedRealtime()
                } else if (lockManager.isPinSet()) {
                    isUnlocked = false
                }
            }
            if (event == Lifecycle.Event.ON_RESUME) {
                val away = android.os.SystemClock.elapsedRealtime() - leftAt
                if (leftAt > 0L && away > 3 * 60 * 1000L && lockManager.isPinSet()) {
                    isUnlocked = false
                }
                externalScreenOpen = false
                leftAt = 0L
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val customCategories = remember { mutableStateListOf<String>().apply { addAll(loadCustomCategories(context)) } }
    val selectableCategories = remember(customCategories.toList()) {
        CATEGORIES.filter { it != "All" && it != "Favorites" && it != "Expiring Soon" && it != "Expired" } + customCategories
    }
    var addCategoryExpanded by remember { mutableStateOf(false) }
    var editCategoryExpanded by remember { mutableStateOf(false) }
    var showDialog by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showCategories by remember { mutableStateOf(false) }
    var showChangePin by remember { mutableStateOf(false) }
    var selectedImage by remember { mutableStateOf<File?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var selectedSortOption by remember { mutableStateOf("Newest First") }
    var sortDropdownExpanded by remember { mutableStateOf(false) }
    var pendingUri by remember { mutableStateOf<Uri?>(null) }
    var documentName by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("General") }
    var expiryDate by remember { mutableStateOf<Long?>(null) }
    var editExpiryDate by remember { mutableStateOf<Long?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showEditDatePicker by remember { mutableStateOf(false) }
    var documentToDelete by remember { mutableStateOf<DocumentItem?>(null) }
    var documentToEdit by remember { mutableStateOf<DocumentItem?>(null) }
    var documentForDetails by remember { mutableStateOf<DocumentItem?>(null) }
    var editDocumentName by remember { mutableStateOf("") }
    var editCategory by remember { mutableStateOf("") }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var pendingRestoreItems by remember { mutableStateOf<List<DocumentItem>?>(null) }

    var showBackupPasswordDialog by remember { mutableStateOf(false) }
    var backupTargetUri by remember { mutableStateOf<Uri?>(null) }
    var backupPassword by remember { mutableStateOf("") }
    var showRestorePasswordDialog by remember { mutableStateOf(false) }
    var restorePassword by remember { mutableStateOf("") }
    var restorePasswordForRestore by remember { mutableStateOf("") }

    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) {
            backupTargetUri = uri
            backupPassword = ""
            showBackupPasswordDialog = true
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                val inputBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw IOException("Cannot read backup file")
                if (BackupCrypto.isEncrypted(inputBytes)) {
                    pendingRestoreUri = uri
                    restorePassword = ""
                    showRestorePasswordDialog = true
                } else {
                    val items = validateAndParseBackup(context, uri)
                    if (items != null) {
                        restorePasswordForRestore = restorePassword
                        pendingRestoreItems = items
                    } else {
                        Toast.makeText(context, "Invalid backup file", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Cannot read backup: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            pendingUri = uri
            documentName = getDisplayName(context, uri).substringBeforeLast(".", getDisplayName(context, uri))
            showDialog = true
        }
    }

    if (!isUnlocked) {
        PinLockScreen(
            isFirstSetup = !lockManager.isPinSet(),
            onBiometricAccepted = { isUnlocked = true },
            onPinAccepted = { enteredPin ->
                val accepted = if (lockManager.isPinSet()) lockManager.verifyPin(enteredPin) else {
                    lockManager.savePin(enteredPin); true
                }
                if (accepted) isUnlocked = true
                accepted
            }
        )
        return
    }

    if (selectedImage != null) {
        ImageViewerScreen(imageFile = selectedImage!!, onBack = { selectedImage = null })
        return
    }

    if (showChangePin) {
        ChangePinScreen(lockManager = lockManager, onBack = { showChangePin = false })
        return
    }

    if (showSettings) {
        SettingsScreen(
            currentTheme = currentTheme,
            onThemeChange = onThemeChange,
            onChangePin = { showChangePin = true },
            onBackup = { backupLauncher.launch("dastora_backup.zip") },
            onRestore = { restoreLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
            onBack = { showSettings = false }
        )
        return
    }

    if (showCategories) {
        CategoriesScreen(
            customCategories = customCategories,
            onSelect = { selectedCat ->
                selectedCategory = selectedCat
                showCategories = false
            },
            onHome = { showCategories = false },
            onScan = {
                showCategories = false
                val activity = context as? Activity
                if (activity != null) {
                    scanner.getStartScanIntent(activity)
                        .addOnSuccessListener { sender ->
                            externalScreenOpen = true
                            scannerLauncher.launch(IntentSenderRequest.Builder(sender).build())
                        }
                        .addOnFailureListener { e ->
                            Toast.makeText(context, "Scanner could not start: ${e.message}", Toast.LENGTH_LONG).show()
                        }
                }
            },
            onSettings = {
                showCategories = false
                showSettings = true
            }
        )
        return
    }

    if (documentForDetails != null) {
        DocumentDetailsScreen(
            doc = documentForDetails!!,
            onOpen = {
                val doc = documentForDetails!!
                val file = File(File(context.filesDir, "documents"), doc.fileName)
                val extension = doc.fileName.substringAfterLast(".", "").lowercase()
                if (extension in listOf("jpg", "jpeg", "png", "webp", "bmp")) selectedImage = file
                else openDocument(context, doc)
            },
            onShare = { shareDocument(context, documentForDetails!!) },
            onBack = { documentForDetails = null }
        )
        return
    }

    if (scannedPdfUri != null || scannedPageUris.isNotEmpty()) {
        fun closeScan() {
            scannedPdfUri = null
            scannedPdfName = ""
            scannedPageUris = emptyList()
        }

        fun saveScan(asJpg: Boolean) {
            if (scannedPdfName.isBlank()) {
                Toast.makeText(context, "Please enter a document name.", Toast.LENGTH_SHORT).show()
                return
            }
            val sources = if (asJpg) scannedPageUris else listOfNotNull(scannedPdfUri)
            if (sources.isEmpty()) {
                Toast.makeText(context, "No scanned file found.", Toast.LENGTH_SHORT).show()
                return
            }
            try {
                val folder = File(context.filesDir, "documents")
                if (!folder.exists()) folder.mkdirs()
                val stamp = System.currentTimeMillis()
                val extension = if (asJpg) "jpg" else "pdf"

                sources.forEachIndexed { i, source ->
                    val fileName = "scan_${stamp}_$i.$extension"
                    context.contentResolver.openInputStream(source)?.use { input ->
                        File(folder, fileName).outputStream().use { output -> input.copyTo(output) }
                    } ?: throw IOException("Could not read scan")

                    val pageLabel = if (sources.size > 1) " - Page ${i + 1}" else ""
                    documents.add(
                        0,
                        DocumentItem(
                            id = UUID.randomUUID().toString(),
                            name = scannedPdfName.trim() + pageLabel,
                            category = "Scanned",
                            fileName = fileName
                        )
                    )
                }
                saveDocuments(context, documents)
                closeScan()
                Toast.makeText(context, "Saved successfully!", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Save failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }

        AlertDialog(
            onDismissRequest = { closeScan() },
            title = { Text("Save scanned document") },
            text = {
                OutlinedTextField(
                    value = scannedPdfName,
                    onValueChange = { scannedPdfName = it },
                    label = { Text("Document name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Row {
                    TextButton(onClick = { saveScan(asJpg = false) }) { Text("Save PDF") }
                    TextButton(onClick = { saveScan(asJpg = true) }) { Text("Save JPG") }
                }
            },
            dismissButton = {
                TextButton(onClick = { closeScan() }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { LogoHeader(onSettingsClick = { showSettings = true }) },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp,
                shadowElevation = 8.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween  // ✅ Ye change hua
                ) {
                    // Left: Home + Categories + Add
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        FooterItem(
                            symbol = "🏠",
                            label = "Home",
                            tint = MaterialTheme.colorScheme.primary,
                            onClick = { selectedCategory = "All"; searchQuery = ""; showCategories = false }
                        )
                        FooterItem(
                            symbol = "▦",
                            label = "Categories",
                            tint = MaterialTheme.colorScheme.primary,
                            onClick = { showCategories = true }
                        )
                        FooterItem(
                            symbol = "＋",
                            label = "Add",
                            tint = MaterialTheme.colorScheme.primary,
                            onClick = { externalScreenOpen = true; picker.launch("*/*") }
                        )
                    }

                    // Middle: Camera scan
                    FloatingActionButton(
                        onClick = {
                            val activity = context as? Activity
                            if (activity != null) {
                                scanner.getStartScanIntent(activity)
                                    .addOnSuccessListener { sender ->
                                        externalScreenOpen = true
                                        scannerLauncher.launch(IntentSenderRequest.Builder(sender).build())
                                    }
                                    .addOnFailureListener { e ->
                                        Toast.makeText(context, "Scanner could not start: ${e.message}", Toast.LENGTH_LONG).show()
                                    }
                            }
                        },
                        shape = CircleShape,
                        containerColor = Color(0xFF00A86B),
                        contentColor = Color.White,
                        modifier = Modifier.size(54.dp)
                    ) {
                        Text("📷", fontSize = 28.sp)
                    }

                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search documents...") },
                leadingIcon = { Text("🔍", fontSize = 16.sp) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedBorderColor = Color.Transparent,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedContainerColor = MaterialTheme.colorScheme.surface
                ),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Sort by:", style = MaterialTheme.typography.titleSmall)
                @OptIn(ExperimentalMaterial3Api::class)
                ExposedDropdownMenuBox(
                    expanded = sortDropdownExpanded,
                    onExpandedChange = { sortDropdownExpanded = !sortDropdownExpanded }
                ) {
                    OutlinedButton(
                        onClick = { sortDropdownExpanded = !sortDropdownExpanded },
                        modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                    ) {
                        Text(selectedSortOption, fontSize = 12.sp)
                    }
                    ExposedDropdownMenu(
                        expanded = sortDropdownExpanded,
                        onDismissRequest = { sortDropdownExpanded = false }
                    ) {
                        SORT_OPTIONS.forEach { sortOption ->
                            DropdownMenuItem(
                                text = {
                                    Text(if (selectedSortOption == sortOption) "✓ $sortOption" else sortOption)
                                },
                                onClick = {
                                    selectedSortOption = sortOption
                                    sortDropdownExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                (CATEGORIES + customCategories).distinct().forEach { categoryName ->
                    FilterChip(
                        selected = selectedCategory == categoryName,
                        onClick = { selectedCategory = categoryName },
                        label = { Text(categoryName) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            val now = System.currentTimeMillis()
            val thirtyDaysInMillis = 30L * 24 * 60 * 60 * 1000
            val docsFolder = remember(context) { File(context.filesDir, "documents") }

            val sortedAndFilteredDocuments = remember(
                documents.toList(),
                searchQuery,
                selectedCategory,
                selectedSortOption
            ) {
                val filtered = documents.filter { doc: DocumentItem ->
                    val matchesSearch = doc.name.contains(searchQuery, ignoreCase = true)
                    val matchesCategory = when (selectedCategory) {
                        "All" -> true
                        "Favorites" -> doc.isFavorite
                        "Expired" -> doc.expiryDate != null && doc.expiryDate < now
                        "Expiring Soon" -> doc.expiryDate != null && doc.expiryDate >= now && (doc.expiryDate - now) <= thirtyDaysInMillis
                        else -> doc.category.equals(selectedCategory, ignoreCase = true)
                    }
                    matchesSearch && matchesCategory
                }
                when (selectedSortOption) {
                    "Newest First" -> filtered.sortedByDescending { File(docsFolder, it.fileName).lastModified() }
                    "Oldest First" -> filtered.sortedBy { File(docsFolder, it.fileName).lastModified() }
                    "Name A–Z" -> filtered.sortedBy { it.name.lowercase() }
                    "Name Z–A" -> filtered.sortedByDescending { it.name.lowercase() }
                    else -> filtered
                }
            }

            val totalDocuments = documents.size
            val expiredCount = documents.count { it.expiryDate != null && it.expiryDate < now }
            val expiringSoonCount = documents.count { it.expiryDate != null && it.expiryDate >= now && (it.expiryDate - now) <= thirtyDaysInMillis }
            val validCount = documents.count { it.expiryDate != null && (it.expiryDate - now) > thirtyDaysInMillis }

            val expiredPercentage = if (totalDocuments > 0) expiredCount * 100f / totalDocuments else 0f
            val expiringSoonPercentage = if (totalDocuments > 0) expiringSoonCount * 100f / totalDocuments else 0f
            val validPercentage = if (totalDocuments > 0) validCount * 100f / totalDocuments else 0f

            var selectedExpiryFilter by remember { mutableStateOf("All") }
            val expiryFilteredDocuments = remember(sortedAndFilteredDocuments, selectedExpiryFilter) {
                sortedAndFilteredDocuments.filter { doc ->
                    when (selectedExpiryFilter) {
                        "Expired" -> doc.expiryDate != null && doc.expiryDate < now
                        "Expiring Soon" -> doc.expiryDate != null && doc.expiryDate >= now && (doc.expiryDate - now) <= thirtyDaysInMillis
                        "Valid" -> doc.expiryDate != null && (doc.expiryDate - now) > thirtyDaysInMillis
                        else -> true
                    }
                }
            }

            if (expiryFilteredDocuments.isEmpty()) {
                val emptyMessage = when {
                    documents.isEmpty() -> "No documents saved yet."
                    selectedExpiryFilter == "Expired" -> "No expired documents found."
                    selectedExpiryFilter == "Expiring Soon" -> "No documents expiring soon."
                    selectedExpiryFilter == "Valid" -> "No valid documents found."
                    else -> "No documents match your search or filters."
                }
                Text(text = emptyMessage, style = MaterialTheme.typography.bodyLarge)
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item(key = "dashboard") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ExpiryDashboardCard(
                                    title = "Total Documents",
                                    count = totalDocuments,
                                    percentage = if (totalDocuments > 0) 100f else 0f,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f),
                                    selectedExpiryFilter = selectedExpiryFilter,
                                    onClick = { selectedExpiryFilter = "All" }
                                )
                                ExpiryDashboardCard(
                                    title = "Expired",
                                    count = expiredCount,
                                    percentage = expiredPercentage,
                                    color = Color.Red,
                                    modifier = Modifier.weight(1f),
                                    selectedExpiryFilter = selectedExpiryFilter,
                                    onClick = { selectedExpiryFilter = "Expired" }
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ExpiryDashboardCard(
                                    title = "Expiring Soon",
                                    count = expiringSoonCount,
                                    percentage = expiringSoonPercentage,
                                    color = Color(0xFFFF9800),
                                    modifier = Modifier.weight(1f),
                                    selectedExpiryFilter = selectedExpiryFilter,
                                    onClick = { selectedExpiryFilter = "Expiring Soon" }
                                )
                                ExpiryDashboardCard(
                                    title = "Valid",
                                    count = validCount,
                                    percentage = validPercentage,
                                    color = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.weight(1f),
                                    selectedExpiryFilter = selectedExpiryFilter,
                                    onClick = { selectedExpiryFilter = "Valid" }
                                )
                            }
                            ExpiryStatusChart(
                                expiredCount = expiredCount,
                                expiringSoonCount = expiringSoonCount,
                                validCount = validCount
                            )
                        }
                    }
                    item(key = "recent_documents_heading") {
                        val recentDocuments = getRecentlyOpened(context)
                        if (recentDocuments.isNotEmpty()) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Recently Opened",
                                    style = MaterialTheme.typography.titleLarge
                                )
                                recentDocuments.take(5).forEach { recent ->
                                    val recentDoc = documents.firstOrNull { it.fileName == recent.first }
                                    if (recentDoc != null) {
                                        TextButton(onClick = { openDocument(context, recentDoc) }) {
                                            Text(recentDoc.name)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    items(expiryFilteredDocuments, key = { it.id }) { doc ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = doc.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = {
                                            val index = documents.indexOfFirst { it.id == doc.id }
                                            if (index != -1) {
                                                documents[index] = doc.copy(isFavorite = !doc.isFavorite)
                                                saveDocuments(context, documents)
                                            }
                                        }
                                    ) {
                                        Text(
                                            text = if (doc.isFavorite) "★" else "☆",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = if (doc.isFavorite) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                Text("Category: ${doc.category}")
                                val expiryDate = doc.expiryDate
                                if (expiryDate != null) {
                                    val textColor = when {
                                        expiryDate < now -> Color.Red
                                        (expiryDate - now) <= thirtyDaysInMillis -> Color(0xFFFF9800)
                                        else -> MaterialTheme.colorScheme.tertiary
                                    }
                                    val statusText = when {
                                        expiryDate < now -> " — Expired"
                                        (expiryDate - now) <= thirtyDaysInMillis -> " — Expiring Soon"
                                        else -> " — Valid"
                                    }
                                    Text(
                                        text = "Expires: ${formatDate(expiryDate)}$statusText",
                                        color = textColor,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                } else {
                                    Text(
                                        text = "Expiry date not set",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = {
                                        val file = File(File(context.filesDir, "documents"), doc.fileName)
                                        val extension = doc.fileName.substringAfterLast(".", "").lowercase()
                                        if (extension in listOf("jpg", "jpeg", "png", "webp", "bmp")) selectedImage = file
                                        else openDocument(context, doc)
                                    }) { Text("Open") }
                                    TextButton(onClick = { documentForDetails = doc }) { Text("Details") }
                                    TextButton(onClick = { shareDocument(context, doc) }) { Text("Share") }
                                    TextButton(onClick = {
                                        documentToEdit = doc
                                        editDocumentName = doc.name
                                        editCategory = doc.category
                                        editExpiryDate = doc.expiryDate
                                    }) { Text("Edit") }
                                    TextButton(onClick = { documentToDelete = doc }) { Text("Delete") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // ---------- DIALOGS ----------
    if (showBackupPasswordDialog) {
        AlertDialog(
            onDismissRequest = {
                showBackupPasswordDialog = false
                backupPassword = ""
                backupTargetUri = null
            },
            title = { Text("Secure Backup") },
            text = {
                Column {
                    Text("Create a password with at least 8 characters.")
                    OutlinedTextField(
                        value = backupPassword,
                        onValueChange = { backupPassword = it },
                        label = { Text("Backup Password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (backupPassword.length >= 8 && backupTargetUri != null) {
                        val passChars = backupPassword.toCharArray()
                        performBackup(context, documents.toList(), backupTargetUri!!, passChars)
                        showBackupPasswordDialog = false
                        backupPassword = ""
                        backupTargetUri = null
                    } else {
                        Toast.makeText(context, "Password must be at least 8 characters", Toast.LENGTH_SHORT).show()
                    }
                }) { Text("Backup") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showBackupPasswordDialog = false
                    backupPassword = ""
                    backupTargetUri = null
                }) { Text("Cancel") }
            }
        )
    }

    if (showRestorePasswordDialog) {
        AlertDialog(
            onDismissRequest = {
                showRestorePasswordDialog = false
                restorePassword = ""
                pendingRestoreUri = null
            },
            title = { Text("Restore Secure Backup") },
            text = {
                Column {
                    Text("Enter the password used when creating this backup.")
                    OutlinedTextField(
                        value = restorePassword,
                        onValueChange = { restorePassword = it },
                        label = { Text("Backup Password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val uri = pendingRestoreUri
                    if (restorePassword.length >= 8 && uri != null) {
                        val passwordChars = restorePassword.toCharArray()
                        val items = validateAndParseBackup(context, uri, passwordChars)
                        showRestorePasswordDialog = false
                        if (items != null) {
                            restorePasswordForRestore = restorePassword
                            pendingRestoreItems = items
                        } else {
                            pendingRestoreUri = null
                            Toast.makeText(context, "Incorrect password or invalid backup", Toast.LENGTH_LONG).show()
                        }
                    } else {
                        Toast.makeText(context, "Enter a password of at least 8 characters", Toast.LENGTH_SHORT).show()
                    }
                }) { Text("Continue") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showRestorePasswordDialog = false
                    restorePassword = ""
                    pendingRestoreUri = null
                }) { Text("Cancel") }
            }
        )
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false; pendingUri = null },
            title = { Text("Save Document") },
            text = {
                Column {
                    OutlinedTextField(
                        value = documentName,
                        onValueChange = { documentName = it },
                        label = { Text("Document Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    @OptIn(ExperimentalMaterial3Api::class)
                    ExposedDropdownMenuBox(
                        expanded = addCategoryExpanded,
                        onExpandedChange = { addCategoryExpanded = !addCategoryExpanded },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = category,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Category") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = addCategoryExpanded) },
                            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(
                            expanded = addCategoryExpanded,
                            onDismissRequest = { addCategoryExpanded = false }
                        ) {
                            selectableCategories.forEach { categoryName ->
                                DropdownMenuItem(
                                    text = { Text(categoryName) },
                                    onClick = {
                                        category = categoryName
                                        addCategoryExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = expiryDate?.let { formatDate(it) } ?: "No Expiry Date",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Expiry Date (Optional)") },
                        trailingIcon = {
                            Row {
                                if (expiryDate != null) {
                                    TextButton(onClick = { expiryDate = null }) { Text("Clear") }
                                }
                                TextButton(onClick = { showDatePicker = true }) { Text("Pick") }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = documentName.isNotBlank() && pendingUri != null,
                    onClick = {
                        try {
                            val uri = pendingUri ?: throw IOException("No file selected")
                            val savedFileName = copyToPrivateStorage(context, uri)

                            val item = DocumentItem(
                                id = UUID.randomUUID().toString(),
                                name = documentName.trim(),
                                category = category.trim().ifBlank { "General" },
                                fileName = savedFileName,
                                expiryDate = expiryDate
                            )

                            documents.add(item)
                            saveDocuments(context, documents)

                            item.expiryDate?.let { date ->
                                ExpiryReminderScheduler.schedule(context, item.name, item.fileName, date)
                            }

                            showDialog = false
                            pendingUri = null
                            documentName = ""
                            category = "General"
                            expiryDate = null

                            Toast.makeText(context, "Document saved successfully", Toast.LENGTH_SHORT).show()
                        } catch (e: Exception) {
                            Toast.makeText(context, "Could not save document: ${e.message}", Toast.LENGTH_LONG).show()
                        }
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false; pendingUri = null }) { Text("Cancel") }
            }
        )
    }

    if (documentToDelete != null) {
        AlertDialog(
            onDismissRequest = { documentToDelete = null },
            title = { Text("Delete Document?") },
            text = { Text("Are you sure you want to delete '${documentToDelete?.name}'?") },
            confirmButton = {
                TextButton(onClick = {
                    val doc = documentToDelete
                    if (doc != null) {
                        ExpiryReminderScheduler.cancel(context, doc.fileName)
                        File(File(context.filesDir, "documents"), doc.fileName).delete()
                        documents.removeAll { it.id == doc.id }
                        saveDocuments(context, documents)
                        Toast.makeText(context, "Document deleted", Toast.LENGTH_SHORT).show()
                    }
                    documentToDelete = null
                }) { Text("Yes") }
            },
            dismissButton = {
                TextButton(onClick = { documentToDelete = null }) { Text("No") }
            }
        )
    }

    if (documentToEdit != null) {
        AlertDialog(
            onDismissRequest = { documentToEdit = null },
            title = { Text("Edit Document") },
            text = {
                Column {
                    OutlinedTextField(
                        value = editDocumentName,
                        onValueChange = { editDocumentName = it },
                        label = { Text("Document Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    @OptIn(ExperimentalMaterial3Api::class)
                    ExposedDropdownMenuBox(
                        expanded = editCategoryExpanded,
                        onExpandedChange = { editCategoryExpanded = !editCategoryExpanded },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = editCategory,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Category") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = editCategoryExpanded) },
                            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(
                            expanded = editCategoryExpanded,
                            onDismissRequest = { editCategoryExpanded = false }
                        ) {
                            selectableCategories.forEach { categoryName ->
                                DropdownMenuItem(
                                    text = { Text(categoryName) },
                                    onClick = {
                                        editCategory = categoryName
                                        editCategoryExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = editExpiryDate?.let { formatDate(it) } ?: "No Expiry Date",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Expiry Date (Optional)") },
                        trailingIcon = {
                            Row {
                                if (editExpiryDate != null) {
                                    TextButton(onClick = { editExpiryDate = null }) { Text("Clear") }
                                }
                                TextButton(onClick = { showEditDatePicker = true }) { Text("Pick") }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = editDocumentName.isNotBlank(),
                    onClick = {
                        val target = documentToEdit
                        if (target != null) {
                            val index = documents.indexOfFirst { it.id == target.id }
                            if (index != -1) {
                                val updatedItem = target.copy(
                                    name = editDocumentName.trim(),
                                    category = editCategory.trim().ifBlank { "General" },
                                    expiryDate = editExpiryDate
                                )
                                documents[index] = updatedItem
                                saveDocuments(context, documents)

                                if (updatedItem.expiryDate != null) {
                                    ExpiryReminderScheduler.schedule(context, updatedItem.name, updatedItem.fileName, updatedItem.expiryDate!!)
                                } else {
                                    ExpiryReminderScheduler.cancel(context, updatedItem.fileName)
                                }

                                Toast.makeText(context, "Document updated", Toast.LENGTH_SHORT).show()
                            }
                        }
                        documentToEdit = null
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { documentToEdit = null }) { Text("Cancel") }
            }
        )
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = expiryDate ?: System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    expiryDate = datePickerState.selectedDateMillis
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showEditDatePicker) {
        val editDatePickerState = rememberDatePickerState(
            initialSelectedDateMillis = editExpiryDate ?: System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showEditDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    editExpiryDate = editDatePickerState.selectedDateMillis
                    showEditDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showEditDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = editDatePickerState)
        }
    }

    if (pendingRestoreItems != null && pendingRestoreUri != null) {
        AlertDialog(
            onDismissRequest = {
                pendingRestoreItems = null
                pendingRestoreUri = null
            },
            title = { Text("Restore Documents?") },
            text = {
                Text("Found ${pendingRestoreItems!!.size} document(s) in backup. Do you want to restore them into your vault?")
            },
            confirmButton = {
                TextButton(onClick = {
                    val uri = pendingRestoreUri
                    val items = pendingRestoreItems
                    if (uri != null && items != null) {
                        performRestore(
                            context,
                            documents,
                            uri,
                            items,
                            if (restorePasswordForRestore.isNotEmpty()) restorePasswordForRestore.toCharArray() else null
                        )
                        restorePasswordForRestore = ""
                        saveDocuments(context, documents)
                        documents.forEach { doc ->
                            doc.expiryDate?.let { date ->
                                ExpiryReminderScheduler.schedule(context, doc.name, doc.fileName, date)
                            }
                        }
                        Toast.makeText(context, "Documents restored successfully", Toast.LENGTH_SHORT).show()
                    }
                    pendingRestoreItems = null
                    pendingRestoreUri = null
                }) { Text("Restore") }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingRestoreItems = null
                    pendingRestoreUri = null
                }) { Text("Cancel") }
            }
        )
    }
}

// ==================== HELPER FUNCTIONS ====================

private fun performBackup(
    context: Context,
    documents: List<DocumentItem>,
    targetUri: Uri,
    password: CharArray
) {
    try {
        val zipOutput = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(zipOutput).use { zos ->
            val jsonArray = JSONArray()
            documents.forEach { doc ->
                val json = JSONObject()
                    .put("id", doc.id)
                    .put("name", doc.name)
                    .put("category", doc.category)
                    .put("fileName", doc.fileName)
                    .put("isFavorite", doc.isFavorite)
                if (doc.expiryDate != null) json.put("expiryDate", doc.expiryDate)
                jsonArray.put(json)
            }
            zos.putNextEntry(java.util.zip.ZipEntry("metadata.json"))
            zos.write(jsonArray.toString(2).toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            val docsFolder = File(context.filesDir, "documents")
            documents.forEach { doc ->
                val file = File(docsFolder, doc.fileName)
                if (file.isFile) {
                    zos.putNextEntry(java.util.zip.ZipEntry("files/${doc.fileName}"))
                    file.inputStream().use { input -> input.copyTo(zos) }
                    zos.closeEntry()
                }
            }
        }
        val zipBytes = zipOutput.toByteArray()
        val encryptedBytes = BackupCrypto.encrypt(zipBytes, password)
        context.contentResolver.openOutputStream(targetUri).use { out ->
            if (out == null) throw IOException("Cannot open backup location")
            out.write(encryptedBytes)
            out.flush()
        }
        Toast.makeText(context, "Secure backup created successfully", Toast.LENGTH_SHORT).show()
    } catch (e: Exception) {
        Toast.makeText(context, "Backup failed: ${e.message}", Toast.LENGTH_LONG).show()
    } finally {
        password.fill('\u0000')
    }
}

private fun validateAndParseBackup(
    context: Context,
    backupUri: Uri,
    password: CharArray? = null
): List<DocumentItem>? {
    return try {
        val backupBytes = context.contentResolver.openInputStream(backupUri)?.use { it.readBytes() } ?: return null
        val zipBytes = if (BackupCrypto.isEncrypted(backupBytes)) {
            if (password == null) return null
            BackupCrypto.decrypt(backupBytes, password)
        } else backupBytes

        var metadataJson: String? = null
        java.util.zip.ZipInputStream(java.io.ByteArrayInputStream(zipBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name == "metadata.json" && !entry.isDirectory) {
                    metadataJson = zis.bufferedReader(Charsets.UTF_8).readText()
                    break
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        if (metadataJson.isNullOrBlank()) return null
        val jsonArray = JSONArray(metadataJson)
        val items = mutableListOf<DocumentItem>()
        for (i in 0 until jsonArray.length()) {
            val obj = jsonArray.getJSONObject(i)
            val expiryDate = if (obj.has("expiryDate") && !obj.isNull("expiryDate")) obj.getLong("expiryDate") else null
            items.add(
                DocumentItem(
                    id = obj.getString("id"),
                    name = obj.getString("name"),
                    category = obj.getString("category"),
                    fileName = obj.getString("fileName"),
                    expiryDate = expiryDate,
                    isFavorite = obj.optBoolean("isFavorite", false)
                )
            )
        }
        items
    } catch (_: Exception) { null } finally { password?.fill('\u0000') }
}

private fun performRestore(
    context: Context,
    documents: SnapshotStateList<DocumentItem>,
    backupUri: Uri,
    itemsToRestore: List<DocumentItem>,
    password: CharArray? = null
) {
    try {
        val backupBytes = context.contentResolver.openInputStream(backupUri)?.use { it.readBytes() }
            ?: throw IOException("Cannot read backup file")
        val zipBytes = if (BackupCrypto.isEncrypted(backupBytes)) {
            if (password == null) throw IOException("Backup password is required")
            BackupCrypto.decrypt(backupBytes, password)
        } else backupBytes

        val docsFolder = File(context.filesDir, "documents")
        if (!docsFolder.exists() && !docsFolder.mkdirs()) throw IOException("Cannot create documents folder")

        java.util.zip.ZipInputStream(java.io.ByteArrayInputStream(zipBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name.startsWith("files/") && !entry.isDirectory) {
                    val fileName = entry.name.removePrefix("files/")
                    if (fileName.isBlank() || fileName == "." || fileName == ".." || fileName.contains("/") || fileName.contains("\\") || File(fileName).name != fileName) {
                        throw IOException("Invalid file path in backup")
                    }
                    val targetFile = File(docsFolder, fileName)
                    targetFile.outputStream().use { out -> zis.copyTo(out) }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        itemsToRestore.forEach { restoredDoc ->
            val existingIndex = documents.indexOfFirst { it.id == restoredDoc.id || it.fileName == restoredDoc.fileName }
            if (existingIndex != -1) documents[existingIndex] = restoredDoc
            else documents.add(restoredDoc)
        }
        Toast.makeText(context, "Restore completed successfully", Toast.LENGTH_SHORT).show()
    } catch (e: Exception) {
        Toast.makeText(context, "Restore error: ${e.message}", Toast.LENGTH_LONG).show()
    } finally {
        password?.fill('\u0000')
    }
}

private fun shareDocument(context: Context, doc: DocumentItem) {
    try {
        val sourceFile = File(File(context.filesDir, "documents"), doc.fileName)
        if (!sourceFile.isFile) {
            Toast.makeText(context, "Document file not found", Toast.LENGTH_SHORT).show()
            return
        }
        val shareDir = File(context.cacheDir, "shared_documents")
        if (shareDir.exists()) shareDir.listFiles()?.forEach { it.delete() }
        if (!shareDir.exists() && !shareDir.mkdirs()) throw java.io.IOException("Could not create temporary folder")

        val safeFileName = File(doc.fileName).name
        val sharedFile = File(shareDir, safeFileName)
        sourceFile.copyTo(sharedFile, overwrite = true)

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", sharedFile)
        val extension = safeFileName.substringAfterLast(".", "").lowercase()
        val mimeType = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: "*/*"

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, doc.name)
            putExtra(Intent.EXTRA_TEXT, doc.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = android.content.ClipData.newUri(context.contentResolver, doc.name, uri)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share Document"))
    } catch (e: Exception) {
        Toast.makeText(context, "Could not share document: ${e.message}", Toast.LENGTH_LONG).show()
    }
}

private const val PREFS_NAME = "dastora_documents"
private const val KEY_DOCUMENTS = "saved_documents"

private fun getDisplayName(context: Context, uri: Uri): String {
    var name = "document"
    try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) name = cursor.getString(index) ?: name
            }
        }
    } catch (_: Exception) {
        name = uri.lastPathSegment ?: "document"
    }
    return name
}

private fun copyToPrivateStorage(context: Context, uri: Uri): String {
    val originalName = getDisplayName(context, uri)
    val extension = originalName.substringAfterLast(".", "bin").lowercase().filter { it.isLetterOrDigit() }.take(10).ifBlank { "bin" }
    val folder = File(context.filesDir, "documents")
    if (!folder.exists() && !folder.mkdirs()) throw IOException("Could not create storage folder")

    val fileName = "${UUID.randomUUID()}.$extension"
    val destination = File(folder, fileName)
    val input = context.contentResolver.openInputStream(uri) ?: throw IOException("Cannot read selected file")
    input.use { source -> destination.outputStream().use { output -> source.copyTo(output) } }
    return fileName
}

private fun formatDate(millis: Long): String {
    val formatter = java.text.SimpleDateFormat("MMM dd, yyyy", java.util.Locale.getDefault())
    return formatter.format(java.util.Date(millis))
}

private fun saveDocuments(context: Context, documents: List<DocumentItem>) {
    val array = JSONArray()
    documents.forEach { doc ->
        val json = JSONObject()
            .put("id", doc.id)
            .put("name", doc.name)
            .put("category", doc.category)
            .put("fileName", doc.fileName)
            .put("isFavorite", doc.isFavorite)
        doc.expiryDate?.let { json.put("expiryDate", it) }
        array.put(json)
    }
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
        putString(KEY_DOCUMENTS, array.toString())
    }
}

private fun loadDocuments(context: Context): List<DocumentItem> {
    val folder = File(context.filesDir, "documents")
    val saved = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_DOCUMENTS, null) ?: return emptyList()
    return try {
        val array = JSONArray(saved)
        val result = mutableListOf<DocumentItem>()
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val fileName = obj.getString("fileName")
            if (File(folder, fileName).isFile) {
                val expiryDate = if (obj.has("expiryDate") && !obj.isNull("expiryDate")) obj.getLong("expiryDate") else null
                val isFavorite = obj.optBoolean("isFavorite", false)
                result.add(
                    DocumentItem(
                        id = obj.getString("id"),
                        name = obj.getString("name"),
                        category = obj.getString("category"),
                        fileName = fileName,
                        expiryDate = expiryDate,
                        isFavorite = isFavorite
                    )
                )
            }
        }
        result
    } catch (_: Exception) { emptyList() }
}

private fun openDocument(context: Context, doc: DocumentItem) {
    try {
        val file = File(File(context.filesDir, "documents"), doc.fileName)
        if (!file.isFile) throw IOException("Saved file not found")
        val extension = doc.fileName.substringAfterLast(".", "").lowercase()
        if (extension in listOf("jpg", "jpeg", "png", "webp", "bmp")) {
            Toast.makeText(context, "Image viewer will be connected next.", Toast.LENGTH_SHORT).show()
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val mimeType = when (extension) {
            "pdf" -> "application/pdf"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "bmp" -> "image/bmp"
            else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: "*/*"
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
        saveRecentlyOpened(context, doc)
    } catch (e: Exception) {
        Toast.makeText(context, "Could not open document: ${e.message}", Toast.LENGTH_LONG).show()
    }
}

private fun saveRecentlyOpened(context: Context, doc: DocumentItem) {
    val prefs = context.getSharedPreferences("recent_documents", Context.MODE_PRIVATE)
    val oldItems = JSONArray(prefs.getString("items", "[]"))
    val newItems = JSONArray()
    val now = System.currentTimeMillis()
    for (i in 0 until oldItems.length()) {
        val item = oldItems.optJSONObject(i) ?: continue
        if (item.optString("fileName") != doc.fileName) newItems.put(item)
    }
    val currentItem = JSONObject().apply {
        put("fileName", doc.fileName)
        put("openedAt", now)
    }
    val finalItems = JSONArray().apply {
        put(currentItem)
        for (i in 0 until minOf(newItems.length(), 9)) put(newItems.getJSONObject(i))
    }
    prefs.edit().putString("items", finalItems.toString()).apply()
}

private fun getRecentlyOpened(context: Context): List<Pair<String, Long>> {
    val prefs = context.getSharedPreferences("recent_documents", Context.MODE_PRIVATE)
    val items = JSONArray(prefs.getString("items", "[]"))
    val result = mutableListOf<Pair<String, Long>>()
    for (i in 0 until items.length()) {
        val item = items.optJSONObject(i) ?: continue
        val fileName = item.optString("fileName")
        val openedAt = item.optLong("openedAt", 0L)
        if (fileName.isNotBlank()) result.add(fileName to openedAt)
    }
    return result
}

@Composable
fun ExpiryDashboardCard(
    title: String,
    count: Int,
    percentage: Float = 0f,
    color: Color,
    modifier: Modifier = Modifier,
    selectedExpiryFilter: String,
    onClick: () -> Unit = {}
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        border = if (selectedExpiryFilter == title || (title == "Total Documents" && selectedExpiryFilter == "All")) {
            BorderStroke(2.dp, color)
        } else null,
        colors = cardColors(
            containerColor = if (selectedExpiryFilter == title || (title == "Total Documents" && selectedExpiryFilter == "All")) {
                color.copy(alpha = 0.20f)
            } else {
                color.copy(alpha = 0.10f)
            },
        )
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(text = title, color = color, style = MaterialTheme.typography.bodyMedium)
            Text(text = count.toString(), color = color, style = MaterialTheme.typography.headlineMedium)
            Text(text = "${"%.1f".format(java.util.Locale.US, percentage)}%", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun ExpiryStatusChart(
    expiredCount: Int,
    expiringSoonCount: Int,
    validCount: Int
) {
    val maxCount = maxOf(expiredCount, expiringSoonCount, validCount, 1)
    Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(text = "Document Expiry Overview", style = MaterialTheme.typography.titleMedium)
        val chartItems = listOf(
            Triple("Expired", expiredCount, Color.Red),
            Triple("Expiring Soon", expiringSoonCount, Color(0xFFFF9800)),
            Triple("Valid", validCount, MaterialTheme.colorScheme.tertiary)
        )
        chartItems.forEach { (label, count, barColor) ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(text = label)
                    Text(text = count.toString())
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(count.toFloat() / maxCount)
                            .height(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(barColor)
                    )
                }
            }
        }
    }
}

private val DEFAULT_CARDS: List<Triple<String, ImageVector, Color>> = listOf(
    Triple("General", Icons.Outlined.Folder, Color(0xFF00694F)),
    Triple("Identity", Icons.Outlined.Badge, Color(0xFF0B5CAD)),
    Triple("Education", Icons.Outlined.School, Color(0xFF5B3DB5)),
    Triple("Bank", Icons.Outlined.AccountBalance, Color(0xFF9A4D00)),
    Triple("Property", Icons.Outlined.Home, Color(0xFFB3261E)),
    Triple("Vehicle", Icons.Outlined.DirectionsCar, Color(0xFF00696E)),
    Triple("Other", Icons.Outlined.MoreHoriz, Color(0xFF99285F))
)

fun loadCustomCategories(context: Context): List<String> =
    context.getSharedPreferences("dastora_categories", Context.MODE_PRIVATE)
        .getString("list", "").orEmpty()
        .split("\n").filter { it.isNotBlank() }

private fun saveCustomCategories(context: Context, list: List<String>) {
    context.getSharedPreferences("dastora_categories", Context.MODE_PRIVATE)
        .edit().putString("list", list.joinToString("\n")).apply()
}

@Composable
fun CategoriesScreen(
    customCategories: MutableList<String>,
    onSelect: (String) -> Unit,
    onHome: () -> Unit,
    onScan: () -> Unit,
    onSettings: () -> Unit
) {
    val context = LocalContext.current
    var showAdd by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    val cards = DEFAULT_CARDS + customCategories.mapIndexed { i, name ->
        Triple(name, Icons.Outlined.Folder, DEFAULT_CARDS[i % DEFAULT_CARDS.size].third)
    }

    BackHandler(onBack = onHome)

    Column(Modifier.fillMaxSize()) {
        // Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(listOf(Color(0xFF004D3A), Color(0xFF00765A))),
                    RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)
                )
                .statusBarsPadding()
                .padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DastoraLogo(Modifier.size(52.dp))
                Column(Modifier.padding(start = 12.dp)) {
                    Text("Dastora", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("DOCUMENT VAULT", color = Color(0xFFD9F7EA), fontSize = 11.sp, letterSpacing = 2.sp)
                }
            }
            Spacer(Modifier.height(16.dp))
            Text("Categories", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text("Choose a category to see your files", color = Color(0xFFD9F7EA), fontSize = 14.sp)
        }

        // Cards
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            itemsIndexed(cards) { _, card ->
                CategoryCard(card.first, card.second, card.third, Color.White) { onSelect(card.first) }
            }
            item {
                CategoryCard(
                    "Add Category", Icons.Outlined.Add,
                    Color.Transparent, MaterialTheme.colorScheme.onBackground,
                    BorderStroke(2.dp, Color(0xFF00805F))
                ) { newName = ""; showAdd = true }
            }
        }

        // Footer
        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 8.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceEvenly) {
                    TextButton(onClick = onHome) { Text("🏠\nHome") }
                    TextButton(onClick = {}) { Text("▦\nCategories", fontWeight = FontWeight.Bold) }
                }
                FloatingActionButton(
                    onClick = onScan,
                    shape = CircleShape,
                    containerColor = Color(0xFF00805F),
                    contentColor = Color.White,
                    modifier = Modifier.size(64.dp)
                ) {
                    Icon(Icons.Outlined.PhotoCamera, contentDescription = "Scan with camera")
                }
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.Center) {
                    TextButton(onClick = onSettings) { Text("⚙\nSettings") }
                }
            }
        }
    }

    if (showAdd) {
        val name = newName.trim()
        val isNew = name.isNotEmpty() && cards.none { it.first.equals(name, ignoreCase = true) } &&
                name.lowercase() !in listOf("all", "favorites", "expiring soon", "expired")
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Add Category") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it.take(20).replace("\n", "") },
                    label = { Text("Category name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(enabled = isNew, onClick = {
                    customCategories.add(name)
                    saveCustomCategories(context, customCategories)
                    showAdd = false
                }) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAdd = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun CategoryCard(
    name: String,
    icon: ImageVector,
    background: Color,
    content: Color,
    border: BorderStroke? = null,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.height(108.dp),
        shape = RoundedCornerShape(22.dp),
        color = background,
        contentColor = content,
        border = border
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(38.dp))
            Spacer(Modifier.height(8.dp))
            Text(name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}