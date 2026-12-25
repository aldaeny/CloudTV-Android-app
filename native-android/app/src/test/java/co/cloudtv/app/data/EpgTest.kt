package co.cloudtv.app.data

import android.util.Base64
import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.JsonObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EpgTest {

    private fun b64(value: String): String = Base64.encodeToString(value.toByteArray(), Base64.NO_WRAP)

    @Test
    fun decodeBase64_decodesBase64AndPassesThroughPlainText() {
        assertThat(Epg.decodeBase64(b64("Evening News"))).isEqualTo("Evening News")
        assertThat(Epg.decodeBase64("News Update HD")).isEqualTo("News Update HD")
        assertThat(Epg.decodeBase64("")).isEqualTo("")
    }

    @Test
    fun parseShortEpg_usesTimestampsSortedAndDecodedText() {
        val listing1 = AppJson.parseToJsonElement(
            """{"title":"${b64("Late Show")}","description":"${b64("Talk show")}","start_timestamp":1700007200,"stop_timestamp":1700010800,"has_archive":1}"""
        ) as JsonObject
        val listing2 = AppJson.parseToJsonElement(
            """{"title":"${b64("Morning News")}","description":"","start":"2023-11-14 18:00:00","stop":"2023-11-14 19:00:00","start_timestamp":0,"stop_timestamp":0}"""
        ) as JsonObject
        val programmes = Epg.parseShortEpg(listOf(listing1, listing2), "UTC")
        assertThat(programmes).hasSize(2)
        assertThat(programmes[0].title).isEqualTo("Morning News")
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.timeInMillis = programmes[0].startMs
        assertThat(cal.get(Calendar.YEAR)).isEqualTo(2023)
        assertThat(cal.get(Calendar.HOUR_OF_DAY)).isEqualTo(18)
        assertThat(programmes[1].title).isEqualTo("Late Show")
        assertThat(programmes[1].description).isEqualTo("Talk show")
        assertThat(programmes[1].hasArchive).isTrue()
        assertThat(programmes[1].durationMinutes).isEqualTo(60)
        // Missing has_archive defaults to available when the caller allows it.
        val noArchiveFlag = AppJson.parseToJsonElement(
            """{"title":"Show","start_timestamp":1700000000,"stop_timestamp":1700001800}"""
        ) as JsonObject
        assertThat(Epg.programmeFromListing(noArchiveFlag, "UTC", defaultHasArchive = true)?.hasArchive).isTrue()
        assertThat(Epg.programmeFromListing(noArchiveFlag, "UTC", defaultHasArchive = false)?.hasArchive).isFalse()
        // Timestamps outside the provider timezone text format are still parsed.
        val offsetListing = AppJson.parseToJsonElement(
            """{"title":"Show","start":"2023-11-14 18:00:00","stop":"2023-11-14 19:00:00"}"""
        ) as JsonObject
        val providerTz = Epg.programmeFromListing(offsetListing, "GMT+03:00")
        assertThat(providerTz).isNotNull()
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = providerTz!!.startMs }
        assertThat(utcCal.get(Calendar.HOUR_OF_DAY)).isEqualTo(15)
    }

    @Test
    fun programme_marksOnNowEndedAndProgress() {
        val programme = EpgProgramme(title = "Show", startMs = 1_000L, stopMs = 2_000L)
        assertThat(programme.isOnNow(500L)).isFalse()
        assertThat(programme.isOnNow(1_000L)).isTrue()
        assertThat(programme.isOnNow(1_500L)).isTrue()
        assertThat(programme.isOnNow(2_000L)).isFalse()
        assertThat(programme.isEnded(1_999L)).isFalse()
        assertThat(programme.isEnded(2_000L)).isTrue()
        assertThat(programme.progress(1_500L)).isEqualTo(0.5f)
        assertThat(programme.progress(9_999L)).isEqualTo(1f)
    }
}
