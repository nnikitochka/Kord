package su.nnedition.kord.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.russhwolf.settings.Settings

class UiScaleSettings(private val settings: Settings) {
    var scale by mutableIntStateOf(settings.getInt(KEY, DEFAULT).coerceIn(MIN, MAX))
        private set

    fun updateScale(value: Int) {
        val normalized = value.coerceIn(MIN, MAX)
        settings.putInt(KEY, normalized)
        scale = normalized
    }

    companion object {
        const val DEFAULT = 150
        const val MIN = 50
        const val MAX = 300
        private const val KEY = "ui_scale_percent"

        val default: UiScaleSettings by lazy {
            val settings = try {
                Settings()
            } catch (_: Throwable) {
                InMemorySettings()
            }
            UiScaleSettings(settings)
        }
    }
}

private class InMemorySettings(
    private val delegate: MutableMap<String, Any> = mutableMapOf(),
) : Settings {
    override val keys: Set<String> get() = delegate.keys
    override val size: Int get() = delegate.size
    override fun clear() = delegate.clear()
    override fun remove(key: String) { delegate.remove(key) }
    override fun hasKey(key: String): Boolean = key in delegate

    override fun putInt(key: String, value: Int) { delegate[key] = value }
    override fun getInt(key: String, defaultValue: Int): Int = (delegate[key] as? Int) ?: defaultValue
    override fun getIntOrNull(key: String): Int? = delegate[key] as? Int

    override fun putLong(key: String, value: Long) { delegate[key] = value }
    override fun getLong(key: String, defaultValue: Long): Long = (delegate[key] as? Long) ?: defaultValue
    override fun getLongOrNull(key: String): Long? = delegate[key] as? Long

    override fun putString(key: String, value: String) { delegate[key] = value }
    override fun getString(key: String, defaultValue: String): String = (delegate[key] as? String) ?: defaultValue
    override fun getStringOrNull(key: String): String? = delegate[key] as? String

    override fun putFloat(key: String, value: Float) { delegate[key] = value }
    override fun getFloat(key: String, defaultValue: Float): Float = (delegate[key] as? Float) ?: defaultValue
    override fun getFloatOrNull(key: String): Float? = delegate[key] as? Float

    override fun putDouble(key: String, value: Double) { delegate[key] = value }
    override fun getDouble(key: String, defaultValue: Double): Double = (delegate[key] as? Double) ?: defaultValue
    override fun getDoubleOrNull(key: String): Double? = delegate[key] as? Double

    override fun putBoolean(key: String, value: Boolean) { delegate[key] = value }
    override fun getBoolean(key: String, defaultValue: Boolean): Boolean = (delegate[key] as? Boolean) ?: defaultValue
    override fun getBooleanOrNull(key: String): Boolean? = delegate[key] as? Boolean
}
