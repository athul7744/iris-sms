package app.clearsms.ui.components

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LogoShadeTest {
    private val clear = 0
    private val black = 0xFF000000.toInt()
    private val white = 0xFFFFFFFF.toInt()
    private val orange = 0xFFFC8019.toInt()

    private fun logo(
        artwork: Int,
        share: Int,
    ) = IntArray(100) { if (it < share) artwork else clear }

    @Test
    fun `black letters vanish on the dark page and white ones on the light page`() {
        assertThat(logoShadeOf(logo(black, 40))).isEqualTo(LogoShade.DARK)
        assertThat(logoShadeOf(logo(white, 40))).isEqualTo(LogoShade.LIGHT)
    }

    @Test
    fun `a bright logo, a full square and an empty picture need nothing`() {
        assertThat(logoShadeOf(logo(orange, 40))).isNull()
        assertThat(logoShadeOf(logo(black, 100))).isNull()
        assertThat(logoShadeOf(logo(black, 0))).isNull()
    }
}
