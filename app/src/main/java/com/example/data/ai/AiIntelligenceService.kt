package com.example.data.ai

import android.graphics.Bitmap
import android.graphics.RectF
import android.net.Uri
import android.util.Log
import com.example.data.model.AssistantMessage
import com.example.data.model.ComparisonDimension
import com.example.data.model.DetectedOverlayObject
import com.example.data.model.OcrTranslationResult
import com.example.data.model.PriceListing
import com.example.data.model.ScanCategory
import com.example.data.model.ScanMode
import com.example.data.model.ScanRecord
import com.example.data.model.WordMeaning
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private const val TAG = "AiIntelligenceService"

data class PriceResearchResult(
    val estimatedPriceRange: String,
    val priceSummary: String,
    val listings: List<PriceListing>,
    val alternatives: List<String>
)

data class ComparisonAnalysisResult(
    val title: String,
    val summary: String,
    val winnerVerdict: String,
    val dimensions: List<ComparisonDimension>
)

class AiIntelligenceService {

    private val categoryCodes = ScanCategory.entries.map { it.code }

    // 1. Ultra-fast multi-object scene detection schema (returns independent objects + normalized boxes 0..1000)
    private val multiObjectSchema = Schema.obj(
        properties = mapOf(
            "objects" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(description = "Specific visible object name in requested language"),
                        "category" to Schema.enumeration(values = categoryCodes),
                        "shortDescription" to Schema.string(description = "Concise one-line explanation in requested language"),
                        "brand" to Schema.string(description = "Visible brand name only if clearly legible, else empty string", nullable = true),
                        "confidence" to Schema.double(description = "Confidence score between 0.0 and 1.0"),
                        "requiresVerification" to Schema.boolean(description = "True for metals purity, medical/toxicity, or authenticity checks"),
                        "ymin" to Schema.integer(description = "Top normalized coordinate 0..1000"),
                        "xmin" to Schema.integer(description = "Left normalized coordinate 0..1000"),
                        "ymax" to Schema.integer(description = "Bottom normalized coordinate 0..1000"),
                        "xmax" to Schema.integer(description = "Right normalized coordinate 0..1000")
                    ),
                    optionalProperties = listOf("brand")
                ),
                description = "Up to 6 distinct visible objects detected independently"
            )
        )
    )

    // 2. Deep category-adaptive object analysis schema
    private val deepAnalysisSchema = Schema.obj(
        properties = mapOf(
            "name" to Schema.string(description = "Accurate object name in requested language"),
            "brand" to Schema.string(description = "Only if clearly visible, otherwise empty string", nullable = true),
            "model" to Schema.string(description = "Only if clearly visible, otherwise empty string", nullable = true),
            "category" to Schema.enumeration(values = categoryCodes),
            "shortDescription" to Schema.string(description = "One-line clear summary"),
            "overview" to Schema.string(description = "Comprehensive overview explaining what it is and context"),
            "howItWorks" to Schema.string(description = "How it works or functions (empty if not applicable)", nullable = true),
            "qualityAnalysis" to Schema.string(description = "Visible condition, wear, defects, and explicit authenticity disclaimer"),
            "estimatedPriceBdt" to Schema.string(description = "Honest estimated range in BDT/currency clearly marked as estimate or 'Unavailable'", nullable = true),
            "priceSummary" to Schema.string(description = "Market context distinguishing visual estimate vs live listing verification", nullable = true),
            "confidence" to Schema.double(description = "0.0 to 1.0"),
            "requiresVerification" to Schema.boolean(description = "True if lab test, XRF, expert or serial verification is needed"),
            "uses" to Schema.array(items = Schema.string(), description = "Primary practical uses"),
            "materials" to Schema.array(items = Schema.string(), description = "Possible visible materials with uncertainty noted"),
            "specifications" to Schema.array(items = Schema.string(), description = "Relevant visible or known general specifications without fabricating exact model specs"),
            "advantages" to Schema.array(items = Schema.string(), description = "Key advantages"),
            "disadvantages" to Schema.array(items = Schema.string(), description = "Limitations or drawbacks"),
            "safetyWarnings" to Schema.array(items = Schema.string(), description = "Important safety, toxicity, electrical, or verification warnings"),
            "alternatives" to Schema.array(items = Schema.string(), description = "Similar products, cheaper or better alternatives with brief reason"),
            "faqs" to Schema.array(items = Schema.string(), description = "3-5 helpful Q&A formatted as 'Q: ... A: ...'")
        ),
        optionalProperties = listOf("brand", "model", "howItWorks", "estimatedPriceBdt", "priceSummary")
    )

    // 3. Universal OCR & Translation schema
    private val ocrSchema = Schema.obj(
        properties = mapOf(
            "detectedLanguage" to Schema.string(description = "Detected source language name"),
            "originalText" to Schema.string(description = "Accurately extracted visible text"),
            "translatedText" to Schema.string(description = "Natural translation into requested target language"),
            "pronunciation" to Schema.string(description = "Easy phonetic pronunciation guide"),
            "sentenceExplanation" to Schema.string(description = "Clear explanation of meaning, warnings, or context"),
            "wordMeanings" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "word" to Schema.string(),
                        "meaning" to Schema.string(),
                        "pronunciation" to Schema.string()
                    )
                ),
                description = "Key word-by-word meanings (up to 10 important words/terms)"
            )
        )
    )

    // 4. Multi-object comparison schema
    private val comparisonSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Concise comparison title"),
            "summary" to Schema.string(description = "Balanced overview comparing the objects"),
            "winnerVerdict" to Schema.string(description = "Clear value-for-money and best-use-case verdict"),
            "dimensions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "criterion" to Schema.string(description = "e.g., Specifications, Materials, Quality, Price, Value"),
                        "valuesSummary" to Schema.string(description = "Side-by-side comparison across each object"),
                        "highlight" to Schema.string(description = "Short takeaway")
                    )
                )
            )
        )
    )

    // Lazy models via Firebase AI Logic (gemini-3.8-flash default, gemini-3.5-flash-lite for fast live overlays)
    private val liveDetectionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = multiObjectSchema
                temperature = 0.2f
            }
        )
    }

    private val deepAnalysisModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = deepAnalysisSchema
                temperature = 0.25f
            }
        )
    }

    private val ocrTranslationModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = ocrSchema
                temperature = 0.2f
            }
        )
    }

    private val comparisonModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = comparisonSchema
                temperature = 0.3f
            }
        )
    }

    // Grounded Google Search model for real product & Bangladesh price discovery
    private val groundedSearchModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            tools = listOf(Tool.googleSearch())
        )
    }

    // Streaming conversational assistant model
    private val assistantModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                temperature = 0.45f
            }
        )
    }

    private fun downscaleForInference(bitmap: Bitmap, maxEdge: Int = 768): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxEdge && h <= maxEdge) return bitmap
        val scale = maxEdge.toFloat() / maxOf(w, h).toFloat()
        return Bitmap.createScaledBitmap(
            bitmap,
            (w * scale).toInt().coerceAtLeast(1),
            (h * scale).toInt().coerceAtLeast(1),
            true
        )
    }

    private fun langInstruction(lang: String): String =
        if (lang == "en") "Respond in clear, natural English."
        else "Respond in natural, clear Bengali (বাংলা). Keep brand/model/scientific terms accurate."

    private fun safetyGuardrails(mode: ScanMode): String = buildString {
        appendLine("STRICT HONESTY & SAFETY RULES:")
        appendLine("- Never fabricate brand names, model numbers, or technical specs that are not visibly verifiable.")
        appendLine("- Never guarantee product authenticity from a camera view alone; distinguish Visual Observations from AI Estimates.")
        appendLine("- For people/fashion: ONLY describe clothing, colors, style, accessories, footwear, bags, and general visible posture. NEVER identify any person by name, never perform facial recognition, never infer ethnicity, religion, politics, exact age, gender identity, geographic origin, personality, health, or attractiveness.")
        appendLine("- For metals/materials: visual inspection CANNOT verify chemical composition, karat, gold/silver purity, or alloy grade. Set requiresVerification=true and explain when XRF, acid, or density lab testing is required.")
        appendLine("- For plants/mushrooms/nature: never make definitive edibility or toxicity guarantees without expert verification; include warnings.")
        appendLine("- For electronics/machinery: include appropriate electrical safety warnings before any troubleshooting.")
        appendLine("- For food/beverages: clearly distinguish text directly printed on labels (ingredients, expiry, allergens) from AI estimates.")
        appendLine("- Active Scan Mode hint: ${mode.code}.")
    }

    /**
     * Multi-object real-time scene identification returning independent tracked overlays.
     */
    suspend fun identifyObjectsInFrame(
        frame: Bitmap,
        scanMode: ScanMode,
        languageCode: String
    ): List<DetectedOverlayObject> {
        val resized = downscaleForInference(frame, 640)
        val prompt = buildString {
            appendLine("Identify up to 6 distinct, separate visible objects in this live camera frame independently.")
            appendLine("Do NOT merge separate objects into one description.")
            appendLine("Provide tight normalized bounding boxes [ymin, xmin, ymax, xmax] scaled 0..1000.")
            appendLine("If an object is unclear, name it '${if (languageCode == "bn") "অজানা বস্তু" else "Unknown Object"}' with lower confidence and requiresVerification=true.")
            appendLine(langInstruction(languageCode))
            appendLine(safetyGuardrails(scanMode))
        }

        val response = withTimeout(45_000L) {
            liveDetectionModel.generateContent(
                content {
                    image(resized)
                    text(prompt)
                }
            )
        }
        val raw = response.text ?: throw IllegalStateException("AI returned an empty detection response.")
        val json = JSONObject(raw)
        val arr = json.optJSONArray("objects") ?: JSONArray()
        val now = System.currentTimeMillis()
        val results = mutableListOf<DetectedOverlayObject>()

        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val ymin = (item.optInt("ymin", 150).coerceIn(0, 990)) / 1000f
            val xmin = (item.optInt("xmin", 150).coerceIn(0, 990)) / 1000f
            val ymax = (item.optInt("ymax", 850).coerceIn(10, 1000)) / 1000f
            val xmax = (item.optInt("xmax", 850).coerceIn(10, 1000)) / 1000f
            if (xmax <= xmin || ymax <= ymin) continue

            val box = RectF(xmin, ymin, xmax, ymax)
            val crop = safeCrop(resized, box)
            val brand = item.optString("brand", "").takeIf { it.isNotBlank() && it != "null" }

            results.add(
                DetectedOverlayObject(
                    trackingId = "ai_${i}_${UUID.randomUUID().toString().take(6)}",
                    normalizedBox = box,
                    name = item.optString("name", if (languageCode == "bn") "অজানা বস্তু" else "Unknown Object"),
                    category = ScanCategory.fromCode(item.optString("category")),
                    shortDescription = item.optString("shortDescription", ""),
                    confidence = item.optDouble("confidence", 0.65).toFloat().coerceIn(0f, 1f),
                    brand = brand,
                    requiresVerification = item.optBoolean("requiresVerification", false),
                    enrichedByAi = true,
                    lastSeenAtMs = now,
                    cropBitmap = crop
                )
            )
        }
        return results
    }

    /**
     * Deep, category-adaptive object analysis for the progressive Object Detail screen.
     */
    suspend fun analyzeObjectDeeply(
        imageBitmap: Bitmap?,
        preliminaryName: String,
        scanMode: ScanMode,
        languageCode: String,
        currency: String
    ): ScanRecord {
        val resized = imageBitmap?.let { downscaleForInference(it, 768) }
        val prompt = buildString {
            appendLine("Perform a thorough, honest visual intelligence analysis of this object: '$preliminaryName'.")
            appendLine("Adapt all sections strictly to the object's category (e.g., do not give electronics specs for a plant, or plant care for a calculator).")
            appendLine("Preferred currency for honest estimated market range (clearly labeled as Estimate): $currency (prioritize Bangladesh market context if BDT).")
            appendLine(langInstruction(languageCode))
            appendLine(safetyGuardrails(scanMode))
        }

        val response = withTimeout(60_000L) {
            deepAnalysisModel.generateContent(
                content {
                    if (resized != null) image(resized)
                    text(prompt)
                }
            )
        }
        val raw = response.text ?: throw IllegalStateException("AI returned an empty analysis.")
        val json = JSONObject(raw)

        return ScanRecord(
            name = json.optString("name", preliminaryName).ifBlank { preliminaryName },
            brand = json.optString("brand", "").takeIf { it.isNotBlank() && it != "null" },
            model = json.optString("model", "").takeIf { it.isNotBlank() && it != "null" },
            category = ScanCategory.fromCode(json.optString("category")).code,
            scanMode = scanMode.code,
            shortDescription = json.optString("shortDescription", ""),
            overview = json.optString("overview", "").takeIf { it.isNotBlank() },
            howItWorks = json.optString("howItWorks", "").takeIf { it.isNotBlank() && it != "null" },
            qualityAnalysis = json.optString("qualityAnalysis", "").takeIf { it.isNotBlank() },
            priceSummary = json.optString("priceSummary", "").takeIf { it.isNotBlank() && it != "null" },
            estimatedPriceBdt = json.optString("estimatedPriceBdt", "").takeIf { it.isNotBlank() && it != "null" },
            confidence = json.optDouble("confidence", 0.75).coerceIn(0.0, 1.0),
            requiresVerification = json.optBoolean("requiresVerification", false),
            uses = json.optStringList("uses"),
            materials = json.optStringList("materials"),
            specifications = json.optStringList("specifications"),
            advantages = json.optStringList("advantages"),
            disadvantages = json.optStringList("disadvantages"),
            safetyWarnings = json.optStringList("safetyWarnings"),
            alternatives = json.optStringList("alternatives"),
            faqs = json.optStringList("faqs")
        )
    }

    /**
     * Universal multilingual OCR & translation (Bengali, English, Arabic, CJK, Hindi, Urdu, European, handwriting).
     */
    suspend fun extractAndTranslateText(
        frame: Bitmap?,
        onDeviceTextHint: String,
        targetLanguage: String
    ): OcrTranslationResult {
        val resized = frame?.let { downscaleForInference(it, 1024) }
        val targetLangName = when (targetLanguage) {
            "en" -> "English"
            "ar" -> "Arabic"
            "hi" -> "Hindi"
            "ja" -> "Japanese"
            "ko" -> "Korean"
            "zh" -> "Chinese"
            "fr" -> "French"
            "de" -> "German"
            "es" -> "Spanish"
            else -> "Bengali (বাংলা)"
        }
        val prompt = buildString {
            appendLine("Extract ALL visible text accurately from this image (printed, packaging, signs, menus, or handwriting).")
            if (onDeviceTextHint.isNotBlank()) {
                appendLine("On-device OCR hint (verify and correct from image): $onDeviceTextHint")
            }
            appendLine("Detect the source language automatically and translate clearly into $targetLangName.")
            appendLine("Provide pronunciation help, sentence explanation (including any safety/expiry warnings on labels), and up to 10 key word-by-word meanings.")
        }

        val response = withTimeout(60_000L) {
            ocrTranslationModel.generateContent(
                content {
                    if (resized != null) image(resized)
                    text(prompt)
                }
            )
        }
        val raw = response.text ?: throw IllegalStateException("OCR translation returned empty output.")
        val json = JSONObject(raw)
        val wordArr = json.optJSONArray("wordMeanings") ?: JSONArray()
        val words = buildList {
            for (i in 0 until wordArr.length()) {
                val obj = wordArr.optJSONObject(i) ?: continue
                val w = obj.optString("word", "")
                val m = obj.optString("meaning", "")
                val p = obj.optString("pronunciation", "")
                if (w.isNotBlank()) add(WordMeaning(w, m, p))
            }
        }
        return OcrTranslationResult(
            detectedLanguage = json.optString("detectedLanguage", "Unknown"),
            originalText = json.optString("originalText", onDeviceTextHint),
            translatedText = json.optString("translatedText", ""),
            targetLanguage = targetLanguage,
            pronunciation = json.optString("pronunciation", ""),
            sentenceExplanation = json.optString("sentenceExplanation", ""),
            wordMeanings = words,
            fromOfflineMlKit = false
        )
    }

    /**
     * Live Product Research & Bangladesh-First Price Discovery using Gemini Google Search Grounding.
     * Never fabricates URLs: uses genuine grounding chunks plus verified Bangladeshi marketplace search links.
     */
    suspend fun researchProductAndPrices(
        name: String,
        brand: String?,
        model: String?,
        currency: String,
        languageCode: String
    ): PriceResearchResult {
        val querySubject = listOfNotNull(brand, model, name)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" ")
            .ifBlank { name }

        val prompt = buildString {
            appendLine("Research current market pricing and availability for: $querySubject")
            appendLine("Prioritize Bangladesh retailers (Daraz Bangladesh, Star Tech, Ryans, Pickaboo, official Bangladesh brand stores) and include international reference only if helpful.")
            appendLine("Preferred currency: $currency.")
            appendLine(langInstruction(languageCode))
            appendLine("STRICT ANTI-HALLUCINATION RULES:")
            appendLine("- Never fabricate prices or fake product URLs.")
            appendLine("- Clearly distinguish live verified retailer listings from general market estimates.")
            appendLine("- Note variant differences (e.g., RAM/storage, size, official vs unofficial warranty) if relevant.")
            appendLine("- If exact live pricing is unavailable, explicitly state that live pricing could not be verified.")
            appendLine("Format your response cleanly with:")
            appendLine("ESTIMATED_RANGE: <short range in $currency or 'Live pricing unavailable'>")
            appendLine("SUMMARY: <concise grounded market & price comparison paragraph>")
            appendLine("ALTERNATIVES: <3 comma-separated comparable or cheaper/better alternatives>")
        }

        val response = withTimeout(60_000L) {
            groundedSearchModel.generateContent(prompt)
        }
        val text = response.text.orEmpty()

        // Extract genuine grounded web sources from Gemini Grounding Metadata (never fabricated!)
        val groundedListings = mutableListOf<PriceListing>()
        val chunks = response.candidates
            .firstOrNull()
            ?.groundingMetadata
            ?.groundingChunks
            .orEmpty()

        for (chunk in chunks.take(6)) {
            val web = chunk.web ?: continue
            val uri = web.uri ?: continue
            val title = web.title?.ifBlank { uri } ?: uri
            groundedListings.add(
                PriceListing(
                    retailer = title.take(100),
                    price = if (languageCode == "bn") "লিংকে লাইভ দাম দেখুন" else "View live listing",
                    currency = currency,
                    availability = if (languageCode == "bn") "ওয়েব সোর্স (Google Search)" else "Grounded web source",
                    url = uri,
                    sourceType = "grounded"
                )
            )
        }

        // Always append direct verified Bangladesh marketplace search links so users can check real-time prices with 1 tap
        val encodedQuery = Uri.encode(querySubject)
        val bdRetailers = listOf(
            PriceListing(
                retailer = "Daraz Bangladesh",
                price = if (languageCode == "bn") "লাইভ দাম দেখুন" else "Check live price",
                currency = "BDT",
                availability = "daraz.com.bd",
                url = "https://www.daraz.com.bd/catalog/?q=$encodedQuery",
                sourceType = "search_link"
            ),
            PriceListing(
                retailer = "Star Tech BD",
                price = if (languageCode == "bn") "লাইভ দাম দেখুন" else "Check live price",
                currency = "BDT",
                availability = "startech.com.bd",
                url = "https://www.startech.com.bd/product/search?search=$encodedQuery",
                sourceType = "search_link"
            ),
            PriceListing(
                retailer = "Ryans Computers",
                price = if (languageCode == "bn") "লাইভ দাম দেখুন" else "Check live price",
                currency = "BDT",
                availability = "ryans.com",
                url = "https://www.ryans.com/search?q=$encodedQuery",
                sourceType = "search_link"
            ),
            PriceListing(
                retailer = "Pickaboo Bangladesh",
                price = if (languageCode == "bn") "লাইভ দাম দেখুন" else "Check live price",
                currency = "BDT",
                availability = "pickaboo.com",
                url = "https://www.pickaboo.com/search/?q=$encodedQuery",
                sourceType = "search_link"
            )
        )

        val estimatedRange = text.lines()
            .firstOrNull { it.startsWith("ESTIMATED_RANGE:", ignoreCase = true) }
            ?.substringAfter(":")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: if (languageCode == "bn") "লাইভ বাজারদর যাচাই করুন" else "Verify live marketplace pricing"

        val summary = text.lines()
            .firstOrNull { it.startsWith("SUMMARY:", ignoreCase = true) }
            ?.substringAfter(":")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: text.take(1800)

        val alternatives = text.lines()
            .firstOrNull { it.startsWith("ALTERNATIVES:", ignoreCase = true) }
            ?.substringAfter(":")
            ?.split(",", "\n")
            ?.map { it.trim().removePrefix("-").removePrefix("•").trim() }
            ?.filter { it.isNotBlank() }
            ?.take(6)
            .orEmpty()

        return PriceResearchResult(
            estimatedPriceRange = estimatedRange,
            priceSummary = summary,
            listings = (groundedListings + bdRetailers).take(10),
            alternatives = alternatives
        )
    }

    /**
     * Multi-object AI Comparison (2 to 4 objects).
     */
    suspend fun compareObjects(
        scans: List<ScanRecord>,
        languageCode: String,
        currency: String
    ): ComparisonAnalysisResult {
        val objectSummaries = scans.mapIndexed { idx, s ->
            """
            Object ${idx + 1}: ${s.name}
            Category: ${s.category}
            Brand/Model: ${s.brand.orEmpty()} ${s.model.orEmpty()}
            Description: ${s.shortDescription}
            Specs: ${s.specifications.joinToString("; ")}
            Materials: ${s.materials.joinToString(", ")}
            Price ($currency): ${s.estimatedPriceBdt ?: "Unknown"}
            Pros: ${s.advantages.joinToString("; ")}
            Cons: ${s.disadvantages.joinToString("; ")}
            """.trimIndent()
        }.joinToString("\n\n")

        val prompt = buildString {
            appendLine("Compare these ${scans.size} scanned objects side-by-side honestly:")
            appendLine(objectSummaries)
            appendLine("Include dimensions for: Specifications, Materials, Build & Quality, Main Uses, Advantages & Limitations, Price ($currency), and Value for Money.")
            appendLine("Do not invent missing specs; mark unknown details transparently.")
            appendLine(langInstruction(languageCode))
        }

        val response = withTimeout(60_000L) {
            comparisonModel.generateContent(prompt)
        }
        val raw = response.text ?: throw IllegalStateException("Comparison returned empty text.")
        val json = JSONObject(raw)
        val dimArr = json.optJSONArray("dimensions") ?: JSONArray()
        val dimensions = buildList {
            for (i in 0 until dimArr.length()) {
                val obj = dimArr.optJSONObject(i) ?: continue
                add(
                    ComparisonDimension(
                        criterion = obj.optString("criterion", ""),
                        valuesSummary = obj.optString("valuesSummary", ""),
                        highlight = obj.optString("highlight", "")
                    )
                )
            }
        }
        return ComparisonAnalysisResult(
            title = json.optString("title", scans.joinToString(" vs ") { it.name }.take(180)),
            summary = json.optString("summary", ""),
            winnerVerdict = json.optString("winnerVerdict", ""),
            dimensions = dimensions
        )
    }

    /**
     * Context-aware streaming conversational AI assistant.
     */
    fun streamAssistantAnswer(
        question: String,
        activeObject: ScanRecord?,
        history: List<AssistantMessage>,
        languageCode: String,
        currency: String
    ): Flow<String> = flow {
        val systemContext = buildString {
            appendLine("You are the AI Universal Scanner Visual Intelligence Assistant.")
            appendLine(langInstruction(languageCode))
            appendLine("Preferred market & currency: Bangladesh / $currency.")
            appendLine("Be concise, genuinely helpful, honest about uncertainty, and never fabricate specs, prices, or authenticity guarantees.")
            if (activeObject != null) {
                appendLine("\nCURRENTLY SELECTED SCANNED OBJECT CONTEXT:")
                appendLine("- Name: ${activeObject.name}")
                if (!activeObject.brand.isNullOrBlank()) appendLine("- Brand: ${activeObject.brand}")
                if (!activeObject.model.isNullOrBlank()) appendLine("- Model: ${activeObject.model}")
                appendLine("- Category: ${activeObject.category}")
                appendLine("- Summary: ${activeObject.shortDescription}")
                if (!activeObject.overview.isNullOrBlank()) appendLine("- Overview: ${activeObject.overview}")
                if (!activeObject.qualityAnalysis.isNullOrBlank()) appendLine("- Quality: ${activeObject.qualityAnalysis}")
                if (!activeObject.estimatedPriceBdt.isNullOrBlank()) appendLine("- Price Context: ${activeObject.estimatedPriceBdt}")
                if (activeObject.materials.isNotEmpty()) appendLine("- Materials: ${activeObject.materials.joinToString(", ")}")
                if (activeObject.safetyWarnings.isNotEmpty()) appendLine("- Safety: ${activeObject.safetyWarnings.joinToString("; ")}")
            }
            val recentTurns = history.takeLast(8)
            if (recentTurns.isNotEmpty()) {
                appendLine("\nRECENT CONVERSATION:")
                recentTurns.forEach { msg ->
                    appendLine("${msg.role.uppercase()}: ${msg.text.take(400)}")
                }
            }
            appendLine("\nUSER QUESTION: $question")
        }

        val accumulated = StringBuilder()
        try {
            withTimeout(60_000L) {
                assistantModel.generateContentStream(systemContext).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        accumulated.append(piece)
                        emit(accumulated.toString())
                    }
                }
            }
            if (accumulated.isBlank()) {
                throw IllegalStateException("AI assistant returned an empty response.")
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Assistant stream timed out", e)
            throw IllegalStateException(
                if (languageCode == "bn") "উত্তর আসতে সময় বেশি লেগেছে। আবার চেষ্টা করুন।"
                else "Response timed out after 60 seconds. Please try again."
            )
        } catch (e: CancellationException) {
            throw e
        }
    }

    private fun safeCrop(source: Bitmap, normBox: RectF): Bitmap? {
        return try {
            val left = (normBox.left * source.width).toInt().coerceIn(0, source.width - 1)
            val top = (normBox.top * source.height).toInt().coerceIn(0, source.height - 1)
            val right = (normBox.right * source.width).toInt().coerceIn(left + 1, source.width)
            val bottom = (normBox.bottom * source.height).toInt().coerceIn(top + 1, source.height)
            val width = (right - left).coerceAtLeast(1)
            val height = (bottom - top).coerceAtLeast(1)
            Bitmap.createBitmap(source, left, top, width, height)
        } catch (e: Exception) {
            Log.w(TAG, "Crop failed: ${e.message}")
            null
        }
    }

    private fun JSONObject.optStringList(key: String): List<String> {
        val arr = optJSONArray(key) ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val s = arr.optString(i, "").trim()
                if (s.isNotBlank()) add(s)
            }
        }
    }
}
