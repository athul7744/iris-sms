package app.clearsms.ui.components

import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import java.io.File

/** One look for every dialog and menu: screens use the shared wrappers, never Material's own. */
class AppDialogConventionTest {
    @Test
    fun `screens use the shared dialog and menu`() {
        val raw = Regex("""(?<!\w)(AlertDialog|DropdownMenu)\(""")
        val offenders =
            File("src/main/kotlin/app/clearsms/ui")
                .walkTopDown()
                .filter { it.extension == "kt" && it.name != "AppDialogs.kt" }
                .filter { raw.containsMatchIn(it.readText()) }
                .map { it.name }
                .toList()
        assertWithMessage("use AppAlertDialog / AppDropdownMenu").that(offenders).isEmpty()
    }
}
