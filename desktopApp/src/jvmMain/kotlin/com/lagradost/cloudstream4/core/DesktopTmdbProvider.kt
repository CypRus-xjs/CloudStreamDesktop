package com.lagradost.cloudstream4.core

import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.metaproviders.TmdbProvider

/** TMDB is used as a metadata catalog on desktop, so detail pages must return TMDB data. */
class DesktopTmdbProvider : TmdbProvider() {
    override var name: String = "TMDB"
    override val useMetaLoadResponse: Boolean = true
}

/**
 * TMDB is a metadata catalog, not a streaming provider: it has no streams and
 * must never be offered in a provider picker or counted as an active provider.
 * Playback providers only come from extensions the user installed.
 */
fun isMetadataOnlyProvider(api: MainAPI?): Boolean = api is TmdbProvider
