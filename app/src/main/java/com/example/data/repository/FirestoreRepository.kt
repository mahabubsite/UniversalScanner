package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.awaitResult
import com.example.core.handleFirestoreError
import com.example.data.model.AssistantMessage
import com.example.data.model.ObjectComparison
import com.example.data.model.ScanRecord
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

class FirestoreRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        }
        return uid
    }

    // --- User Profile & Preferences ---

    fun observeUserProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val uid = user.uid
        val docRef = db.collection("users").document(uid)
        val path = docRef.path
        return try {
            val snap = docRef.get().awaitResult()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to (user.displayName?.takeIf { it.isNotBlank() } ?: "Scanner User").take(100),
                    "email" to user.email?.take(200),
                    "photoUrl" to user.photoUrl?.toString()?.take(500),
                    "preferredLanguage" to "bn",
                    "themeMode" to "light",
                    "powerMode" to "balanced",
                    "currency" to "BDT",
                    "voiceAutoSpeak" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).awaitResult()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePreferences(
        preferredLanguage: String? = null,
        themeMode: String? = null,
        powerMode: String? = null,
        currency: String? = null,
        voiceAutoSpeak: Boolean? = null
    ): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            path = docRef.path
            val updates = buildMap<String, Any> {
                if (preferredLanguage in listOf("bn", "en")) put("preferredLanguage", preferredLanguage!!)
                if (themeMode in listOf("light", "dark", "system")) put("themeMode", themeMode!!)
                if (powerMode in listOf("battery", "balanced", "accurate")) put("powerMode", powerMode!!)
                if (currency in listOf("BDT", "USD")) put("currency", currency!!)
                if (voiceAutoSpeak != null) put("voiceAutoSpeak", voiceAutoSpeak)
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.update(updates).awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Scans & Saved Knowledge ---

    fun observeScans(): Flow<List<ScanRecord>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/scans"
        emitAll(
            db.collection("users").document(uid).collection("scans")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ScanRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun createScan(record: ScanRecord): Result<String> {
        var path = "users/unknown/scans"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("scans").document()
            path = docRef.path
            val payload = mapOf<String, Any?>(
                "userId" to uid,
                "name" to record.name.ifBlank { "Unknown Object" }.take(200),
                "brand" to record.brand?.takeIf { it.isNotBlank() }?.take(120),
                "model" to record.model?.takeIf { it.isNotBlank() }?.take(120),
                "category" to record.categoryEnum().code,
                "scanMode" to record.scanMode,
                "shortDescription" to record.shortDescription.take(1000),
                "overview" to record.overview?.take(3000),
                "howItWorks" to record.howItWorks?.take(3000),
                "qualityAnalysis" to record.qualityAnalysis?.take(2500),
                "priceSummary" to record.priceSummary?.take(2000),
                "estimatedPriceBdt" to record.estimatedPriceBdt?.take(200),
                "extractedText" to record.extractedText?.take(5000),
                "translatedText" to record.translatedText?.take(5000),
                "detectedLanguage" to record.detectedLanguage?.take(80),
                "confidence" to record.confidence.coerceIn(0.0, 1.0),
                "requiresVerification" to record.requiresVerification,
                "saved" to record.saved,
                "uses" to record.uses.take(20).map { it.take(300) },
                "materials" to record.materials.take(20).map { it.take(200) },
                "specifications" to record.specifications.take(20).map { it.take(300) },
                "advantages" to record.advantages.take(20).map { it.take(300) },
                "disadvantages" to record.disadvantages.take(20).map { it.take(300) },
                "safetyWarnings" to record.safetyWarnings.take(20).map { it.take(300) },
                "alternatives" to record.alternatives.take(20).map { it.take(300) },
                "faqs" to record.faqs.take(20).map { it.take(500) },
                "priceListings" to record.priceListings.take(10),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).awaitResult()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleScanSaved(scanId: String, saved: Boolean): Result<Unit> {
        var path = "users/unknown/scans/$scanId"
        return try {
            val uid = requireUserId()
            require(scanId.isNotBlank()) { "Scan ID cannot be blank" }
            val docRef = db.collection("users").document(uid).collection("scans").document(scanId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "saved" to saved,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateScanEnrichment(scanId: String, updated: ScanRecord): Result<Unit> {
        var path = "users/unknown/scans/$scanId"
        return try {
            val uid = requireUserId()
            require(scanId.isNotBlank()) { "Scan ID cannot be blank" }
            val docRef = db.collection("users").document(uid).collection("scans").document(scanId)
            path = docRef.path
            val payload = mapOf<String, Any?>(
                "name" to updated.name.ifBlank { "Unknown Object" }.take(200),
                "brand" to updated.brand?.takeIf { it.isNotBlank() }?.take(120),
                "model" to updated.model?.takeIf { it.isNotBlank() }?.take(120),
                "category" to updated.categoryEnum().code,
                "shortDescription" to updated.shortDescription.take(1000),
                "overview" to updated.overview?.take(3000),
                "howItWorks" to updated.howItWorks?.take(3000),
                "qualityAnalysis" to updated.qualityAnalysis?.take(2500),
                "priceSummary" to updated.priceSummary?.take(2000),
                "estimatedPriceBdt" to updated.estimatedPriceBdt?.take(200),
                "extractedText" to updated.extractedText?.take(5000),
                "translatedText" to updated.translatedText?.take(5000),
                "detectedLanguage" to updated.detectedLanguage?.take(80),
                "confidence" to updated.confidence.coerceIn(0.0, 1.0),
                "requiresVerification" to updated.requiresVerification,
                "uses" to updated.uses.take(20).map { it.take(300) },
                "materials" to updated.materials.take(20).map { it.take(200) },
                "specifications" to updated.specifications.take(20).map { it.take(300) },
                "advantages" to updated.advantages.take(20).map { it.take(300) },
                "disadvantages" to updated.disadvantages.take(20).map { it.take(300) },
                "safetyWarnings" to updated.safetyWarnings.take(20).map { it.take(300) },
                "alternatives" to updated.alternatives.take(20).map { it.take(300) },
                "faqs" to updated.faqs.take(20).map { it.take(500) },
                "priceListings" to updated.priceListings.take(10),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.update(payload).awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteScan(scanId: String): Result<Unit> {
        var path = "users/unknown/scans/$scanId"
        return try {
            val uid = requireUserId()
            require(scanId.isNotBlank()) { "Scan ID cannot be blank" }
            val docRef = db.collection("users").document(uid).collection("scans").document(scanId)
            path = docRef.path
            docRef.delete().awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun clearAllScans(): Result<Unit> {
        var path = "users/unknown/scans"
        return try {
            val uid = requireUserId()
            path = "users/$uid/scans"
            val snap = db.collection("users").document(uid).collection("scans").get().awaitResult()
            val batch = db.batch()
            snap.documents.forEach { batch.delete(it.reference) }
            batch.commit().awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Object Comparisons ---

    fun observeComparisons(): Flow<List<ObjectComparison>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/comparisons"
        emitAll(
            db.collection("users").document(uid).collection("comparisons")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(30)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ObjectComparison::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun createComparison(comparison: ObjectComparison): Result<String> {
        var path = "users/unknown/comparisons"
        return try {
            val uid = requireUserId()
            require(comparison.objectIds.size in 2..4) { "Comparison requires 2 to 4 objects" }
            val docRef = db.collection("users").document(uid).collection("comparisons").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "title" to comparison.title.ifBlank { "Object Comparison" }.take(200),
                "objectIds" to comparison.objectIds.take(4),
                "objectNames" to comparison.objectNames.take(4).map { it.take(150) },
                "summary" to comparison.summary.take(3000),
                "winnerVerdict" to comparison.winnerVerdict.take(1500),
                "dimensions" to comparison.dimensions.take(15),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).awaitResult()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteComparison(comparisonId: String): Result<Unit> {
        var path = "users/unknown/comparisons/$comparisonId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("comparisons").document(comparisonId)
            path = docRef.path
            docRef.delete().awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- AI Assistant Conversations ---

    fun observeConversations(): Flow<List<AssistantMessage>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/conversations"
        emitAll(
            db.collection("users").document(uid).collection("conversations")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limitToLast(80)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AssistantMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun addConversationMessage(
        role: String,
        text: String,
        language: String,
        contextObjectId: String? = null,
        contextObjectName: String? = null
    ): Result<String> {
        var path = "users/unknown/conversations"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("conversations").document()
            path = docRef.path
            val payload = mapOf<String, Any?>(
                "userId" to uid,
                "role" to if (role == "model") "model" else "user",
                "text" to text.trim().ifBlank { "..." }.take(10000),
                "language" to if (language == "en") "en" else "bn",
                "contextObjectId" to contextObjectId?.takeIf { it.isNotBlank() }?.take(128),
                "contextObjectName" to contextObjectName?.takeIf { it.isNotBlank() }?.take(200),
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).awaitResult()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun clearConversations(): Result<Unit> {
        var path = "users/unknown/conversations"
        return try {
            val uid = requireUserId()
            path = "users/$uid/conversations"
            val snap = db.collection("users").document(uid).collection("conversations").get().awaitResult()
            val batch = db.batch()
            snap.documents.forEach { batch.delete(it.reference) }
            batch.commit().awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserData(): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val userDoc = db.collection("users").document(uid)
            for (sub in listOf("scans", "comparisons", "conversations")) {
                val snap = userDoc.collection(sub).get().awaitResult()
                val batch = db.batch()
                snap.documents.forEach { batch.delete(it.reference) }
                batch.commit().awaitResult()
            }
            userDoc.delete().awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun handleFlowError(error: Throwable, op: OperationType, path: String, uid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }
}
