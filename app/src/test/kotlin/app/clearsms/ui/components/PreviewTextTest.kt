package app.clearsms.ui.components

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PreviewTextTest {
    @Test
    fun `line breaks become spaces, so the preview runs on`() {
        assertThat(previewText("Dear Customer,\r\n\n  Your parcel\tis here\n")).isEqualTo("Dear Customer, Your parcel is here")
    }

    @Test
    fun `a huge message is cut`() {
        assertThat(previewText("a".repeat(50_000)).length).isAtMost(400)
    }
}
