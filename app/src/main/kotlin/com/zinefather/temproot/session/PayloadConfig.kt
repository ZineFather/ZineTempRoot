package com.zinefather.temproot.session

import android.content.Context
import android.content.SharedPreferences

data class PayloadConfig(
    val payloadPath: String = "",
    val expectedHash: String = "",
)

class SharedPrefsPayloadConfigStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("zinetemproot_payload", Context.MODE_PRIVATE)

    fun load(): PayloadConfig = PayloadConfig(
        payloadPath = prefs.getString("payload_path", "") ?: "",
        expectedHash = prefs.getString("expected_hash", "") ?: "",
    )

    fun save(config: PayloadConfig) {
        prefs.edit()
            .putString("payload_path", config.payloadPath)
            .putString("expected_hash", config.expectedHash)
            .apply()
    }
}