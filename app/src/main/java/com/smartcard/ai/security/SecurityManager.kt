package com.smartcard.ai.security

import android.content.Context
import android.content.SharedPreferences
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys

class SecurityManager(private val context: Context) {

    private val secureStore: SharedPreferences? by lazy {
        runCatching {
            val masterKeyAlias = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)
            EncryptedSharedPreferences.create(
                "smartcard_security_prefs",
                masterKeyAlias,
                context,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            ).also { prefs ->
                val legacy = context.getSharedPreferences("smartcard_security_prefs_fallback", Context.MODE_PRIVATE)
                val old = legacy.getString("app_pin", null)
                if (!old.isNullOrEmpty() && !prefs.contains("app_pin")) {
                    check(prefs.edit().putString("app_pin", old).commit())
                }
                prefs.getString("app_pin", null)
                prefs.getBoolean("biometric_enabled", false)
                if (legacy.all.isNotEmpty()) check(legacy.edit().clear().commit())
            }
        }.getOrNull()
    }
    val available get() = secureStore != null
    private val sharedPreferences get() = checkNotNull(secureStore)

    fun isPinSet(): Boolean {
        return !sharedPreferences.getString("app_pin", null).isNullOrEmpty()
    }

    fun setPin(pin: String) {
        require(pin.length == 4 && pin.all(Char::isDigit))
        sharedPreferences.edit().putString("app_pin", pin).remove("attempts").remove("retry").apply()
    }

    fun verifyPin(pin: String): Boolean {
        val prefs = sharedPreferences
        val now = System.currentTimeMillis()
        if (prefs.getLong("retry", 0) > now) return false
        val stored = prefs.getString("app_pin", null) ?: return false
        val ok = java.security.MessageDigest.isEqual(stored.toByteArray(), pin.toByteArray())
        val attempts = if (ok) 0 else prefs.getInt("attempts", 0) + 1
        val delay = if (attempts < 5) 0L else 30000L shl (attempts - 5).coerceAtMost(5)
        prefs.edit().putInt("attempts", attempts).putLong("retry", now + delay).apply()
        return ok
    }

    fun retrySeconds() = ((sharedPreferences.getLong("retry", 0) - System.currentTimeMillis() + 999) / 1000).coerceAtLeast(0)

    fun clearPin() {
        sharedPreferences.edit().remove("app_pin").apply()
    }

    fun isBiometricEnabled(): Boolean {
        return sharedPreferences.getBoolean("biometric_enabled", false)
    }

    fun setBiometricEnabled(enabled: Boolean) {
        sharedPreferences.edit().putBoolean("biometric_enabled", enabled).apply()
    }

    fun canAuthenticateWithBiometrics(): Boolean {
        val biometricManager = BiometricManager.from(context)
        return biometricManager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG
        ) == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun authenticateWithBiometrics(
        activity: FragmentActivity,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(context)
        val biometricPrompt = BiometricPrompt(activity, executor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                onError(errString.toString())
            }

            override fun onAuthenticationFailed() {
                super.onAuthenticationFailed()
                onError("Authentication failed. Please try again.")
            }
        })

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock SmartCard AI")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .setSubtitle("Use your biometric credential to access stored cards")
            .setNegativeButtonText("Use PIN")
            .build()

        biometricPrompt.authenticate(promptInfo)
    }
}
