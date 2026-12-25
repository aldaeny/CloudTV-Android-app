package co.cloudtv.app.cast

import android.content.Context
import co.cloudtv.app.BuildConfig
import com.google.android.gms.cast.framework.CastOptions
import com.google.android.gms.cast.framework.OptionsProvider
import com.google.android.gms.cast.framework.SessionProvider
import com.google.android.gms.cast.framework.media.CastMediaOptions

/** Google Cast configuration using the Default Media Receiver (overridable at build time). */
class CastOptionsProvider : OptionsProvider {
    override fun getCastOptions(context: Context): CastOptions {
        return CastOptions.Builder()
            .setReceiverApplicationId(BuildConfig.CAST_RECEIVER_APP_ID)
            .setCastMediaOptions(CastMediaOptions.Builder().build())
            .setStopReceiverApplicationWhenEndingSession(true)
            .build()
    }

    override fun getAdditionalSessionProviders(context: Context): List<SessionProvider>? = null
}
