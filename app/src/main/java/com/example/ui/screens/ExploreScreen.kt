package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Hardware
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.StringsProvider
import com.example.data.model.ScanCategory
import com.example.data.model.ScanMode
import com.example.data.model.ScanRecord
import com.example.ui.viewmodel.DataUiState
import com.example.ui.viewmodel.ScannerViewModel

private data class ExploreCategoryCardData(
    val category: ScanCategory,
    val scanMode: ScanMode,
    val icon: ImageVector,
    val guideEn: String,
    val guideBn: String
)

@Composable
fun ExploreScreen(
    viewModel: ScannerViewModel,
    onLaunchScanMode: (ScanMode) -> Unit,
    onOpenScanDetail: (ScanRecord) -> Unit
) {
    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val scansState by viewModel.scansState.collectAsStateWithLifecycle()
    val lang = profile.preferredLanguage.ifBlank { "bn" }
    val strings = StringsProvider.forLanguage(lang)

    val allScans = (scansState as? DataUiState.Success)?.data.orEmpty()
    var selectedCategory by remember { mutableStateOf<ScanCategory?>(null) }

    val cards = remember {
        listOf(
            ExploreCategoryCardData(
                ScanCategory.PRODUCT, ScanMode.PRODUCT, Icons.Default.ShoppingBag,
                "Consumer goods, packaging, visible condition & BD market pricing.",
                "পণ্য শনাক্তকরণ, প্যাকেট যাচাই ও বাংলাদেশের বাজারদর।"
            ),
            ExploreCategoryCardData(
                ScanCategory.ELECTRONICS, ScanMode.ELECTRONICS, Icons.Default.Memory,
                "Phones, circuits, chargers, connectors & electrical safety notes.",
                "ফোন, সার্কিট, চার্জার, যন্ত্রাংশ ও নিরাপত্তা সতর্কতা।"
            ),
            ExploreCategoryCardData(
                ScanCategory.MATERIAL, ScanMode.MATERIAL, Icons.Default.Layers,
                "Wood, plastic, glass, stone, ceramic, rubber & visible properties.",
                "কাঠ, প্লাস্টিক, কাচ, পাথর ও অন্যান্য উপাদানের বৈশিষ্ট্য।"
            ),
            ExploreCategoryCardData(
                ScanCategory.METAL, ScanMode.MATERIAL, Icons.Default.Hardware,
                "Visual metal cues with honest XRF/purity verification disclaimers.",
                "ধাতুর দৃশ্যমান বৈশিষ্ট্য ও পেশাদার যাচাইয়ের নির্দেশনা।"
            ),
            ExploreCategoryCardData(
                ScanCategory.FASHION, ScanMode.FASHION, Icons.Default.Checkroom,
                "Clothing styles, fabrics, shoes, bags & accessories (privacy-safe).",
                "পোশাকের ধরন, রঙ, ফ্যাশন স্টাইল ও অনুষঙ্গ বিশ্লেষণ।"
            ),
            ExploreCategoryCardData(
                ScanCategory.NATURE, ScanMode.NATURE, Icons.Default.Eco,
                "Plants, leaves, flowers, insects, birds, rocks & safety guidance.",
                "উদ্ভিদ, পাতা, ফুল, প্রাণী, পাথর ও পরিচর্যা তথ্য।"
            ),
            ExploreCategoryCardData(
                ScanCategory.FOOD, ScanMode.FOOD, Icons.Default.Restaurant,
                "Ingredients, expiry dates, nutrition & allergen label extraction.",
                "খাদ্য উপাদান, মেয়াদ, পুষ্টিতথ্য ও অ্যালার্জি সতর্কতা।"
            ),
            ExploreCategoryCardData(
                ScanCategory.TEXT, ScanMode.TEXT, Icons.Default.Translate,
                "Live OCR & instant translation into Bengali, English & 9+ languages.",
                "লাইভ OCR এবং বাংলা, ইংরেজি ও বহুভাষী তাৎক্ষণিক অনুবাদ।"
            ),
            ExploreCategoryCardData(
                ScanCategory.MACHINERY, ScanMode.ELECTRONICS, Icons.Default.Build,
                "Industrial tools, motors, mechanical parts & troubleshooting tips.",
                "যন্ত্রপাতি, মোটর, টুলস ও যান্ত্রিক অংশের পরিচিতি।"
            ),
            ExploreCategoryCardData(
                ScanCategory.OTHER, ScanMode.AUTO, Icons.Default.Category,
                "Universal Auto Scan for unfamiliar everyday objects.",
                "যেকোনো অজানা বস্তুর জন্য স্মার্ট অটো স্ক্যান।"
            )
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = strings.navExplore,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = if (lang == "bn") "যেকোনো ক্যাটাগরি নির্বাচন করে লাইভ স্ক্যান শুরু করুন বা আপনার পূর্ববর্তী আবিষ্কার দেখুন।"
            else "Select a recognition domain to launch live scanning or browse your discoveries.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(12.dp))

        if (selectedCategory == null) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 156.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(cards, key = { it.category.code }) { card ->
                    val count = allScans.count { it.categoryEnum() == card.category }
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                            .clickable { selectedCategory = card.category }
                            .testTag("explore_cat_${card.category.code.lowercase()}")
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = card.icon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                if (count > 0) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = "$count",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = card.category.displayName(lang),
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (lang == "en") card.guideEn else card.guideBn,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        } else {
            val activeCard = cards.first { it.category == selectedCategory }
            val filtered = allScans.filter { it.categoryEnum() == selectedCategory }

            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = activeCard.category.displayName(lang),
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = if (lang == "bn") "← সব ক্যাটাগরি" else "← All Categories",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clickable { selectedCategory = null }
                                .padding(6.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (lang == "en") activeCard.guideEn else activeCard.guideBn,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { onLaunchScanMode(activeCard.scanMode) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("explore_launch_scan_mode")
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            if (lang == "bn") "${activeCard.scanMode.displayName(lang)} চালু করুন"
                            else "Open ${activeCard.scanMode.displayName(lang)}"
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (lang == "bn") "এই ক্যাটাগরিতে এখনো কোনো স্ক্যান সংরক্ষিত নেই। উপরের বাটনে ট্যাপ করে লাইভ স্ক্যান করুন।"
                        else "No scans in this category yet. Tap above to start live scanning.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filtered, key = { it.id.ifBlank { it.name } }) { scan ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                                .clickable { onOpenScanDetail(scan) }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(scan.name, style = MaterialTheme.typography.titleSmall)
                                if (scan.shortDescription.isNotBlank()) {
                                    Text(
                                        scan.shortDescription,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
