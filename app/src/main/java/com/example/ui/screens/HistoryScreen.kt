package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.StringsProvider
import com.example.data.model.ObjectComparison
import com.example.data.model.ScanCategory
import com.example.data.model.ScanRecord
import com.example.ui.viewmodel.DataUiState
import com.example.ui.viewmodel.ScannerViewModel

private enum class DateFilter(val labelEn: String, val labelBn: String, val windowMs: Long?) {
    ALL("All Time", "সব সময়", null),
    TODAY("Today", "আজ", 24L * 60 * 60 * 1000),
    WEEK("7 Days", "৭ দিন", 7L * 24 * 60 * 60 * 1000),
    MONTH("30 Days", "৩০ দিন", 30L * 24 * 60 * 60 * 1000)
}

@Composable
fun HistoryScreen(
    viewModel: ScannerViewModel,
    onOpenScanDetail: (ScanRecord) -> Unit
) {
    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scansState by viewModel.scansState.collectAsStateWithLifecycle()
    val comparisonsState by viewModel.comparisonsState.collectAsStateWithLifecycle()

    val lang = profile.preferredLanguage.ifBlank { "bn" }
    val strings = StringsProvider.forLanguage(lang)

    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf<ScanCategory?>(null) }
    var dateFilter by remember { mutableStateOf(DateFilter.ALL) }
    var compareSelectionIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    val activeComparison = uiState.activeComparison
    if (activeComparison != null) {
        ComparisonDetailView(
            comparison = activeComparison,
            lang = lang,
            onClose = { viewModel.closeComparison() }
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = strings.navHistory,
                style = MaterialTheme.typography.headlineMedium
            )
            if (compareSelectionIds.size in 2..4) {
                Button(
                    onClick = {
                        val all = (scansState as? DataUiState.Success)?.data.orEmpty()
                        val selected = all.filter { it.id in compareSelectionIds }.take(4)
                        if (selected.size >= 2) {
                            viewModel.compareScans(selected)
                            compareSelectionIds = emptySet()
                        }
                    },
                    enabled = !uiState.isComparing,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("run_comparison_button")
                ) {
                    if (uiState.isComparing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(Icons.Default.CompareArrows, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.compareSelected(compareSelectionIds.size))
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text(strings.recentScansTab) },
                modifier = Modifier.testTag("history_tab_recent")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text(strings.savedTab) },
                modifier = Modifier.testTag("history_tab_saved")
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text(strings.comparisonsTab) },
                modifier = Modifier.testTag("history_tab_comparisons")
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (selectedTab == 2) {
            when (val cmpState = comparisonsState) {
                DataUiState.Loading -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                    CircularProgressIndicator()
                }
                is DataUiState.Error -> Text(cmpState.message, color = MaterialTheme.colorScheme.error)
                is DataUiState.Success -> {
                    val list = cmpState.data
                    if (list.isEmpty()) {
                        EmptyHistoryPlaceholder(
                            title = if (lang == "bn") "কোনো তুলনা সংরক্ষিত নেই" else "No comparisons yet",
                            body = if (lang == "bn") "সাম্প্রতিক বা সংরক্ষিত ট্যাব থেকে ২ থেকে ৪টি বস্তু নির্বাচন করে AI তুলনা তৈরি করুন।"
                            else "Select 2 to 4 scanned objects from Recent or Saved to generate an AI side-by-side comparison."
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 16.dp)
                        ) {
                            items(list, key = { it.id.ifBlank { it.title } }) { cmp ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 1.dp,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                                        .clickable { viewModel.openComparison(cmp) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(cmp.title, style = MaterialTheme.typography.titleMedium)
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                cmp.winnerVerdict,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                StringsProvider.formatLocalDate(cmp.createdAt?.toDate(), lang),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        IconButton(onClick = { viewModel.deleteComparison(cmp.id) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete comparison")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Search input
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(strings.searchHistoryPlaceholder) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("history_search_input")
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Date & Category Filter Chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(DateFilter.entries) { df ->
                    FilterChip(
                        selected = dateFilter == df,
                        onClick = { dateFilter = df },
                        label = { Text(if (lang == "en") df.labelEn else df.labelBn, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = categoryFilter == null,
                        onClick = { categoryFilter = null },
                        label = { Text(if (lang == "bn") "সব" else "All", style = MaterialTheme.typography.labelSmall) }
                    )
                }
                items(ScanCategory.entries) { cat ->
                    FilterChip(
                        selected = categoryFilter == cat,
                        onClick = { categoryFilter = if (categoryFilter == cat) null else cat },
                        label = { Text(cat.displayName(lang), style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            when (val state = scansState) {
                DataUiState.Loading -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                    CircularProgressIndicator()
                }
                is DataUiState.Error -> Text(state.message, color = MaterialTheme.colorScheme.error)
                is DataUiState.Success -> {
                    val now = System.currentTimeMillis()
                    val filtered = state.data.filter { scan ->
                        val tabMatch = if (selectedTab == 1) scan.saved else true
                        val catMatch = categoryFilter == null || scan.categoryEnum() == categoryFilter
                        val dateMatch = dateFilter.windowMs?.let { win ->
                            val created = scan.createdAt?.toDate()?.time ?: now
                            (now - created) <= win
                        } ?: true
                        val q = searchQuery.trim().lowercase()
                        val queryMatch = q.isBlank() ||
                            scan.name.lowercase().contains(q) ||
                            (scan.brand?.lowercase()?.contains(q) == true) ||
                            scan.shortDescription.lowercase().contains(q)
                        tabMatch && catMatch && dateMatch && queryMatch
                    }

                    if (filtered.isEmpty()) {
                        EmptyHistoryPlaceholder(
                            title = strings.noHistoryTitle,
                            body = strings.noHistoryBody
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 16.dp)
                        ) {
                            items(filtered, key = { it.id.ifBlank { it.name } }) { scan ->
                                val isChecked = scan.id in compareSelectionIds
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 1.dp,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(
                                            width = if (isChecked) 1.5.dp else 1.dp,
                                            color = if (isChecked) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.outlineVariant,
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                        .clickable { onOpenScanDetail(scan) }
                                        .testTag("history_item_${scan.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(
                                            onClick = {
                                                if (scan.id.isNotBlank()) {
                                                    compareSelectionIds = if (isChecked) {
                                                        compareSelectionIds - scan.id
                                                    } else if (compareSelectionIds.size < 4) {
                                                        compareSelectionIds + scan.id
                                                    } else compareSelectionIds
                                                }
                                            },
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isChecked) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                                contentDescription = "Select for comparison",
                                                tint = if (isChecked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = scan.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = buildString {
                                                    append(scan.categoryEnum().displayName(lang))
                                                    if (!scan.estimatedPriceBdt.isNullOrBlank()) {
                                                        append(" • ${scan.estimatedPriceBdt}")
                                                    }
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (scan.shortDescription.isNotBlank()) {
                                                Text(
                                                    text = scan.shortDescription,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text(
                                                text = StringsProvider.formatLocalDate(scan.createdAt?.toDate(), lang),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }

                                        Column(horizontalAlignment = Alignment.End) {
                                            IconButton(
                                                onClick = { viewModel.toggleSavedScan(scan) },
                                                modifier = Modifier.size(38.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (scan.saved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                                    contentDescription = strings.saveKnowledge,
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            IconButton(
                                                onClick = { viewModel.deleteScan(scan.id) },
                                                modifier = Modifier.size(38.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Delete,
                                                    contentDescription = "Delete scan",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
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
        }
    }
}

@Composable
private fun ComparisonDetailView(
    comparison: ObjectComparison,
    lang: String,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = comparison.title,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = "Close comparison")
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = if (lang == "bn") "সেরা মূল্য ও সিদ্ধান্ত" else "Verdict & Value for Money",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = comparison.winnerVerdict,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Text(text = comparison.summary, style = MaterialTheme.typography.bodyMedium)

        comparison.parsedDimensions().forEach { dim ->
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = dim.criterion,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = dim.valuesSummary, style = MaterialTheme.typography.bodyMedium)
                    if (dim.highlight.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = dim.highlight,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyHistoryPlaceholder(
    title: String,
    body: String
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Default.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                modifier = Modifier.size(48.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(text = title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
