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

        val default: UiScaleSettings by lazy { UiScaleSettings(Settings()) }
    }
}
