package app.clearsms.release

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.clearsms.BuildConfig
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class ReleaseTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun state(
        checkDaily: Boolean = true,
        latest: String? = null,
        hidden: String? = null,
        seenCode: Int = 2,
    ) = ReleaseUiState.of(checkDaily, latest, hidden, seenCode, versionName = "1.1.0", versionCode = 2)

    @Test
    fun `versions compare number by number`() {
        assertThat(AppUpdate.isNewer("1.10.0", than = "1.9.0")).isTrue()
        assertThat(AppUpdate.isNewer("1.1.1", than = "1.1")).isTrue()
        assertThat(AppUpdate.isNewer("1.1", than = "1.1.0")).isFalse()
        assertThat(AppUpdate.isNewer("1.0.9", than = "1.1.0")).isFalse()
        assertThat(AppUpdate.isNewer("1.1.0", than = "1.1.0-debug")).isFalse()
    }

    @Test
    fun `the version comes from the release's tag`() {
        assertThat(AppUpdate.versionIn("""{"tag_name":"v1.2.0","name":"Iris"}""")).isEqualTo("1.2.0")
        assertThat(AppUpdate.versionIn("""{"tag_name":"../evil"}""")).isNull()
        assertThat(AppUpdate.versionIn("""{"message":"Not Found"}""")).isNull()
        assertThat(AppUpdate.versionIn("<html>")).isNull()
    }

    @Test
    fun `a newer release shows a card until it is closed`() {
        assertThat(state(latest = "1.2.0").card).isEqualTo(ReleaseCard.Available("1.2.0"))
        val closed = state(latest = "1.2.0", hidden = "1.2.0")
        assertThat(closed.card).isNull()
        assertThat(closed.newer).isEqualTo("1.2.0")
        assertThat(state(latest = "1.3.0", hidden = "1.2.0").card).isEqualTo(ReleaseCard.Available("1.3.0"))
        assertThat(state(latest = "1.1.0").newer).isNull()
        assertThat(state(checkDaily = false, latest = "1.2.0").newer).isNull()
    }

    @Test
    fun `an updated app offers what's new once`() {
        assertThat(state(seenCode = 1).card).isEqualTo(ReleaseCard.Updated("1.1.0"))
        assertThat(state(seenCode = 2).card).isNull()
    }

    @Test
    fun `every release has notes, and this build is the newest of them`() {
        assertThat(ReleaseNotes.VERSIONS.first().first).isEqualTo(BuildConfig.VERSION_CODE)
        assertThat(BuildConfig.VERSION_NAME).startsWith(ReleaseNotes.VERSIONS.first().second)
        val notes = ReleaseNotes.all(context)
        assertThat(notes).hasSize(BuildConfig.VERSION_CODE)
        for ((_, text) in notes) assertThat(text).contains("\u2022 ")
    }

    @Test
    fun `release notes speak to the people using the app`() {
        // Say what they can do or see, not how it was built.
        val technical =
            Regex(
                "(?i)\\b(?:database|schema|migrat\\w*|pars(?:er|ing)|cach(?:e|es|ed|ing)|refactor\\w*|regex|api|sdk|quer(?:y|ies)|" +
                    "gradle|kotlin|jetpack|librar(?:y|ies)|dependenc(?:y|ies)|backend|sql\\w*|json|lint|unit tests?|viewmodel|" +
                    "coroutines?|null|exceptions?|threads?|async\\w*|recompos\\w*|render(?:ing|er)|optimi[sz]\\w*)\\b",
            )
        for ((version, text) in ReleaseNotes.all(context)) {
            assertWithMessage("technical words in the notes of $version").that(technical.findAll(text).map { it.value }.toList()).isEmpty()
        }
    }

    @Test
    fun `only the update check opens a connection`() {
        val openers =
            File("src/main/kotlin")
                .walkTopDown()
                .filter { it.extension == "kt" }
                .filter { file ->
                    Regex(
                        """openConnection\(|HttpURLConnection|java\.net\.Socket|okhttp3|io\.ktor|WebView\(""",
                    ).containsMatchIn(file.readText())
                }.map { it.name }
                .toList()
        assertThat(openers).containsExactly("AppUpdate.kt")
    }
}
