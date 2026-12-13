package com.example.linkguard.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.linkguard.R
import com.example.linkguard.data.model.User
import com.example.linkguard.utils.Resource
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/**
 * Autentikasi memakai Firebase Authentication (email + password).
 * Tidak ada lagi mode "login palsu": jika Firebase belum dikonfigurasi,
 * pengguna mendapat pesan error yang jelas.
 */
class AuthRepository(private val context: Context) {

    // Hanya cache nama/email untuk tampilan cepat; BUKAN penentu login.
    private val prefs: SharedPreferences =
        context.getSharedPreferences("linkguard_auth_prefs", Context.MODE_PRIVATE)

    private val firebaseReady: Boolean
        get() = FirebaseApp.getApps(context).isNotEmpty()

    private val firebaseAuth: FirebaseAuth? by lazy {
        if (firebaseReady) FirebaseAuth.getInstance() else null
    }

    private val firestore: FirebaseFirestore? by lazy {
        if (firebaseReady) FirebaseFirestore.getInstance() else null
    }

    suspend fun login(email: String, pass: String): Resource<User> {
        val auth = firebaseAuth
            ?: return Resource.Error(context.getString(R.string.error_firebase_not_configured))

        return try {
            val result = auth.signInWithEmailAndPassword(email.trim(), pass.trim()).await()
            val firebaseUser = result.user
                ?: return Resource.Error(context.getString(R.string.error_login_failed))
            val user = fetchUserFromFirestore(
                uid = firebaseUser.uid,
                fallbackName = firebaseUser.displayName,
                fallbackEmail = firebaseUser.email ?: email.trim()
            )
            cacheUser(user)
            Resource.Success(user)
        } catch (e: Exception) {
            Resource.Error(mapAuthError(e, context.getString(R.string.error_login_failed)))
        }
    }

    suspend fun register(name: String, email: String, pass: String): Resource<User> {
        val auth = firebaseAuth
            ?: return Resource.Error(context.getString(R.string.error_firebase_not_configured))

        return try {
            val result = auth.createUserWithEmailAndPassword(email.trim(), pass.trim()).await()
            val firebaseUser = result.user
                ?: return Resource.Error(context.getString(R.string.error_register_failed))

            // Simpan nama di profil Firebase (ikut ke semua perangkat).
            try {
                firebaseUser.updateProfile(
                    UserProfileChangeRequest.Builder().setDisplayName(name.trim()).build()
                ).await()
            } catch (_: Exception) { /* nama tetap disimpan di Firestore di bawah */ }

            val user = User(uid = firebaseUser.uid, name = name.trim(), email = email.trim())
            try {
                firestore?.collection("users")?.document(user.uid)?.set(user)?.await()
            } catch (_: Exception) { /* profil Firestore gagal tidak membatalkan registrasi */ }

            // Alur aplikasi: setelah daftar, pengguna diminta masuk.
            auth.signOut()
            clearCache()
            Resource.Success(user)
        } catch (e: Exception) {
            Resource.Error(mapAuthError(e, context.getString(R.string.error_register_failed)))
        }
    }

    private suspend fun fetchUserFromFirestore(
        uid: String,
        fallbackName: String?,
        fallbackEmail: String
    ): User {
        val defaultName = fallbackName?.takeIf { it.isNotBlank() } ?: fallbackEmail.substringBefore("@")
        val db = firestore ?: return User(uid = uid, name = defaultName, email = fallbackEmail)
        return try {
            val doc = db.collection("users").document(uid).get().await()
            if (doc.exists()) {
                User(
                    uid = uid,
                    name = doc.getString("name") ?: defaultName,
                    email = doc.getString("email") ?: fallbackEmail,
                    createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis()
                )
            } else {
                User(uid = uid, name = defaultName, email = fallbackEmail)
            }
        } catch (_: Exception) {
            User(uid = uid, name = defaultName, email = fallbackEmail)
        }
    }

    /** Sesi dipegang Firebase (persisten): pengguna tidak perlu login ulang saat app dibuka lagi. */
    fun getCurrentUser(): User? {
        val firebaseUser = firebaseAuth?.currentUser ?: return null
        val cachedName = prefs.getString("user_name", null)
        return User(
            uid = firebaseUser.uid,
            name = cachedName?.takeIf { it.isNotBlank() }
                ?: firebaseUser.displayName?.takeIf { it.isNotBlank() }
                ?: (firebaseUser.email ?: "").substringBefore("@"),
            email = firebaseUser.email ?: ""
        )
    }


    suspend fun updateDisplayName(newName: String): Resource<User> {
        val auth = firebaseAuth ?: return Resource.Error(context.getString(R.string.error_firebase_not_configured))
        val account = auth.currentUser ?: return Resource.Error(context.getString(R.string.error_login_required))
        val cleanName = newName.trim()
        if (cleanName.isBlank()) return Resource.Error(context.getString(R.string.error_name_required))
        return try {
            account.updateProfile(UserProfileChangeRequest.Builder().setDisplayName(cleanName).build()).await()
            firestore?.collection("users")?.document(account.uid)?.update("name", cleanName)?.await()
            val updated = User(uid = account.uid, name = cleanName, email = account.email ?: "")
            cacheUser(updated)
            Resource.Success(updated)
        } catch (e: Exception) {
            Resource.Error(e.localizedMessage ?: context.getString(R.string.error_save_failed))
        }
    }

    suspend fun updateEmail(newEmail: String, currentPassword: String): Resource<Boolean> {
        val auth = firebaseAuth ?: return Resource.Error(context.getString(R.string.error_firebase_not_configured))
        val account = auth.currentUser ?: return Resource.Error(context.getString(R.string.error_login_required))
        val oldEmail = account.email ?: return Resource.Error(context.getString(R.string.error_invalid_credentials))
        val cleanEmail = newEmail.trim()
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            return Resource.Error(context.getString(R.string.error_invalid_email))
        }
        return try {
            val credential = com.google.firebase.auth.EmailAuthProvider.getCredential(oldEmail, currentPassword)
            account.reauthenticate(credential).await()
            account.updateEmail(cleanEmail).await()
            firestore?.collection("users")?.document(account.uid)
                ?.update("email", cleanEmail)?.await()
            cacheUser(User(uid = account.uid, name = account.displayName ?: oldEmail.substringBefore("@"), email = cleanEmail))
            Resource.Success(true)
        } catch (e: Exception) {
            Resource.Error(mapAuthError(e, context.getString(R.string.error_update_email)))
        }
    }

    suspend fun updatePassword(currentPassword: String, newPassword: String): Resource<Boolean> {
        val auth = firebaseAuth ?: return Resource.Error(context.getString(R.string.error_firebase_not_configured))
        val account = auth.currentUser ?: return Resource.Error(context.getString(R.string.error_login_required))
        val email = account.email ?: return Resource.Error(context.getString(R.string.error_invalid_credentials))
        if (newPassword.length < 6) return Resource.Error(context.getString(R.string.error_password_short))
        return try {
            val credential = com.google.firebase.auth.EmailAuthProvider.getCredential(email, currentPassword)
            account.reauthenticate(credential).await()
            account.updatePassword(newPassword).await()
            Resource.Success(true)
        } catch (e: Exception) {
            Resource.Error(mapAuthError(e, context.getString(R.string.error_update_password)))
        }
    }

    fun logout() {
        try {
            firebaseAuth?.signOut()
        } catch (_: Exception) { }
        clearCache()
    }

    private fun cacheUser(user: User) {
        prefs.edit()
            .putString("user_uid", user.uid)
            .putString("user_name", user.name)
            .putString("user_email", user.email)
            .apply()
    }

    private fun clearCache() {
        prefs.edit().clear().apply()
    }

    private fun mapAuthError(e: Exception, fallback: String): String = when (e) {
        is FirebaseAuthInvalidUserException,
        is FirebaseAuthInvalidCredentialsException -> context.getString(R.string.error_invalid_credentials)
        is FirebaseAuthUserCollisionException -> context.getString(R.string.error_user_exists)
        is FirebaseNetworkException -> context.getString(R.string.error_network)
        else -> e.localizedMessage?.takeIf { it.isNotBlank() } ?: fallback
    }
}
