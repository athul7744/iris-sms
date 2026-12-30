package app.clearsms.ui.theme

import androidx.compose.ui.graphics.Color
import app.clearsms.ui.components.contrastRatio
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

/** Text in the built-in palette must stay readable (WCAG AA) in every section. */
class AppSectionTest {
    private val schemes =
        AppSection.entries.flatMap { section ->
            listOf(false, true).map { dark -> "$section dark=$dark" to sectionColorScheme(section, dark) }
        }

    @Test
    fun `text meets WCAG AA on the fill it sits on`() {
        for ((name, scheme) in schemes) {
            val pairs =
                listOf(
                    "onPrimary" to (scheme.primary to scheme.onPrimary),
                    "onPrimaryContainer" to (scheme.primaryContainer to scheme.onPrimaryContainer),
                    "onSecondaryContainer" to (scheme.secondaryContainer to scheme.onSecondaryContainer),
                    "onTertiaryContainer" to (scheme.tertiaryContainer to scheme.onTertiaryContainer),
                    "onErrorContainer" to (scheme.errorContainer to scheme.onErrorContainer),
                    "onSurface" to (scheme.surface to scheme.onSurface),
                    "onSurfaceVariant" to (scheme.surfaceVariant to scheme.onSurfaceVariant),
                    "inverseOnSurface" to (scheme.inverseSurface to scheme.inverseOnSurface),
                    "primary on surface" to (scheme.surface to scheme.primary),
                    "tertiary on surface" to (scheme.surface to scheme.tertiary),
                    "error on surface" to (scheme.surface to scheme.error),
                )
            for ((pair, colors) in pairs) {
                assertWithMessage("$name $pair").that(contrastRatio(colors.first, colors.second)).isAtLeast(4.5)
            }
        }
    }

    @Test
    fun `amounts meet WCAG AA on section cards`() {
        for ((name, scheme) in schemes) {
            val amounts = if (name.endsWith("true")) SemanticAmountColors.Dark else SemanticAmountColors.Light
            for (fill in listOf(scheme.primaryContainer, scheme.surfaceContainerLow, scheme.surfaceVariant)) {
                for (amount in listOf(amounts.debit, amounts.credit, amounts.balance)) {
                    assertWithMessage("$name amount").that(contrastRatio(fill, amount)).isAtLeast(4.5)
                }
            }
        }
    }

    @Test
    fun `a selected bubble differs from both bubble colours`() {
        for ((name, scheme) in schemes) {
            assertWithMessage(name)
                .that(scheme.secondaryContainer)
                .isNotIn(listOf<Color>(scheme.primaryContainer, scheme.surfaceVariant))
        }
    }
}
