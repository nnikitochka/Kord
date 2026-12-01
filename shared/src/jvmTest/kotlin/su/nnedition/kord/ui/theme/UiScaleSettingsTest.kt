package su.nnedition.kord.ui.theme

import com.russhwolf.settings.Settings
import java.lang.reflect.Proxy
import kotlin.test.Test
import kotlin.test.assertEquals

class UiScaleSettingsTest {
    @Test
    fun defaultsPersistsAndClampsScale() {
        val values = mutableMapOf<String, Int>()
        val storage = Proxy.newProxyInstance(
            Settings::class.java.classLoader,
            arrayOf(Settings::class.java),
        ) { _, method, args ->
            when (method.name) {
                "getInt" -> values[args[0] as String] ?: args[1] as Int
                "putInt" -> { values[args[0] as String] = args[1] as Int; Unit }
                else -> error("Unexpected Settings method: ${method.name}")
            }
        } as Settings

        val settings = UiScaleSettings(storage)
        assertEquals(150, settings.scale)
        settings.updateScale(200)
        assertEquals(200, UiScaleSettings(storage).scale)
        settings.updateScale(1000)
        assertEquals(300, UiScaleSettings(storage).scale)
        settings.updateScale(0)
        assertEquals(50, UiScaleSettings(storage).scale)
    }
}
