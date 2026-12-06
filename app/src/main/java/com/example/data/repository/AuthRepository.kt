package com.example.data.repository

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.extractRootFirestoreError
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.BusSection
import com.example.data.model.RoleGrant
import com.example.data.model.UniUser
import com.example.data.model.UserRole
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
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "AuthRepository"
private const val BOOTSTRAP_ADMIN_EMAIL = "faizanshabbir.codes@gmail.com"

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(context, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
    scope.launch {
        try {
            val activity = context as? Activity
                ?: throw IllegalStateException("Activity context required for Google Sign-In")
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type returned by Google Sign-In.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "Sign in failed")
        }
    }
}

fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}

class AuthRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUser(): FirebaseUser =
        auth.currentUser ?: throw IllegalStateException("User must be signed in with Google.")

    fun isBootstrapAdmin(): Boolean =
        auth.currentUser?.email?.equals(BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true) == true &&
            auth.currentUser?.isEmailVerified == true

    fun observeCurrentUserProfile(uid: String): Flow<UniUser?> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(UniUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val root = extractRootFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(root, OperationType.GET, path)
                    }
                    throw root
                }
        )
    }

    suspend fun checkPendingRoleGrant(): RoleGrant? {
        val email = auth.currentUser?.email?.lowercase()?.trim() ?: return null
        val path = "role_grants/$email"
        return try {
            val snap = db.collection("role_grants").document(email).get().await()
            if (snap.exists()) {
                snap.toObject(RoleGrant::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else {
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            null
        }
    }

    suspend fun ensureBootstrapAdminProfile(): Result<UniUser> {
        return try {
            val user = requireUser()
            check(isBootstrapAdmin()) { "Not authorized as bootstrap administrator." }
            val docRef = db.collection("users").document(user.uid)
            val existing = docRef.get().await()
            if (existing.exists()) {
                val parsed = existing.toObject(UniUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (parsed != null) return Result.success(parsed)
            }
            val payload = mapOf(
                "userId" to user.uid,
                "fullName" to (user.displayName?.takeIf { it.isNotBlank() } ?: "UAJK Transport Admin"),
                "identifier" to "ADM-001",
                "email" to (user.email ?: BOOTSTRAP_ADMIN_EMAIL),
                "role" to UserRole.ADMIN.raw,
                "accountStatus" to "active",
                "section" to "All",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            val created = docRef.get().await().toObject(UniUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: UniUser(
                    id = user.uid,
                    userId = user.uid,
                    fullName = payload["fullName"] as String,
                    identifier = "ADM-001",
                    email = payload["email"] as String,
                    role = UserRole.ADMIN.raw,
                    accountStatus = "active",
                    section = "All"
                )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/${auth.currentUser?.uid}")
            Result.failure(e)
        }
    }

    suspend fun registerStudentProfile(
        fullName: String,
        rollNumber: String,
        section: BusSection,
        phone: String?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val user = requireUser()
            val cleanName = fullName.trim()
            val cleanRoll = rollNumber.trim().uppercase()
            require(cleanName.length in 2..100) { "Full name must be 2-100 characters" }
            require(cleanRoll.length in 3..40) { "University roll number must be 3-40 characters" }

            val payload = mutableMapOf<String, Any?>(
                "userId" to user.uid,
                "fullName" to cleanName,
                "identifier" to cleanRoll,
                "email" to (user.email ?: "${user.uid}@student.uajk.edu.pk"),
                "role" to UserRole.STUDENT.raw,
                "accountStatus" to "active",
                "section" to section.raw,
                "phone" to phone?.trim()?.takeIf { it.isNotBlank() }?.take(30),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            db.collection("users").document(user.uid).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun claimRoleGrantProfile(grant: RoleGrant): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val user = requireUser()
            val payload = mutableMapOf<String, Any?>(
                "userId" to user.uid,
                "fullName" to grant.fullName.ifBlank { user.displayName ?: "UniRide Staff" },
                "identifier" to grant.identifier.ifBlank { "STAFF-01" },
                "email" to (user.email ?: grant.email),
                "role" to grant.role,
                "accountStatus" to "active",
                "section" to "All",
                "assignedBusId" to grant.assignedBusId?.takeIf { it.isNotBlank() },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("users").document(user.uid).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateStudentSelection(
        section: BusSection,
        routeId: String?,
        stopId: String?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val updates = mutableMapOf<String, Any>(
                "section" to section.raw,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!routeId.isNullOrBlank()) updates["selectedRouteId"] = routeId
            if (!stopId.isNullOrBlank()) updates["selectedStopId"] = stopId
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateOwnProfile(fullName: String, identifier: String, phone: String?): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val cleanName = fullName.trim()
            val cleanId = identifier.trim()
            require(cleanName.length in 2..100) { "Name must be 2-100 characters" }
            require(cleanId.length in 2..40) { "Identifier must be 2-40 characters" }
            val updates = mutableMapOf<String, Any>(
                "fullName" to cleanName,
                "identifier" to cleanId,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val cleanPhone = phone?.trim()
            if (!cleanPhone.isNullOrBlank()) {
                updates["phone"] = cleanPhone.take(30)
            }
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
