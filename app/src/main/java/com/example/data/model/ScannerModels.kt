package com.example.data.model

import android.graphics.Bitmap
import android.graphics.RectF
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ScanCategory(val code: String, val labelEn: String, val labelBn: String) {
    PRODUCT("PRODUCT", "Products", "পণ্য"),
    ELECTRONICS("ELECTRONICS", "Electronics", "ইলেকট্রনিক্স"),
    MATERIAL("MATERIAL", "Materials", "উপাদান"),
    METAL("METAL", "Metals", "ধাতু"),
    FASHION("FASHION", "Fashion & Clothing", "ফ্যাশন ও পোশাক"),
    NATURE("NATURE", "Nature & Plants", "প্রকৃতি ও উদ্ভিদ"),
    FOOD("FOOD", "Food & Beverage", "খাদ্য ও পানীয়"),
    TEXT("TEXT", "Text & Translation", "লেখা ও অনুবাদ"),
    MACHINERY("MACHINERY", "Machinery & Tools", "যন্ত্রপাতি ও টুলস"),
    OTHER("OTHER", "Other Objects", "অন্যান্য বস্তু");

    fun displayName(lang: String): String = if (lang == "en") labelEn else labelBn

    companion object {
        fun fromCode(raw: String?): ScanCategory =
            entries.firstOrNull { it.code.equals(raw?.trim(), ignoreCase = true) } ?: OTHER
    }
}

enum class ScanMode(
    val code: String,
    val labelEn: String,
    val labelBn: String,
    val targetCategory: ScanCategory? = null
) {
    AUTO("AUTO", "Auto Scan", "অটো স্ক্যান"),
    PRODUCT("PRODUCT", "Product", "পণ্য", ScanCategory.PRODUCT),
    TEXT("TEXT", "Text / OCR", "লেখা ও অনুবাদ", ScanCategory.TEXT),
    MATERIAL("MATERIAL", "Material", "উপাদান ও ধাতু", ScanCategory.MATERIAL),
    ELECTRONICS("ELECTRONICS", "Electronics", "ইলেকট্রনিক্স", ScanCategory.ELECTRONICS),
    NATURE("NATURE", "Nature", "প্রকৃতি", ScanCategory.NATURE),
    FASHION("FASHION", "Fashion", "ফ্যাশন", ScanCategory.FASHION),
    FOOD("FOOD", "Food", "খাদ্য", ScanCategory.FOOD);

    fun displayName(lang: String): String = if (lang == "en") labelEn else labelBn

    companion object {
        fun fromCode(raw: String?): ScanMode =
            entries.firstOrNull { it.code.equals(raw?.trim(), ignoreCase = true) } ?: AUTO
    }
}

enum class PowerMode(
    val code: String,
    val labelEn: String,
    val labelBn: String,
    val aiIntervalMs: Long,
    val localFrameThrottleMs: Long
) {
    BATTERY("battery", "Battery Saver", "ব্যাটারি সেভার", 6500L, 450L),
    BALANCED("balanced", "Balanced", "ব্যালেন্সড", 3500L, 240L),
    ACCURATE("accurate", "High Accuracy", "উচ্চ নির্ভুলতা", 1800L, 120L);

    fun displayName(lang: String): String = if (lang == "en") labelEn else labelBn

    companion object {
        fun fromCode(raw: String?): PowerMode =
            entries.firstOrNull { it.code.equals(raw?.trim(), ignoreCase = true) } ?: BALANCED
    }
}

/**
 * Live tracked object displayed over the real-time CameraX preview.
 * Coordinates in normalizedBox are [0f..1f] relative to the preview viewport.
 */
data class DetectedOverlayObject(
    val trackingId: String,
    val normalizedBox: RectF,
    val name: String,
    val category: ScanCategory,
    val shortDescription: String,
    val confidence: Float,
    val brand: String? = null,
    val requiresVerification: Boolean = false,
    val enrichedByAi: Boolean = false,
    val lastSeenAtMs: Long = System.currentTimeMillis(),
    val cropBitmap: Bitmap? = null,
    val linkedScanId: String? = null
)

data class WordMeaning(
    val word: String,
    val meaning: String,
    val pronunciation: String = ""
)

data class OcrTranslationResult(
    val detectedLanguage: String,
    val originalText: String,
    val translatedText: String,
    val targetLanguage: String,
    val pronunciation: String = "",
    val sentenceExplanation: String = "",
    val wordMeanings: List<WordMeaning> = emptyList(),
    val fromOfflineMlKit: Boolean = false
)

data class PriceListing(
    val retailer: String = "",
    val price: String = "",
    val currency: String = "BDT",
    val availability: String = "",
    val url: String = "",
    val sourceType: String = "estimate" // "grounded" | "search_link" | "estimate"
) {
    fun toFirestoreMap(): Map<String, String> = mapOf(
        "retailer" to retailer.take(120),
        "price" to price.take(80),
        "currency" to currency.take(16),
        "availability" to availability.take(80),
        "url" to url.take(500),
        "sourceType" to sourceType.take(32)
    )

    companion object {
        fun fromMap(map: Map<String, Any?>): PriceListing = PriceListing(
            retailer = map["retailer"] as? String ?: "",
            price = map["price"] as? String ?: "",
            currency = map["currency"] as? String ?: "BDT",
            availability = map["availability"] as? String ?: "",
            url = map["url"] as? String ?: "",
            sourceType = map["sourceType"] as? String ?: "estimate"
        )
    }
}

data class ComparisonDimension(
    val criterion: String = "",
    val valuesSummary: String = "",
    val highlight: String = ""
) {
    fun toFirestoreMap(): Map<String, String> = mapOf(
        "criterion" to criterion.take(120),
        "valuesSummary" to valuesSummary.take(600),
        "highlight" to highlight.take(200)
    )

    companion object {
        fun fromMap(map: Map<String, Any?>): ComparisonDimension = ComparisonDimension(
            criterion = map["criterion"] as? String ?: "",
            valuesSummary = map["valuesSummary"] as? String ?: "",
            highlight = map["highlight"] as? String ?: ""
        )
    }
}

// --- Firestore Entities (1:1 parity with firebase-blueprint.json & firestore.rules) ---

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Scanner User",
    val email: String? = null,
    val photoUrl: String? = null,
    val preferredLanguage: String = "bn",
    val themeMode: String = "light",
    val powerMode: String = "balanced",
    val currency: String = "BDT",
    val voiceAutoSpeak: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ScanRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val brand: String? = null,
    val model: String? = null,
    val category: String = ScanCategory.OTHER.code,
    val scanMode: String = ScanMode.AUTO.code,
    val shortDescription: String = "",
    val overview: String? = null,
    val howItWorks: String? = null,
    val qualityAnalysis: String? = null,
    val priceSummary: String? = null,
    val estimatedPriceBdt: String? = null,
    val extractedText: String? = null,
    val translatedText: String? = null,
    val detectedLanguage: String? = null,
    val confidence: Double = 0.0,
    val requiresVerification: Boolean = false,
    val saved: Boolean = false,
    val uses: List<String> = emptyList(),
    val materials: List<String> = emptyList(),
    val specifications: List<String> = emptyList(),
    val advantages: List<String> = emptyList(),
    val disadvantages: List<String> = emptyList(),
    val safetyWarnings: List<String> = emptyList(),
    val alternatives: List<String> = emptyList(),
    val faqs: List<String> = emptyList(),
    val priceListings: List<Map<String, String>> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun categoryEnum(): ScanCategory = ScanCategory.fromCode(category)
    fun parsedPriceListings(): List<PriceListing> = priceListings.map { PriceListing.fromMap(it) }
}

@Keep
@IgnoreExtraProperties
data class ObjectComparison(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val objectIds: List<String> = emptyList(),
    val objectNames: List<String> = emptyList(),
    val summary: String = "",
    val winnerVerdict: String = "",
    val dimensions: List<Map<String, String>> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedDimensions(): List<ComparisonDimension> =
        dimensions.map { ComparisonDimension.fromMap(it) }
}

@Keep
@IgnoreExtraProperties
data class AssistantMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val text: String = "",
    val language: String = "bn",
    val contextObjectId: String? = null,
    val contextObjectName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)
