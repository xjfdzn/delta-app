package app.delta.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Preferências simples do app (SharedPreferences). */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("delta_settings", Context.MODE_PRIVATE)

    private val _passport = MutableStateFlow(prefs.getString("passport", "BR") ?: "BR")
    val passport: StateFlow<String> = _passport

    var passportCode: String
        get() = _passport.value
        set(v) {
            prefs.edit().putString("passport", v).apply()
            _passport.value = v
        }

    var wifiOnly: Boolean
        get() = prefs.getBoolean("wifi_only", true)
        set(v) = prefs.edit().putBoolean("wifi_only", v).apply()

    var autoBackupTreeUri: String?
        get() = prefs.getString("backup_tree", null)
        set(v) = prefs.edit().putString("backup_tree", v).apply()

    var lastAutoBackup: Long
        get() = prefs.getLong("last_backup", 0L)
        set(v) = prefs.edit().putLong("last_backup", v).apply()
}
