package com.lagradost.cloudstream3

import android.app.Activity
import android.os.Bundle

/**
 * Desktop stand-in for the upstream `object CommonActivity`.
 *
 * Several CNC providers read `CommonActivity.INSTANCE.getActivity()` in their
 * plugin constructor to reach a `SharedPreferences` handle; the previous
 * class-shaped stub had no INSTANCE field, so they died with
 * `NoSuchFieldError: INSTANCE` (Cricify, LivXow, M3UPlaylistPlayer, PlayFy,
 * PlayZTV, SKTech, Sportzx). Desktop has no activity stack, so `getActivity()`
 * returns null: the providers' own null checks then skip their preference
 * lookup instead of crashing.
 */
object CommonActivity {

    /** No Android activity exists on desktop; callers guard for null. */
    fun getActivity(): Activity? = null

    /** Helper kept for plugins that ask for a context rather than an activity. */
    fun getContext(): android.content.Context? = null

    /** Best-effort browser launch for plugins that only need to open a URL. */
    fun openBrowser(url: String) {
        runCatching { java.awt.Desktop.getDesktop().browse(java.net.URI(url)) }
    }

    fun onCreate(savedInstanceState: Bundle?) {}
}
