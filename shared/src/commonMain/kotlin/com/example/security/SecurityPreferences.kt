package com.example.security

import com.example.platform.KeyValueStore

class SecurityPreferences(private val store: KeyValueStore) {
    fun isSecurityLockEnabled(): Boolean = store.getBoolean(KEY_LOCK_ENABLED, false)

    fun setSecurityLockEnabled(enabled: Boolean) {
        store.putBoolean(KEY_LOCK_ENABLED, enabled)
    }

    fun isBiometricEnabled(): Boolean = store.getBoolean(KEY_BIOMETRIC_ENABLED, true)

    fun setBiometricEnabled(enabled: Boolean) {
        store.putBoolean(KEY_BIOMETRIC_ENABLED, enabled)
    }

    fun getPinCode(): String? = store.getString(KEY_PIN_CODE, null)

    fun setPinCode(pin: String) {
        store.putString(KEY_PIN_CODE, pin)
    }

    fun verifyPin(inputPin: String): Boolean {
        val storedPin = getPinCode()
        return storedPin != null && storedPin == inputPin
    }

    companion object {
        const val PREFS_NAME = "finance_security_prefs"
        private const val KEY_LOCK_ENABLED = "security_lock_enabled"
        private const val KEY_BIOMETRIC_ENABLED = "biometric_enabled"
        private const val KEY_PIN_CODE = "pin_code"
    }
}
