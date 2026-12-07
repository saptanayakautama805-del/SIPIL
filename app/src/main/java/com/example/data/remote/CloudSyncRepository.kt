package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.model.CivilProject
import com.example.data.model.FinancialTransaction
import com.example.data.model.FloorDesignOption
import com.example.data.model.MaterialItem
import com.example.data.model.StructuralCalculation
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CloudSyncRepository(
    private val db: FirebaseFirestore?,
    private val auth: FirebaseAuth?
) {
    constructor(context: Context) : this(
        db = if (FirebaseApp.getApps(context.applicationContext).isNotEmpty()) {
            runCatching {
                FirebaseFirestore.getInstance(
                    context.applicationContext.getString(R.string.firestore_database_id)
                )
            }.getOrNull()
        } else null,
        auth = if (FirebaseApp.getApps(context.applicationContext).isNotEmpty()) {
            runCatching { Firebase.auth }.getOrNull()
        } else null
    )

    val isConfigured: Boolean
        get() = db != null && auth?.currentUser != null

    private fun requireDb(): FirebaseFirestore =
        db ?: throw IllegalStateException("Firebase belum terkonfigurasi pada build ini; berjalan di mode offline lokal.")

    private fun requireUserId(): String {
        val currentAuth = auth ?: throw IllegalStateException("Firebase Auth belum terkonfigurasi.")
        return currentAuth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google sebelum mengakses Cloud.")
    }

    private fun <T> safeUserSubcollectionFlow(
        userId: String,
        collectionName: String,
        clazz: Class<T>
    ): Flow<List<T>> {
        val firestore = db ?: return emptyFlow()
        val currentAuth = auth ?: return emptyFlow()
        if (currentAuth.currentUser == null) return emptyFlow()
        return flow {
            val uid = requireUserId()
            check(uid == userId) { "UID pengguna berubah." }
            val path = "users/$uid/$collectionName"
            emitAll(
                firestore.collection("users").document(uid).collection(collectionName)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val toLog = firestoreError ?: (error as? Exception)
                        if (toLog != null && currentAuth.currentUser?.uid == uid) {
                            handleFirestoreError(toLog, OperationType.LIST, path)
                        }
                        throw error
                    }
            )
        }
    }

    fun observeProjects(userId: String): Flow<List<CivilProject>> =
        safeUserSubcollectionFlow(userId, "projects", CivilProject::class.java)

    fun observeCalculations(userId: String): Flow<List<StructuralCalculation>> =
        safeUserSubcollectionFlow(userId, "calculations", StructuralCalculation::class.java)

    fun observeMaterials(userId: String): Flow<List<MaterialItem>> =
        safeUserSubcollectionFlow(userId, "materials", MaterialItem::class.java)

    fun observeTransactions(userId: String): Flow<List<FinancialTransaction>> =
        safeUserSubcollectionFlow(userId, "transactions", FinancialTransaction::class.java)

    fun observeFloorDesigns(userId: String): Flow<List<FloorDesignOption>> =
        safeUserSubcollectionFlow(userId, "floor_designs", FloorDesignOption::class.java)

    suspend fun upsertProject(project: CivilProject): Result<Unit> =
        safeWrite("projects", project.id) { uid ->
            project.toCreateMap(uid)
        }

    suspend fun updateProjectProgress(
        projectId: String,
        progressPercent: Long,
        reminderEnabled: Boolean,
        activeDesignOption: String?
    ): Result<Unit> {
        if (!isConfigured) {
            return Result.failure(IllegalStateException("Mode offline lokal: Firebase belum terkonfigurasi."))
        }
        var path = "users/${auth?.currentUser?.uid ?: "none"}/projects/$projectId"
        return try {
            val firestore = requireDb()
            val uid = requireUserId()
            require(projectId.isNotBlank()) { "ID proyek tidak boleh kosong" }
            val ref = firestore.collection("users").document(uid).collection("projects").document(projectId)
            path = ref.path
            val payload = mutableMapOf<String, Any?>(
                "progressPercent" to progressPercent.coerceIn(0L, 100L),
                "reminderEnabled" to reminderEnabled,
                "activeDesignOption" to activeDesignOption?.take(120),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertCalculation(calc: StructuralCalculation): Result<Unit> =
        safeWrite("calculations", calc.id) { uid ->
            calc.toCreateMap(uid)
        }

    suspend fun upsertMaterial(material: MaterialItem): Result<Unit> =
        safeWrite("materials", material.id) { uid ->
            material.toCreateMap(uid)
        }

    suspend fun upsertTransaction(tx: FinancialTransaction): Result<Unit> =
        safeWrite("transactions", tx.id) { uid ->
            tx.toCreateMap(uid)
        }

    suspend fun upsertFloorDesign(design: FloorDesignOption): Result<Unit> =
        safeWrite("floor_designs", design.id) { uid ->
            design.toCreateMap(uid)
        }

    suspend fun deleteDocument(collection: String, docId: String): Result<Unit> {
        if (!isConfigured) {
            return Result.failure(IllegalStateException("Mode offline lokal: Firebase belum terkonfigurasi."))
        }
        var path = "users/${auth?.currentUser?.uid ?: "none"}/$collection/$docId"
        return try {
            val firestore = requireDb()
            val uid = requireUserId()
            require(docId.isNotBlank()) { "ID dokumen kosong" }
            val ref = firestore.collection("users").document(uid).collection(collection).document(docId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private suspend fun safeWrite(
        collection: String,
        docId: String,
        payloadBuilder: (String) -> Map<String, Any>
    ): Result<Unit> {
        if (!isConfigured) {
            return Result.failure(IllegalStateException("Mode offline lokal: Firebase belum terkonfigurasi."))
        }
        var path = "users/${auth?.currentUser?.uid ?: "none"}/$collection/$docId"
        return try {
            val firestore = requireDb()
            val uid = requireUserId()
            val safeId = docId.ifBlank { firestore.collection("users").document(uid).collection(collection).document().id }
            val ref = firestore.collection("users").document(uid).collection(collection).document(safeId)
            path = ref.path
            val snapshot = ref.get().await()
            val payload = payloadBuilder(uid)
            if (snapshot.exists()) {
                val updatePayload = payload.toMutableMap().apply {
                    remove("createdAt")
                    remove("userId")
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                ref.set(updatePayload, SetOptions.merge()).await()
            } else {
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
