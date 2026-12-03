package de.hanseat.core.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertTrue
import org.junit.Test

class ContrastRatioTest {

    private fun assertMeetsNormalText(fg: Color, bg: Color, label: String) {
        val ratio = ContrastRatio.ratio(fg, bg)
        assertTrue("$label: $ratio < ${ContrastRatio.MIN_NORMAL_TEXT}", ratio >= ContrastRatio.MIN_NORMAL_TEXT)
    }

    private fun assertMeetsLargeTextOrIcon(fg: Color, bg: Color, label: String) {
        val ratio = ContrastRatio.ratio(fg, bg)
        assertTrue("$label: $ratio < ${ContrastRatio.MIN_LARGE_TEXT_OR_ICON}", ratio >= ContrastRatio.MIN_LARGE_TEXT_OR_ICON)
    }

    @Test
    fun `black on white is the maximum possible ratio, 21 to 1`() {
        val ratio = ContrastRatio.ratio(Color.Black, Color.White)
        assertTrue(ratio in 20.9..21.1)
    }

    @Test
    fun `identical colors have a ratio of exactly 1`() {
        assertTrue(ContrastRatio.ratio(Color.Red, Color.Red) == 1.0)
    }

    @Test
    fun `light theme body text meets normal-text contrast on the Snow ground`() {
        assertMeetsNormalText(NordlichtLight.OnGround, NordlichtLight.Ground, "Midnight on Snow")
    }

    @Test
    fun `light theme accent (links) meets normal-text contrast on the Snow ground`() {
        assertMeetsNormalText(NordlichtLight.Accent, NordlichtLight.Ground, "Accent on Snow")
    }

    @Test
    fun `light theme status colors meet normal-text contrast on the Snow ground`() {
        assertMeetsNormalText(NordlichtLight.Success, NordlichtLight.Ground, "Success on Snow")
        assertMeetsNormalText(NordlichtLight.Warning, NordlichtLight.Ground, "Warning on Snow")
        assertMeetsNormalText(NordlichtLight.Danger, NordlichtLight.Ground, "Danger on Snow")
        assertMeetsNormalText(NordlichtLight.Info, NordlichtLight.Ground, "Info on Snow")
    }

    @Test
    fun `dark text on the primary button meets normal-text contrast, which is why the spec forbids white there`() {
        assertMeetsNormalText(NordlichtLight.OnPrimaryButton, NordlichtLight.PrimaryButton, "Dark text on PrimaryButton")

        // White fails the 4.5:1 normal-text threshold on this button, confirming the spec's own
        // explicit instruction ("never white") rather than just trusting the prose.
        val whiteOnButton = ContrastRatio.ratio(Color.White, NordlichtLight.PrimaryButton)
        assertTrue("expected white-on-button to fail 4.5:1 (got $whiteOnButton)", whiteOnButton < ContrastRatio.MIN_NORMAL_TEXT)
        // It still clears the lower bar for large text / icon-weight use.
        assertMeetsLargeTextOrIcon(Color.White, NordlichtLight.PrimaryButton, "White on PrimaryButton (large/icon only)")
    }

    @Test
    fun `dark theme body text meets normal-text contrast on its ground`() {
        assertMeetsNormalText(NordlichtDark.OnGround, NordlichtDark.Ground, "OnGround on Ground (dark)")
    }

    @Test
    fun `dark theme accent meets normal-text contrast on its ground`() {
        assertMeetsNormalText(NordlichtDark.Accent, NordlichtDark.Ground, "Accent on Ground (dark)")
    }

    @Test
    fun `dark theme status colors meet normal-text contrast on their ground`() {
        assertMeetsNormalText(NordlichtDark.Success, NordlichtDark.Ground, "Success on Ground (dark)")
        assertMeetsNormalText(NordlichtDark.Warning, NordlichtDark.Ground, "Warning on Ground (dark)")
        assertMeetsNormalText(NordlichtDark.Danger, NordlichtDark.Ground, "Danger on Ground (dark)")
        assertMeetsNormalText(NordlichtDark.Info, NordlichtDark.Ground, "Info on Ground (dark)")
    }

    @Test
    fun `dark theme's primary button also needs dark text, not the theme's usual near-white text`() {
        assertMeetsNormalText(NordlichtDark.OnPrimaryButton, NordlichtDark.PrimaryButton, "OnPrimaryButton on PrimaryButton (dark)")

        // The button's background is identical in both themes, so the dark theme's normal
        // "light text on a dark-ish surface" convention would actually fail here.
        val themeTextOnButton = ContrastRatio.ratio(NordlichtDark.OnGround, NordlichtDark.PrimaryButton)
        assertTrue(
            "expected the dark theme's usual text color to fail 4.5:1 on this button (got $themeTextOnButton)",
            themeTextOnButton < ContrastRatio.MIN_NORMAL_TEXT,
        )
    }
}
