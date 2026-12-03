package com.example.data

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject

enum class OperationType { CREATE, UPDATE, DELETE, LIST, GET, WRITE }

class BackroomsCloudRepository(
    private val context: Context,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.applicationContext.getString(R.string.firestore_database_id)
    ),
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val appContext = context.applicationContext

    fun currentUser(): FirebaseUser? = auth.currentUser

    fun isCreatorSignedIn(): Boolean {
        val user = auth.currentUser ?: return false
        return user.isEmailVerified &&
            user.email.equals(AgePolicy.CREATOR_EMAIL, ignoreCase = true)
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Conecta tu sesión de Google para usar funciones en línea.")
    }

    private fun handleFirestoreError(
        error: Throwable,
        operationType: OperationType,
        path: String
    ) {
        val u = auth.currentUser
        val payload = JSONObject().apply {
            put("error", error.message ?: "Unknown Firestore error")
            put("operationType", operationType.name.lowercase())
            put("path", path)
            put(
                "authInfo",
                JSONObject().apply {
                    put("userId", u?.uid ?: "")
                    put("email", u?.email ?: "")
                    put("emailVerified", u?.isEmailVerified ?: false)
                }
            )
        }
        Log.e("FirestoreError", payload.toString(), error)
    }

    suspend fun attemptSilentGoogleSignIn(): Result<FirebaseUser?> {
        auth.currentUser?.let { return Result.success(it) }
        val clientId = runCatching { appContext.getString(R.string.default_web_client_id) }.getOrNull()
            ?: return Result.success(null)
        return try {
            val cm = CredentialManager.create(appContext)
            val option = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(clientId)
                .setAutoSelectEnabled(true)
                .build()
            val req = GetCredentialRequest.Builder().addCredentialOption(option).build()
            val cred = cm.getCredential(appContext, req).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(cred.data).idToken
                auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
                Result.success(auth.currentUser)
            } else {
                Result.success(null)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.success(null)
        }
    }

    suspend fun interactiveGoogleSignIn(activity: Activity): Result<FirebaseUser> {
        val clientId = try {
            appContext.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            return Result.failure(IllegalStateException("Falta configuración de Google Sign-In (default_web_client_id)."))
        }
        val cm = CredentialManager.create(activity)
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()
        return try {
            val cred = cm.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                val signedUser = auth.currentUser
                    ?: return Result.failure(IllegalStateException("No se pudo iniciar sesión con Google."))
                Result.success(signedUser)
            } else {
                Result.failure(IllegalStateException("Tipo de credencial inesperado."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In cancelled or dismissed: ${e.message}", e)
            Result.failure(e)
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            Result.failure(e)
        }
    }

    suspend fun signOutCloud() {
        withContext(NonCancellable) {
            try {
                CredentialManager.create(appContext).clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                auth.signOut()
            }
        }
    }

    suspend fun syncAccountProfile(account: LocalPlayerAccount): Result<FsPlayerAccount> {
        var docPath = "accounts/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val cleanUsername = account.username.trim().take(24)
            require(cleanUsername.length in 3..24) { "El nombre de usuario debe tener entre 3 y 24 caracteres." }
            require(account.age in AgePolicy.MIN_AGE_ALLOWED..AgePolicy.MAX_AGE_ALLOWED) {
                "La edad debe estar entre ${AgePolicy.MIN_AGE_ALLOWED} y ${AgePolicy.MAX_AGE_ALLOWED} años."
            }
            val ref = db.collection("accounts").document(uid)
            docPath = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                val createPayload = mapOf(
                    "userId" to uid,
                    "username" to cleanUsername,
                    "passwordHash" to account.passwordHash,
                    "gender" to account.gender.name,
                    "birthYear" to account.birthYear,
                    "birthMonth" to account.birthMonth,
                    "birthDay" to account.birthDay,
                    "age" to account.age,
                    "ageTier" to account.ageTier.name,
                    "ageField" to account.ageField.name,
                    "ageVerifiedWithCamera" to account.ageVerifiedWithCamera,
                    "chatApprovedByCreator" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(createPayload).await()
            } else {
                val updatePayload = mapOf(
                    "username" to cleanUsername,
                    "passwordHash" to account.passwordHash,
                    "gender" to account.gender.name,
                    "birthYear" to account.birthYear,
                    "birthMonth" to account.birthMonth,
                    "birthDay" to account.birthDay,
                    "age" to account.age,
                    "ageTier" to account.ageTier.name,
                    "ageField" to account.ageField.name,
                    "ageVerifiedWithCamera" to account.ageVerifiedWithCamera,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.update(updatePayload).await()
            }
            val refreshed = ref.get().await()
                .toObject(FsPlayerAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: FsPlayerAccount(id = uid, userId = uid, username = cleanUsername)
            Result.success(refreshed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeMyAccount(uid: String): Flow<FsPlayerAccount?> = flow {
        val activeUid = auth.currentUser?.uid
        if (activeUid.isNullOrBlank() || activeUid != uid) {
            emit(null)
            return@flow
        }
        val path = "accounts/$uid"
        emitAll(
            db.collection("accounts").document(uid)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(FsPlayerAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val ex = fsErr ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeMyChatPermission(uid: String): Flow<FsChatPermissionRequest?> = flow {
        val activeUid = auth.currentUser?.uid
        if (activeUid.isNullOrBlank() || activeUid != uid) {
            emit(null)
            return@flow
        }
        val path = "chatPermissions/$uid"
        emitAll(
            db.collection("chatPermissions").document(uid)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(
                        FsChatPermissionRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val ex = fsErr ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun requestKidsChatPermission(account: LocalPlayerAccount): Result<Unit> {
        var docPath = "chatPermissions/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            require(account.ageField == AgeField.FIELD_KIDS_5_12 && account.age in 5..12) {
                "Solo las cuentas de Backrooms [REDACTED] (5–11 años) solicitan permiso al creador."
            }
            val ref = db.collection("chatPermissions").document(uid)
            docPath = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "username" to account.username.trim().take(24),
                        "age" to account.age,
                        "ageField" to AgeField.FIELD_KIDS_5_12.name,
                        "status" to ChatPermissionStatus.PENDING.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val existingStatus = snap.getString("status")
                if (existingStatus == ChatPermissionStatus.DENIED.name) {
                    ref.update(
                        mapOf(
                            "status" to ChatPermissionStatus.PENDING.name,
                            "username" to account.username.trim().take(24),
                            "age" to account.age,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeCreatorChatRequests(): Flow<List<FsChatPermissionRequest>> = flow {
        val activeUid = auth.currentUser?.uid
        if (activeUid.isNullOrBlank() || !isCreatorSignedIn()) {
            emit(emptyList())
            return@flow
        }
        val path = "chatPermissions"
        emitAll(
            db.collection("chatPermissions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        FsChatPermissionRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val ex = fsErr ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == activeUid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun decideKidsChatPermission(targetUid: String, approve: Boolean): Result<Unit> {
        var docPath = "chatPermissions/$targetUid"
        return try {
            requireUserId()
            require(isCreatorSignedIn()) { "Solo el Creador puede aprobar o rechazar solicitudes de chat." }
            require(targetUid.isNotBlank()) { "UID inválido." }
            val nextStatus = if (approve) ChatPermissionStatus.APPROVED.name else ChatPermissionStatus.DENIED.name
            val permRef = db.collection("chatPermissions").document(targetUid)
            docPath = permRef.path
            permRef.update(
                mapOf(
                    "status" to nextStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val accRef = db.collection("accounts").document(targetUid)
            docPath = accRef.path
            if (accRef.get().await().exists()) {
                accRef.update(
                    mapOf(
                        "chatApprovedByCreator" to approve,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeChatMessages(ageField: AgeField): Flow<List<FsChatMessage>> = flow {
        val activeUid = auth.currentUser?.uid
        if (activeUid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "chatChannels/${ageField.name}/messages"
        emitAll(
            db.collection("chatChannels")
                .document(ageField.name)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limitToLast(60)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FsChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val ex = fsErr ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == activeUid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun sendChatMessage(account: LocalPlayerAccount, rawText: String): Result<Unit> {
        var docPath = "chatChannels/${account.ageField.name}/messages"
        return try {
            val uid = requireUserId()
            val clean = rawText.trim().take(300)
            require(clean.isNotEmpty()) { "Escribe un mensaje antes de enviar." }
            val ref = db.collection("chatChannels")
                .document(account.ageField.name)
                .collection("messages")
                .document()
            docPath = ref.path
            ref.set(
                mapOf(
                    "senderId" to uid,
                    "senderName" to account.username.trim().take(24),
                    "ageField" to account.ageField.name,
                    "text" to clean,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    fun observeMultiplayerRooms(ageField: AgeField): Flow<List<FsMultiplayerRoom>> = flow {
        val activeUid = auth.currentUser?.uid
        if (activeUid.isNullOrBlank() || ageField == AgeField.FIELD_KIDS_5_12) {
            emit(emptyList())
            return@flow
        }
        val path = "multiplayerRooms"
        emitAll(
            db.collection("multiplayerRooms")
                .whereEqualTo("ageField", ageField.name)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        FsMultiplayerRoom::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val ex = fsErr ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == activeUid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createMultiplayerRoom(
        account: LocalPlayerAccount,
        roomName: String,
        levelId: LevelId
    ): Result<String> {
        var docPath = "multiplayerRooms"
        return try {
            val uid = requireUserId()
            require(account.ageField != AgeField.FIELD_KIDS_5_12) {
                "El multijugador está bloqueado en Backrooms [REDACTED] (5–11 años)."
            }
            require(account.ageVerifiedWithCamera) {
                "Verifica tu edad con la cámara antes de crear salas multijugador."
            }
            val cleanRoom = roomName.trim().take(40)
            require(cleanRoom.length in 3..40) { "El nombre de la sala debe tener entre 3 y 40 caracteres." }

            val roomRef = db.collection("multiplayerRooms").document()
            docPath = roomRef.path
            roomRef.set(
                mapOf(
                    "hostUid" to uid,
                    "roomName" to cleanRoom,
                    "ageField" to account.ageField.name,
                    "levelId" to levelId.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(roomRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    fun observeRoomPlayers(roomId: String): Flow<List<FsMultiplayerPlayer>> = flow {
        val activeUid = auth.currentUser?.uid
        if (activeUid.isNullOrBlank() || roomId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "multiplayerRooms/$roomId/players"
        emitAll(
            db.collection("multiplayerRooms")
                .document(roomId)
                .collection("players")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        FsMultiplayerPlayer::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val ex = fsErr ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == activeUid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun upsertPlayerPose(
        roomId: String,
        account: LocalPlayerAccount,
        levelId: LevelId,
        x: Float,
        z: Float,
        yawDeg: Float,
        voiceSpeaking: Boolean,
        voiceMicLevel: Float
    ): Result<Unit> {
        var docPath = "multiplayerRooms/$roomId/players/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            if (account.ageField == AgeField.FIELD_KIDS_5_12 || !account.ageVerifiedWithCamera) {
                return Result.failure(IllegalStateException("Cuenta no habilitada para multijugador."))
            }
            val playerRef = db.collection("multiplayerRooms")
                .document(roomId)
                .collection("players")
                .document(uid)
            docPath = playerRef.path
            val snap = playerRef.get().await()
            val cleanLevel = levelId.name
            val clampedLevel = voiceMicLevel.coerceIn(0f, 1f).toDouble()
            if (!snap.exists()) {
                playerRef.set(
                    mapOf(
                        "userId" to uid,
                        "username" to account.username.trim().take(24),
                        "gender" to account.gender.name,
                        "ageField" to account.ageField.name,
                        "levelId" to cleanLevel,
                        "x" to x.toDouble(),
                        "z" to z.toDouble(),
                        "yawDeg" to yawDeg.toDouble(),
                        "voiceSpeaking" to voiceSpeaking,
                        "voiceMicLevel" to clampedLevel,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                playerRef.update(
                    mapOf(
                        "username" to account.username.trim().take(24),
                        "gender" to account.gender.name,
                        "levelId" to cleanLevel,
                        "x" to x.toDouble(),
                        "z" to z.toDouble(),
                        "yawDeg" to yawDeg.toDouble(),
                        "voiceSpeaking" to voiceSpeaking,
                        "voiceMicLevel" to clampedLevel,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun leaveRoom(roomId: String): Result<Unit> {
        var docPath = "multiplayerRooms/$roomId/players/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val playerRef = db.collection("multiplayerRooms")
                .document(roomId)
                .collection("players")
                .document(uid)
            docPath = playerRef.path
            playerRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
