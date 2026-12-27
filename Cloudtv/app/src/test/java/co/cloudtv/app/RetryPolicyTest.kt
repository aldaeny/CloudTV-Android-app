package co.cloudtv.app

import com.google.common.truth.Truth.assertThat
import co.cloudtv.app.player.PlayerErrorKind
import co.cloudtv.app.player.RetryPolicy
import org.junit.Test

/** Bounded recovery: only transient kinds, limited attempts, exponential backoff, capped delay. */
class RetryPolicyTest {

    private val policy = RetryPolicy()

    @Test
    fun `only transient kinds are retried automatically`() {
        assertThat(policy.shouldAutoRetry(PlayerErrorKind.NETWORK, 0)).isTrue()
        assertThat(policy.shouldAutoRetry(PlayerErrorKind.TIMEOUT, 0)).isTrue()
        assertThat(policy.shouldAutoRetry(PlayerErrorKind.BAD_PLAYLIST, 0)).isFalse()
        assertThat(policy.shouldAutoRetry(PlayerErrorKind.UNSUPPORTED_CODEC, 0)).isFalse()
        assertThat(policy.shouldAutoRetry(PlayerErrorKind.UNAVAILABLE, 0)).isFalse()
        assertThat(policy.shouldAutoRetry(PlayerErrorKind.HTTP, 0)).isFalse()
        assertThat(policy.shouldAutoRetry(PlayerErrorKind.UNKNOWN, 0)).isFalse()
    }

    @Test
    fun `attempts are bounded`() {
        assertThat(policy.shouldAutoRetry(PlayerErrorKind.NETWORK, 0)).isTrue()
        assertThat(policy.shouldAutoRetry(PlayerErrorKind.NETWORK, 1)).isTrue()
        assertThat(policy.shouldAutoRetry(PlayerErrorKind.NETWORK, 2)).isFalse()
        assertThat(policy.shouldAutoRetry(PlayerErrorKind.NETWORK, 99)).isFalse()
    }

    @Test
    fun `delays back off exponentially and are capped`() {
        assertThat(policy.delayMs(0)).isEqualTo(2_000)
        assertThat(policy.delayMs(1)).isEqualTo(5_000)
        assertThat(policy.delayMs(2)).isEqualTo(policy.maxDelayMs)
        assertThat(policy.delayMs(50)).isEqualTo(policy.maxDelayMs)
        assertThat(policy.delayMs(-3)).isEqualTo(2_000)
        assertThat(policy.delayMs(1)).isAtMost(policy.maxDelayMs)
    }

    @Test
    fun `transient set matches the classified network kinds`() {
        assertThat(PlayerErrorKind.TRANSIENT).containsExactly(
            PlayerErrorKind.NETWORK,
            PlayerErrorKind.TIMEOUT,
        )
    }

    @Test
    fun `every error kind maps to a distinct user-facing message where classified`() {
        // Network and timeout have their own messages; unavailable and HTTP share one.
        assertThat(PlayerErrorKind.NETWORK.messageRes)
            .isNotEqualTo(PlayerErrorKind.TIMEOUT.messageRes)
        assertThat(PlayerErrorKind.NETWORK.messageRes)
            .isNotEqualTo(PlayerErrorKind.UNSUPPORTED_CODEC.messageRes)
        assertThat(PlayerErrorKind.HTTP.messageRes)
            .isEqualTo(PlayerErrorKind.UNAVAILABLE.messageRes)
    }
}
