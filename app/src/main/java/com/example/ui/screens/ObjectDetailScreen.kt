package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PriceCheck
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.StringsProvider
import com.example.data.model.PriceListing
import com.example.data.model.ScanCategory
import com.example.data.model.ScanRecord
import com.example.ui.theme.CautionAmber
import com.example.ui.theme.VerifiedEmerald
import com.example.ui.viewmodel.ScannerViewModel
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ObjectDetailScreen(
    viewModel: ScannerViewModel,
    onBack: () -> Unit,
    onOpenInAssistant: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val lang = profile.preferredLanguage.ifBlank { "bn" }
    val strings = StringsProvider.forLanguage(lang)

    val scan = uiState.activeDetailScan
    var questionInput by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = scan?.name ?: strings.unknownObject,
                        maxLines = 1,
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("detail_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (scan != null) {
                        IconButton(
                            onClick = { viewModel.toggleSavedScan(scan) },
                            modifier = Modifier.testTag("detail_save_button")
                        ) {
                            Icon(
                                imageVector = if (scan.saved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = strings.saveKnowledge,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (scan == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text(strings.unknownObject)
            }
            return@Scaffold
        }

        val category = scan.categoryEnum()
        val showPriceSection = category in setOf(
            ScanCategory.PRODUCT, ScanCategory.ELECTRONICS, ScanCategory.FASHION,
            ScanCategory.MATERIAL, ScanCategory.METAL, ScanCategory.FOOD, ScanCategory.MACHINERY
        )
        val showHowItWorks = category in setOf(
            ScanCategory.ELECTRONICS, ScanCategory.MACHINERY, ScanCategory.PRODUCT, ScanCategory.OTHER
        ) && !scan.howItWorks.isNullOrBlank()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .widthIn(max = 720.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Progressive Initial Summary Card
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = category.displayName(lang),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }

                        Surface(
                            color = if (scan.requiresVerification) CautionAmber.copy(alpha = 0.16f)
                            else VerifiedEmerald.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (scan.requiresVerification) Icons.Default.Warning else Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = if (scan.requiresVerification) CautionAmber else VerifiedEmerald,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (scan.requiresVerification) strings.requiresVerificationBadge
                                    else strings.visualObservationBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (scan.requiresVerification) CautionAmber else VerifiedEmerald
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = scan.name,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    val brandModel = listOfNotNull(scan.brand, scan.model)
                        .filter { it.isNotBlank() }
                        .joinToString(" • ")
                    if (brandModel.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = brandModel,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (scan.shortDescription.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = scan.shortDescription,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${strings.confidenceLabel}: ${(scan.confidence * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        LinearProgressIndicator(
                            progress = { scan.confidence.toFloat().coerceIn(0f, 1f) },
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }

                    if (uiState.isLoadingDetail) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = strings.analyzing,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Error display if AI or Firestore surfaced an error
            if (uiState.errorMessage != null) {
                Surface(
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = uiState.errorMessage.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // 2. Category-Adaptive Expandable Detail Sections (Progressive Disclosure)
            if (!scan.overview.isNullOrBlank()) {
                ExpandableDetailSection(
                    title = "${strings.sectionOverview} / ${strings.sectionWhatIsIt}",
                    icon = Icons.Default.Info,
                    initiallyExpanded = true
                ) {
                    Text(text = scan.overview, style = MaterialTheme.typography.bodyMedium)
                }
            }

            if (showHowItWorks) {
                ExpandableDetailSection(
                    title = strings.sectionHowItWorks,
                    icon = Icons.Default.Build,
                    initiallyExpanded = false
                ) {
                    Text(text = scan.howItWorks.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                }
            }

            if (scan.uses.isNotEmpty()) {
                ExpandableDetailSection(
                    title = strings.sectionMainUses,
                    icon = Icons.Default.CheckCircle,
                    initiallyExpanded = false
                ) {
                    BulletList(scan.uses)
                }
            }

            if (scan.specifications.isNotEmpty() && category != ScanCategory.NATURE) {
                ExpandableDetailSection(
                    title = strings.sectionSpecifications,
                    icon = Icons.Default.Layers,
                    initiallyExpanded = false
                ) {
                    BulletList(scan.specifications)
                }
            }

            if (scan.materials.isNotEmpty()) {
                ExpandableDetailSection(
                    title = strings.sectionMaterials,
                    icon = Icons.Default.Layers,
                    initiallyExpanded = category == ScanCategory.MATERIAL || category == ScanCategory.METAL
                ) {
                    BulletList(scan.materials)
                    if (category == ScanCategory.METAL || category == ScanCategory.MATERIAL) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (lang == "bn") {
                                "সতর্কতা: ক্যামেরা বিশ্লেষণ ধাতুর রাসায়নিক বিশুদ্ধতা (যেমন সোনা/রুপার ক্যারেট বা গ্রেড) নিশ্চিত করতে পারে না। সঠিক যাচাইয়ের জন্য XRF বা ল্যাব টেস্ট প্রয়োজন।"
                            } else {
                                "Disclaimer: Camera vision cannot certify exact chemical composition, karat, or purity of metals. Professional XRF or density testing is required."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = CautionAmber
                        )
                    }
                }
            }

            if (scan.advantages.isNotEmpty()) {
                ExpandableDetailSection(
                    title = strings.sectionAdvantages,
                    icon = Icons.Default.ThumbUp,
                    initiallyExpanded = false
                ) {
                    BulletList(scan.advantages)
                }
            }

            if (scan.disadvantages.isNotEmpty()) {
                ExpandableDetailSection(
                    title = strings.sectionDisadvantages,
                    icon = Icons.Default.ThumbDown,
                    initiallyExpanded = false
                ) {
                    BulletList(scan.disadvantages)
                }
            }

            if (!scan.qualityAnalysis.isNullOrBlank()) {
                ExpandableDetailSection(
                    title = strings.sectionQualityAnalysis,
                    icon = Icons.Default.VerifiedUser,
                    initiallyExpanded = false
                ) {
                    Text(text = scan.qualityAnalysis, style = MaterialTheme.typography.bodyMedium)
                }
            }

            if (scan.safetyWarnings.isNotEmpty()) {
                ExpandableDetailSection(
                    title = strings.sectionSafetyInfo,
                    icon = Icons.Default.Warning,
                    initiallyExpanded = true
                ) {
                    BulletList(scan.safetyWarnings, tint = CautionAmber)
                }
            }

            // Live Price Discovery & Bangladesh Marketplaces (Daraz, Star Tech, Ryans, Pickaboo + Grounded Web Links)
            if (showPriceSection) {
                ExpandableDetailSection(
                    title = "${strings.sectionPriceDiscovery} • ${strings.sectionWhereToBuy}",
                    icon = Icons.Default.PriceCheck,
                    initiallyExpanded = true
                ) {
                    if (!scan.estimatedPriceBdt.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = if (lang == "bn") "বাজারদর ধারণা / রেঞ্জ" else "Market Price Range",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = scan.estimatedPriceBdt,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    if (!scan.priceSummary.isNullOrBlank()) {
                        Text(text = scan.priceSummary, style = MaterialTheme.typography.bodyMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    Button(
                        onClick = { viewModel.refreshLivePricesForActiveDetail() },
                        enabled = !uiState.isRefreshingPrices,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("refresh_live_prices_button")
                    ) {
                        if (uiState.isRefreshingPrices) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.refreshPrice)
                    }

                    val listings = scan.parsedPriceListings()
                    if (listings.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        listings.forEach { listing ->
                            RetailerListingRow(
                                listing = listing,
                                onOpenUrl = { url ->
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                    }
                                }
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }
                }
            }

            if (scan.alternatives.isNotEmpty()) {
                ExpandableDetailSection(
                    title = strings.sectionAlternatives,
                    icon = Icons.Default.ShoppingBag,
                    initiallyExpanded = false
                ) {
                    BulletList(scan.alternatives)
                }
            }

            if (scan.faqs.isNotEmpty()) {
                ExpandableDetailSection(
                    title = strings.sectionFaqs,
                    icon = Icons.Default.HelpOutline,
                    initiallyExpanded = false
                ) {
                    BulletList(scan.faqs)
                }
            }

            if (!scan.extractedText.isNullOrBlank() || !scan.translatedText.isNullOrBlank()) {
                ExpandableDetailSection(
                    title = strings.sectionOcrTranslation,
                    icon = Icons.Default.Info,
                    initiallyExpanded = true
                ) {
                    if (!scan.extractedText.isNullOrBlank()) {
                        Text(scan.extractedText, style = MaterialTheme.typography.bodySmall)
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                    if (!scan.translatedText.isNullOrBlank()) {
                        Text(
                            scan.translatedText,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // 3. Dedicated "Ask AI About This Object" Section
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                        RoundedCornerShape(16.dp)
                    )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.askAboutObjectTitle,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        FilledTonalButton(
                            onClick = {
                                viewModel.setAssistantContext(scan)
                                onOpenInAssistant()
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("detail_open_full_chat")
                        ) {
                            Text(if (lang == "bn") "ফুল চ্যাট" else "Full Chat")
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    val quickPrompts = if (lang == "bn") {
                        listOf("এটি কি ভালো মানের?", "এটি কী দিয়ে তৈরি?", "বাংলাদেশে দাম কত?", "অসুবিধাগুলো কী?")
                    } else {
                        listOf("Is it good quality?", "What is it made of?", "How much does it cost?", "What are its disadvantages?")
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        quickPrompts.forEach { q ->
                            AssistChip(
                                onClick = { viewModel.askAboutActiveObject(q) },
                                label = { Text(q, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = questionInput,
                            onValueChange = { questionInput = it },
                            placeholder = { Text(strings.askPlaceholder) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("detail_question_input")
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(
                            onClick = {
                                if (questionInput.isNotBlank()) {
                                    viewModel.askAboutActiveObject(questionInput)
                                    questionInput = ""
                                }
                            },
                            enabled = !uiState.isDetailAsking && questionInput.isNotBlank(),
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primary)
                                .testTag("detail_question_send")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send",
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }

                    if (uiState.isDetailAsking && uiState.detailFollowUpAnswer.isBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    if (uiState.detailFollowUpAnswer.isNotBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = uiState.detailFollowUpAnswer,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun ExpandableDetailSection(
    title: String,
    icon: ImageVector,
    initiallyExpanded: Boolean = false,
    content: @Composable () -> Unit
) {
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand"
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp)
                ) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun BulletList(
    items: List<String>,
    tint: androidx.compose.ui.graphics.Color? = null
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.forEach { entry ->
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    text = "•",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tint ?: MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(end = 8.dp)
                )
                Text(
                    text = entry,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun RetailerListingRow(
    listing: PriceListing,
    onOpenUrl: (String) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = listing.url.startsWith("http")) { onOpenUrl(listing.url) }
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = listing.retailer,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${listing.price} • ${listing.availability}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (listing.url.startsWith("http")) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = "Open listing",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
