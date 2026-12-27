package co.cloudtv.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import co.cloudtv.app.R

/**
 * Channel count label used across the identity: Latin digits in both Arabic and English
 * (as in the owner's home reference) and the singular wording for a single channel, so a
 * one-channel section reads "قناة واحدة" / "1 channel" instead of "1 قناة".
 */
@Composable
fun channelCountLabel(count: Int): String =
    if (count == 1) {
        stringResource(R.string.channel_count_one)
    } else {
        stringResource(R.string.channel_count, count.toString())
    }
