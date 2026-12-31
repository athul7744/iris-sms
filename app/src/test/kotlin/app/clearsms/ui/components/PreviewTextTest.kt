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
        assertThat(previewText("a".repeat(50_000)).length).isAtMost(160)
    }

    @Test
    fun `the inbox skips a company's greeting and keeps a person's`() {
        assertThat(inboxPreview("AX-SHOPLY", "Dear Customer, your parcel is here")).isEqualTo("Your parcel is here")
        assertThat(inboxPreview("AX-SHOPLY", "Hi Mira! Your parcel is here")).isEqualTo("Your parcel is here")
        assertThat(inboxPreview("AX-SHOPLY", "Dear Customer,")).isEqualTo("Dear Customer,")
        assertThat(inboxPreview("AX-SHOPLY", "High demand today, order soon")).isEqualTo("High demand today, order soon")
        assertThat(inboxPreview("+910000000000", "Dear mum, call me")).isEqualTo("Dear mum, call me")
        assertThat(inboxPreview("+910000000000", "Dear Customer, You have a missed call")).isEqualTo("You have a missed call")
        assertThat(inboxPreview("+910000000000", "hi, are you home?")).isEqualTo("hi, are you home?")
    }
}
