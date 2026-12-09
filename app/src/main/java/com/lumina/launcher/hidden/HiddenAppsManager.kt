package com.lumina.launcher.hidden

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.fragment.app.FragmentActivity
import com.lumina.launcher.data.LuminaDatabase
import com.lumina.launcher.data.Settings
import com.lumina.launcher.data.HiddenAppEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

class HiddenAppsManager(private val context: Context) {
    private val settings = Settings(context)
    private val dao = LuminaDatabase.get(context).hiddenApps()

    val hiddenApps: Flow<List<HiddenAppEntity>> = dao.flow()
    val passwordConfigured: Flow<Boolean> = settings.passwordHash.map { it.isNotBlank() }

    suspend fun hide(packageName: String, label: String) = dao.add(HiddenAppEntity(packageName, label))
    suspend fun unhide(packageName: String) = dao.remove(packageName)
    suspend fun clearAll() = dao.clear()

    suspend fun isPasswordSet(): Boolean = settings.passwordHash.first().isNotBlank()

    suspend fun setPassword(password: String, confirm: String): Result<Unit> {
        if (password != confirm) return Result.failure(IllegalArgumentException("Passwords do not match"))
        if (password.length < 4) return Result.failure(IllegalArgumentException("Use at least 4 characters"))
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = pbkdf2(password.toCharArray(), salt)
        settings.setPasswordSalt(Base64.encodeToString(salt, Base64.NO_WRAP))
        settings.setPasswordHash(Base64.encodeToString(hash, Base64.NO_WRAP))
        settings.setFailedAttempts(0)
        return Result.success(Unit)
    }

    suspend fun removePassword() {
        settings.setPasswordHash("")
        settings.setPasswordSalt("")
    }

    suspend fun checkPassword(password: String): Boolean {
        val stored = settings.passwordHash.first()
        if (stored.isBlank()) return true
        val salt = Base64.decode(settingsDataSalt(), Base64.NO_WRAP)
        val candidate = pbkdf2(password.toCharArray(), salt)
        val ok = Base64.encodeToString(candidate, Base64.NO_WRAP) == stored
        if (!ok) settings.setFailedAttempts(settingsFailedAttempts() + 1)
        else settings.setFailedAttempts(0)
        return ok
    }

    private suspend fun settingsDataSalt(): String =
        settings.flow.first()[stringPreferencesKey("password_salt")] ?: ""

    private suspend fun settingsFailedAttempts(): Int =
        settings.flow.first()[intPreferencesKey("failed_attempts")] ?: 0

    private fun pbkdf2(chars: CharArray, salt: ByteArray): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(chars, salt, 120_000, 256)).encoded

    fun canUseBiometric(): Boolean =
        BiometricManager.from(context).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        ) == BiometricManager.BIOMETRIC_SUCCESS

    fun showBiometricPrompt(
        activity: FragmentActivity,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) = onError(errString.toString())
            override fun onAuthenticationFailed() = onError("Biometric not recognized")
        }
        BiometricPrompt(activity, executor, callback).authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle("Unlock Lumina")
                .setSubtitle("Confirm it's you to open locked apps")
                .setNegativeButtonText("Use password")
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                .build()
        )
    }

    companion object {
        const val KEY_ALIAS = "lumina_hidden_lock"
    }
}
