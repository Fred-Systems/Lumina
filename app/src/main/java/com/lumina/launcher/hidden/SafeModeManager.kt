package com.lumina.launcher.hidden

import android.content.Context
import android.util.Base64
import com.lumina.launcher.data.Settings
import com.lumina.launcher.util.LayoutStore
import kotlinx.coroutines.flow.first
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Safe Mode is separate from Locked Apps: it locks the whole launcher down to a
 * small set of allowed apps. Exiting (or changing the allowed apps) requires the
 * Safe Mode password set at setup. Locked/hidden apps stay hidden in both areas.
 */
class SafeModeManager(private val context: Context) {
    private val settings = Settings(context)
    val layout = LayoutStore(context)

    suspend fun passwordSet(): Boolean = settings.safePwHash.first().isNotBlank()
    suspend fun isActive(): Boolean = settings.safeModeActive.first() && passwordSet()

    suspend fun setPassword(password: String, confirm: String): Result<Unit> {
        if (password != confirm) return Result.failure(IllegalArgumentException("Passwords do not match"))
        if (password.length < 4) return Result.failure(IllegalArgumentException("Use at least 4 characters"))
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = pbkdf2(password.toCharArray(), salt)
        settings.setSafePwSalt(Base64.encodeToString(salt, Base64.NO_WRAP))
        settings.setSafePwHash(Base64.encodeToString(hash, Base64.NO_WRAP))
        return Result.success(Unit)
    }

    suspend fun checkPassword(password: String): Boolean {
        val stored = settings.safePwHash.first()
        if (stored.isBlank()) return false
        val salt = Base64.decode(settings.safePwSalt.first(), Base64.NO_WRAP)
        val candidate = pbkdf2(password.toCharArray(), salt)
        return Base64.encodeToString(candidate, Base64.NO_WRAP) == stored
    }

    suspend fun removePassword() {
        settings.setSafePwHash("")
        settings.setSafePwSalt("")
        settings.setSafeModeActive(false)
    }

    suspend fun lockDown() = settings.setSafeModeActive(true)
    suspend fun unlock() = settings.setSafeModeActive(false)

    fun safeApps(): List<String> = layout.safeApps
    fun setSafeApps(pkgs: List<String>) { layout.safeApps = pkgs.distinct() }
    fun addSafeApp(pkg: String) { layout.safeApps = (layout.safeApps + pkg).distinct() }
    fun removeSafeApp(pkg: String) { layout.safeApps = layout.safeApps - pkg }

    private fun pbkdf2(chars: CharArray, salt: ByteArray): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(chars, salt, 120_000, 256)).encoded
}
