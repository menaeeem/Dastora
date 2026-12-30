package com.dastora.documentvault

import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentDetailsScreen(
    doc: DocumentItem,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val file = remember(doc.fileName) {
        File(File(context.filesDir, "documents"), doc.fileName)
    }

    val extension = remember(doc.fileName) {
        doc.fileName.substringAfterLast(".", "").uppercase().ifBlank { "UNKNOWN" }
    }

    val fileSize = remember(file) {
        if (file.exists()) formatFileSize(file.length()) else "File Not Found"
    }

    val dateAdded = remember(file) {
        if (file.exists()) formatDate(file.lastModified()) else "Unknown"
    }

    val formattedExpiry = remember(doc.expiryDate) {
        doc.expiryDate?.let { formatDate(it) } ?: "Not Set"
    }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent
                ),
                title = { Text("Document Details") },
                navigationIcon = {
                    TextButton(onClick = onBack) {
                        Text("← Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = doc.name,
                        style = MaterialTheme.typography.headlineSmall
                    )

                    HorizontalDivider()

                    DetailRow(label = "Category", value = doc.category)
                    DetailRow(label = "File Type", value = extension)
                    DetailRow(label = "File Size", value = fileSize)
                    DetailRow(label = "Date Added", value = dateAdded)
                    DetailRow(label = "Expiry Date", value = formattedExpiry)
                }
            }

            Text(
                text = "In-App Preview",
                style = MaterialTheme.typography.titleMedium
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (file.exists()) {
                    val extLower = extension.lowercase()
                    if (extLower in listOf("jpg", "jpeg", "png", "webp", "bmp")) {
                        val bitmap = remember(file) {
                            try {
                                BitmapFactory.decodeFile(file.absolutePath)
                            } catch (_: Exception) {
                                null
                            }
                        }
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = "Image Preview",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Fit
                            )
                        } else {
                            Text("Image preview failed to load.")
                        }
                    } else if (extLower == "pdf") {
                        val pdfBitmap = remember(file) {
                            try {
                                val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                                val renderer = PdfRenderer(pfd)
                                if (renderer.pageCount > 0) {
                                    val page = renderer.openPage(0)
                                    val bmp = android.graphics.Bitmap.createBitmap(
                                        page.width,
                                        page.height,
                                        android.graphics.Bitmap.Config.ARGB_8888
                                    )
                                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                    page.close()
                                    renderer.close()
                                    pfd.close()
                                    bmp
                                } else {
                                    renderer.close()
                                    pfd.close()
                                    null
                                }
                            } catch (_: Exception) {
                                null
                            }
                        }
                        if (pdfBitmap != null) {
                            Image(
                                bitmap = pdfBitmap.asImageBitmap(),
                                contentDescription = "PDF Preview",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Fit
                            )
                        } else {
                            Text("PDF preview failed to load.")
                        }
                    } else {
                        Text("No in-app preview available for .$extLower files.")
                    }
                } else {
                    Text("File missing from storage.")
                }
            }

            Button(
                onClick = onOpen,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Open Document")
            }

            OutlinedButton(
                onClick = onShare,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Share Document")
            }

            OutlinedButton(
                onClick = onBack,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Back")
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

private fun formatFileSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val exp = (Math.log(bytes.toDouble()) / Math.log(1024.0)).toInt()
    val pre = "KMGTPE"[exp - 1]
    return String.format(Locale.US, "%.1f %cB", bytes / Math.pow(1024.0, exp.toDouble()), pre)
}

private fun formatDate(millis: Long): String {
    val formatter = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
    return formatter.format(Date(millis))
}
