package com.dastora.documentvault

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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

