package co.cloudtv.app.data

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class UrlUtilsTest {

    @Test
    fun extractHost_stripsProtocolSlashQueryAndPlayerApi() {
        assertThat(UrlUtils.extractHost("provider.com:8080")).isEqualTo("provider.com:8080")
        assertThat(UrlUtils.extractHost("http://provider.com:8080/")).isEqualTo("provider.com:8080")
        assertThat(UrlUtils.extractHost("https://provider.com/player_api.php?username=a&password=b")).isEqualTo("provider.com")
        assertThat(UrlUtils.extractHost("  provider.com/  ")).isEqualTo("provider.com")
        assertThat(UrlUtils.extractHost("https://provider.com/sub/player_api.php")).isEqualTo("provider.com/sub")
        assertThat(UrlUtils.extractHost("")).isNull()
        assertThat(UrlUtils.extractHost("not a host")).isNull()
    }

    @Test
    fun candidateBases_triesHttpFirstUnlessHttpsExplicit() {
        assertThat(UrlUtils.candidateBases("provider.com:8080")).containsExactly(
            "http://provider.com:8080",
            "https://provider.com:8080",
        ).inOrder()
        assertThat(UrlUtils.candidateBases("https://provider.com")).containsExactly(
            "https://provider.com",
            "http://provider.com",
        ).inOrder()
        assertThat(UrlUtils.candidateBases("")).isEmpty()
    }

    @Test
    fun streamUrls_followXtreamLayout() {
        val base = "http://provider.com:8080/"
        assertThat(UrlUtils.buildLiveUrl(base, "user", "pass", "123")).isEqualTo("http://provider.com:8080/live/user/pass/123.m3u8")
        assertThat(UrlUtils.buildLiveUrl(base, "user", "pass", "123", "ts")).isEqualTo("http://provider.com:8080/live/user/pass/123.ts")
        assertThat(UrlUtils.buildMovieUrl(base, "user", "pass", "55", "mkv")).isEqualTo("http://provider.com:8080/movie/user/pass/55.mkv")
        assertThat(UrlUtils.buildEpisodeUrl(base, "user", "pass", "77", "mp4")).isEqualTo("http://provider.com:8080/series/user/pass/77.mp4")
    }

    @Test
    fun encoding_encodesSpacesAndSpecialCharactersInCredentials() {
        assertThat(UrlUtils.buildLiveUrl("http://h:1", "a b", "p@ss/1", "9"))
            .isEqualTo("http://h:1/live/a%20b/p%40ss%2F1/9.m3u8")
    }

    @Test
    fun catchupUrl_usesDurationAndProgrammeStartInProviderTimezone() {
        // 2024-01-01T12:00:00Z == 2024-01-01 15:00 in UTC+3
        val startMs = 1_704_110_400_000L
        val url = UrlUtils.buildCatchupUrl(
            base = "http://provider.com:8080",
            username = "u",
            password = "p",
            durationMinutes = 60,
            programmeStartMs = startMs,
            streamId = "42",
            timeZoneId = "GMT+03:00",
        )
        assertThat(url).isEqualTo("http://provider.com:8080/timeshift/u/p/60/2024-01-01:15-00/42.ts")
    }

    @Test
    fun liveExtension_prefersProviderFormats() {
        assertThat(UrlUtils.liveExtension(listOf("m3u8", "ts"))).isEqualTo("m3u8")
        assertThat(UrlUtils.liveExtension(listOf("ts"))).isEqualTo("ts")
        assertThat(UrlUtils.liveExtension(emptyList())).isEqualTo("m3u8")
    }

    @Test
    fun playerApiUrl_encodesParameters() {
        val url = UrlUtils.playerApiUrl("http://h:1", "a b", "p&q", mapOf("action" to "get_short_epg", "limit" to "12"))
        assertThat(url).isEqualTo("http://h:1/player_api.php?username=a%20b&password=p%26q&action=get_short_epg&limit=12")
    }
}
