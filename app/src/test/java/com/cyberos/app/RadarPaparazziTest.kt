package com.cyberos.app

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.cyberos.app.data.*
import com.cyberos.app.ui.links.BlogsLinksScreen
import com.cyberos.app.ui.radar.RadarScreen
import com.cyberos.app.ui.theme.CyberTheme
import org.junit.Rule
import org.junit.Test
import java.io.File

/** Layoutlib renders (no emulator, no device) of the new screens, fed by the real radar fixtures. */
class RadarPaparazziTest {
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)
    private fun res(n: String) = javaClass.classLoader!!.getResourceAsStream("radar/$n")!!.readBytes().toString(Charsets.UTF_8)
    private fun loaded(n: String, st: RadarState) = RadarRepository.Loaded(RadarCodec.parse(res(n)), st)

    @Test fun radar_fresh() = paparazzi.snapshot { CyberTheme { RadarScreen(loaded("radar_snapshot.json", RadarState.FRESH)) {} } }
    @Test fun radar_stale() = paparazzi.snapshot { CyberTheme { RadarScreen(loaded("fixture_stale.json", RadarState.STALE)) {} } }
    @Test fun radar_tampered() = paparazzi.snapshot { CyberTheme { RadarScreen(RadarRepository.Loaded(RadarSnapshot.EMPTY, RadarState.TAMPERED)) {} } }
    @Test fun radar_empty() = paparazzi.snapshot { CyberTheme { RadarScreen(loaded("fixture_empty.json", RadarState.EMPTY)) {} } }
    @Test fun radar_fresh_rtl() = paparazzi.snapshot {
        CyberTheme { CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { RadarScreen(loaded("radar_snapshot.json", RadarState.FRESH)) {} } }
    }
    @Test fun blogs_links() = paparazzi.snapshot {
        val s = BlogsLinksCodec.parse(File("src/main/assets/blogs_links.json").readText())
        CyberTheme { BlogsLinksScreen(s) {} }
    }
}
