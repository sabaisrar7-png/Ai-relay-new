package com.example.data

import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private const val SETTINGS_DOC_ID = "settings"

/**
 * Firestore repository syncing non-secret user preferences and 3-step Team presets.
 * NEVER stores API keys, cookies, or PII. Always connects to the named database ID.
 */
class PreferencesRepository(private val db: FirebaseFirestore) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            resolveDatabaseId(context.applicationContext)
        )
    )

    companion object {
        private fun resolveDatabaseId(context: Context): String {
            val resId = context.resources.getIdentifier("firestore_database_id", "string", context.packageName)
            if (resId == 0) {
                throw IllegalStateException("firestore_database_id is not configured in this build.")
            }
            val value = context.getString(resId)
            if (value.isBlank()) {
                throw IllegalStateException("firestore_database_id is blank.")
            }
            return value
        }
    }

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observePreferences(): Flow<UserPreferences> = flow {
        val uid = requireUserId()
        val path = "users/$uid/preferences/$SETTINGS_DOC_ID"
        emitAll(
            db.collection("users").document(uid)
                .collection("preferences").document(SETTINGS_DOC_ID)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        UserPreferences::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: UserPreferences()
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun savePreferences(
        preferredGeminiMode: GeminiMode,
        defaultProvider: AiProvider,
        defaultOpenRouterModelId: String,
        defaultRelayOrder: List<AiProvider>,
        hapticsEnabled: Boolean
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/preferences/$SETTINGS_DOC_ID"
        return try {
            val uid = requireUserId()
            val sanitizedModel = defaultOpenRouterModelId.trim().take(120)
                .ifEmpty { OpenRouterModelCatalog.GEMMA_4_FREE }
            val sanitizedOrder = defaultRelayOrder.map { it.name }.take(6)
                .ifEmpty { AiProvider.webViewProviders.map { it.name } }

            val docRef = db.collection("users").document(uid)
                .collection("preferences").document(SETTINGS_DOC_ID)
            docPath = docRef.path

            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                val updatePayload = mapOf(
                    "preferredGeminiMode" to preferredGeminiMode.name,
                    "defaultProvider" to defaultProvider.name,
                    "defaultOpenRouterModelId" to sanitizedModel,
                    "copyOnlyLocked" to true,
                    "defaultRelayOrder" to sanitizedOrder,
                    "hapticsEnabled" to hapticsEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).await()
            } else {
                val createPayload = mapOf(
                    "preferredGeminiMode" to preferredGeminiMode.name,
                    "defaultProvider" to defaultProvider.name,
                    "defaultOpenRouterModelId" to sanitizedModel,
                    "copyOnlyLocked" to true,
                    "defaultRelayOrder" to sanitizedOrder,
                    "hapticsEnabled" to hapticsEnabled,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeTeamPresets(): Flow<List<TeamPreset>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/teamPresets"
        emitAll(
            db.collection("users").document(uid).collection("teamPresets")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TeamPreset::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveTeamPreset(preset: TeamPreset): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/teamPresets"
        return try {
            val uid = requireUserId()
            val cleanTitle = preset.title.trim().take(60).ifEmpty { "Custom Chain" }
            val cleanDesc = preset.description.trim().take(200)
            val col = db.collection("users").document(uid).collection("teamPresets")
            val isUpdate = preset.id.isNotBlank() && !preset.id.startsWith("builtin_")
            val docRef = if (isUpdate) col.document(preset.id) else col.document()
            docPath = docRef.path

            val baseFields = mutableMapOf<String, Any>(
                "title" to cleanTitle,
                "step1Role" to preset.step1Role.trim().take(40).ifEmpty { "Architect" },
                "step2Role" to preset.step2Role.trim().take(40).ifEmpty { "Specialist" },
                "step3Role" to preset.step3Role.trim().take(40).ifEmpty { "Reviewer" },
                "step1ModelId" to preset.step1ModelId.trim().take(120).ifEmpty { OpenRouterModelCatalog.GEMMA_4_FREE },
                "step2ModelId" to preset.step2ModelId.trim().take(120).ifEmpty { OpenRouterModelCatalog.GLM_5_3_FREE },
                "step3ModelId" to preset.step3ModelId.trim().take(120).ifEmpty { OpenRouterModelCatalog.NEMOTRON_ULTRA_FREE },
                "step1PromptTemplate" to preset.step1PromptTemplate.trim().take(600).ifEmpty { "Plan:\n{{goal}}" },
                "step2PromptTemplate" to preset.step2PromptTemplate.trim().take(600).ifEmpty { "Build:\n{{prev}}" },
                "step3PromptTemplate" to preset.step3PromptTemplate.trim().take(600).ifEmpty { "Review:\n{{prev}}" },
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanDesc.isNotEmpty()) {
                baseFields["description"] = cleanDesc
            }

            if (isUpdate) {
                docRef.update(baseFields).await()
            } else {
                baseFields["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(baseFields).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTeamPreset(presetId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/teamPresets/$presetId"
        return try {
            val uid = requireUserId()
            require(presetId.isNotBlank() && !presetId.startsWith("builtin_")) { "Invalid preset ID" }
            val docRef = db.collection("users").document(uid).collection("teamPresets").document(presetId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
