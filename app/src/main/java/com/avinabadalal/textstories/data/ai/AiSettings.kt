package com.avinabadalal.textstories.data.ai

import android.content.Context
import android.content.pm.ApplicationInfo
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.remoteconfig.remoteConfig
import com.google.firebase.remoteconfig.remoteConfigSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The AI settings that can be changed from the Firebase console through Remote Config, without an app release.
 *
 * @property isEnabled kill switch for all AI features.
 * @property cloudModel cloud model that writes and edits scripts.
 * @property cloudLiteModel lighter cloud model used for moderation and as the cloud side of hybrid calls.
 * @property cloudTemplateId id of the server prompt template for [cloudModel].
 * @property useServerTemplate false to skip the server prompt template and always use the in-app prompt.
 * @property shortEditMaxLength longest prompt, in characters, that counts as a short edit to try on-device first.
 */
data class AiSettingsValues(
    val isEnabled: Boolean,
    val cloudModel: String,
    val cloudLiteModel: String,
    val cloudTemplateId: String,
    val useServerTemplate: Boolean,
    val shortEditMaxLength: Int,
)

/** Reads [AiSettingsValues] from Remote Config, falling back to defaults built into the app. */
@Singleton
class AiSettings @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val remoteConfig = Firebase.remoteConfig.apply {
        val isDebuggable = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        setConfigSettingsAsync(
            remoteConfigSettings { minimumFetchIntervalInSeconds = if (isDebuggable) 0 else FETCH_INTERVAL_SECONDS },
        )
        setDefaultsAsync(
            mapOf(
                KEY_ENABLED to true,
                KEY_CLOUD_MODEL to "gemini-3.5-flash-lite",
                KEY_CLOUD_LITE_MODEL to "gemini-3.5-flash-lite",
                KEY_TEMPLATE_ID to "textstories-script-edit",
                KEY_USE_TEMPLATE to false,
                KEY_SHORT_EDIT_MAX_LENGTH to 200L,
            ),
        )
    }

    private val initialFetch = CompletableDeferred<Unit>()

    /** Fetches and activates the latest values; call once when the app starts. Failures keep the previous values. */
    suspend fun refresh() {
        try {
            remoteConfig.fetchAndActivate().await()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: Exception) {
            Log.w(TAG, "Could not fetch Remote Config", failure)
        } finally {
            initialFetch.complete(Unit)
        }
    }

    /** Waits briefly for the first [refresh] so a just-changed kill switch applies to the first request. */
    suspend fun awaitInitialFetch() {
        withTimeoutOrNull(INITIAL_FETCH_WAIT_MS) { initialFetch.await() }
    }

    /** The current values. */
    fun current() = AiSettingsValues(
        isEnabled = remoteConfig.getBoolean(KEY_ENABLED),
        cloudModel = remoteConfig.getString(KEY_CLOUD_MODEL),
        cloudLiteModel = remoteConfig.getString(KEY_CLOUD_LITE_MODEL),
        cloudTemplateId = remoteConfig.getString(KEY_TEMPLATE_ID),
        useServerTemplate = remoteConfig.getBoolean(KEY_USE_TEMPLATE),
        shortEditMaxLength = remoteConfig.getLong(KEY_SHORT_EDIT_MAX_LENGTH).toInt(),
    )

    private companion object {
        const val TAG = "AiSettings"
        const val FETCH_INTERVAL_SECONDS = 3_600L
        const val INITIAL_FETCH_WAIT_MS = 2_000L
        const val KEY_ENABLED = "ai_enabled"
        const val KEY_CLOUD_MODEL = "ai_cloud_model"
        const val KEY_CLOUD_LITE_MODEL = "ai_cloud_lite_model"
        const val KEY_TEMPLATE_ID = "ai_cloud_template_id"
        const val KEY_USE_TEMPLATE = "ai_use_server_template"
        const val KEY_SHORT_EDIT_MAX_LENGTH = "ai_short_edit_max_length"
    }
}
