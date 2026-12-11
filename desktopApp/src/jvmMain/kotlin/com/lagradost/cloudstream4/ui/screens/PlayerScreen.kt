package com.lagradost.cloudstream4.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.ScrollbarStyle
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.Episode
import com.lagradost.cloudstream3.LoadResponse.Companion.getImdbId
import com.lagradost.cloudstream3.LoadResponse.Companion.getMalId
import com.lagradost.cloudstream3.LoadResponse.Companion.getTMDbId
import com.lagradost.cloudstream3.TvSeriesLoadResponse
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream4.core.DesktopStorage
import com.lagradost.cloudstream4.core.NotificationService
import com.lagradost.cloudstream4.core.HistoryItem
import com.lagradost.cloudstream4.core.NEXT_EPISODE_AUTO_ADVANCE_SECONDS
import com.lagradost.cloudstream4.core.SkipButtonKind
import com.lagradost.cloudstream4.core.selectSkipButton
import com.lagradost.cloudstream4.core.shouldAutoAdvanceNextEpisode
import com.lagradost.cloudstream4.core.shouldOfferNextEpisode
import com.lagradost.cloudstream4.navigation.NavDestination
import com.lagradost.cloudstream4.navigation.NavigationManager
import com.lagradost.cloudstream4.navigation.PlaybackSource
import com.lagradost.cloudstream4.navigation.handleSourceListKey
import com.lagradost.cloudstream4.navigation.sortPlaybackSources
import com.lagradost.cloudstream4.ui.components.PlayerControlBar
import com.lagradost.cloudstream4.ui.components.PlayerTransportCluster
import com.lagradost.cloudstream4.ui.components.ShiopaIcon
import com.lagradost.cloudstream4.ui.theme.ShiopaStyle
import com.lagradost.cloudstream4.playback.DesktopPlayer
import com.lagradost.cloudstream4.playback.fractionToMs
import coil3.compose.AsyncImage
import com.lagradost.cloudstream4.playback.msToFraction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.swing.JFileChooser
import javax.swing.SwingUtilities
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent

/**
 * History-save throttle decision (pure): a save is due only when at least
 * [intervalMs] elapsed since the last one, so playback doesn't rewrite the
 * whole history file on every position tick (~4x/sec).
 */
fun shouldSaveHistory(lastSaveMs: Long, nowMs: Long, intervalMs: Long = 5_000L): Boolean =
    nowMs - lastSaveMs >= intervalMs

/** The episode that follows the playing one, in provider listing order. */
data class NextEpisodeTarget(val episode: Episode, val flatIndex: Int, val hasFollowing: Boolean)

/**
 * Resolve the episode that follows [episodeIndex] in the provider's own listing,
 * crossing season boundaries the way the episode lists are ordered. Pure: null
 * for movies, unknown/ambiguous episodes, and the last episode, so the player
 * never invents a "next" entry the source did not publish.
 */
fun findNextEpisode(episodes: List<Episode>, episodeIndex: Int?, seasonIndex: Int?): NextEpisodeTarget? {
    if (episodeIndex == null || episodes.isEmpty()) return null
    val current = episodes.indexOfFirst { ep ->
        ep.episode == episodeIndex && (seasonIndex == null || ep.season == seasonIndex)
    }
    if (current < 0 || current >= episodes.lastIndex) return null
    val nextIndex = current + 1
    return NextEpisodeTarget(episodes[nextIndex], nextIndex, nextIndex < episodes.lastIndex)
}

/** How many other mirrors the player may try after the picked one fails. */
private const val MAX_MIRROR_FALLBACKS = 3

@Composable
fun PlayerScreen(
    url: String,
    title: String,
    episodeTitle: String? = null,
    mediaUrl: String? = null,
    apiName: String? = null,
    episodeIndex: Int? = null,
    seasonIndex: Int? = null,
    startPositionMs: Long = 0L,
    posterUrl: String? = null,
    sources: List<PlaybackSource> = emptyList(),
    mediaHeaders: Map<String, String> = emptyMap(),
    tvTypeName: String? = null,
    year: Int? = null,
    malId: Int? = null,
    tmdbId: String? = null,
    imdbId: String? = null,
    absoluteEpisodeIndex: Int? = null,
    hasNextEpisode: Boolean = false,
    isFullscreen: Boolean = false,
    onToggleFullscreen: () -> Unit = {},
    onForceExitFullscreen: () -> Unit = {},
    onPlayerBack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var controlsVisible by remember { mutableStateOf(true) }
    var lastInteractionTime by remember { mutableStateOf(System.currentTimeMillis()) }
    var showLoadingIndicator by remember { mutableStateOf(false) }
    val revealControls = remember {
        {
            controlsVisible = true
            lastInteractionTime = System.currentTimeMillis()
        }
    }

    // VLC can emit very short buffering/cache events while switching tracks or
    // settling a seek. Keep the loading affordance truthful without flashing:
    // show it after a short sustained wait, hide it promptly when output resumes.
    LaunchedEffect(DesktopPlayer.isBuffering, DesktopPlayer.isSeeking) {
        if (DesktopPlayer.isBuffering || DesktopPlayer.isSeeking) {
            delay(220)
            showLoadingIndicator = DesktopPlayer.isBuffering || DesktopPlayer.isSeeking
        } else {
            delay(120)
            showLoadingIndicator = false
        }
    }

    var showAudioDialog by remember { mutableStateOf(false) }
    var showSubtitleDialog by remember { mutableStateOf(false) }
    // Speed/resize dropdowns live inside PlayerControlBar (they anchor to their
    // own buttons); this mirrors whether one is open so the auto-hide timer
    // keeps the bar up while a menu is showing.
    var speedOrResizeMenuOpen by remember { mutableStateOf(false) }
    var showSourceDialog by remember { mutableStateOf(false) }
    val playerListScope = rememberCoroutineScope()

    // End-of-episode handoff state. The next episode is resolved through the
    // owning provider (the series page is the only source of its episode list),
    // then pushed as a new Player destination. Player→Player replacement keeps
    // this same PlayerScreen composition, so normal playback/history/marker
    // paths take over without a teardown race.
    var nextEpisodeLoading by remember(url, episodeIndex, seasonIndex) { mutableStateOf(false) }
    var nextEpisodeError by remember(url, episodeIndex, seasonIndex) { mutableStateOf<String?>(null) }

    // The series response is loaded once per playback and kept: the up-next
    // handoff and the episode sidebar read the same list, so opening the list
    // never re-queries the provider.
    var loadedSeries by remember(url, apiName) { mutableStateOf<TvSeriesLoadResponse?>(null) }

    suspend fun ensureSeries(): TvSeriesLoadResponse? {
        loadedSeries?.let { return it }
        val provider = apiName?.let { APIHolder.getApiFromNameNull(it) } ?: return null
        val series = withContext(Dispatchers.IO) {
            runCatching { provider.load(url) as? TvSeriesLoadResponse }.getOrNull()
        }
        if (series != null) loadedSeries = series
        return series
    }

    suspend fun loadEpisodeDestination(
        episode: Episode,
        flatIndex: Int,
        hasFollowing: Boolean
    ): NavDestination.Player? {
        val provider = apiName?.let { APIHolder.getApiFromNameNull(it) } ?: return null
        return withContext(Dispatchers.IO) {
            runCatching {
                val series = ensureSeries() ?: return@runCatching null
                val links = mutableListOf<ExtractorLink>()
                withTimeoutOrNull(25_000L) {
                    provider.loadLinks(
                        data = episode.data,
                        isCasting = false,
                        subtitleCallback = { },
                        callback = { link ->
                            synchronized(links) {
                                if (links.none { it.url == link.url }) links += link
                            }
                        }
                    )
                }
                val resolved = synchronized(links) { links.toList() }
                if (resolved.isEmpty()) return@runCatching null
                val sorted = sortPlaybackSources(resolved, { it.name }, { it.quality })
                val best = sorted.first()
                NavDestination.Player(
                    url = url,
                    title = series.name.ifBlank { title },
                    episodeTitle = episode.name,
                    mediaUrl = best.url,
                    mediaHeaders = best.getAllHeaders(),
                    apiName = apiName,
                    episodeIndex = episode.episode,
                    seasonIndex = episode.season,
                    startPositionMs = 0L,
                    posterUrl = posterUrl ?: series.posterUrl,
                    sources = sorted.map { link ->
                        PlaybackSource(
                            link.name, link.url, link.quality,
                            if (link.isM3u8) "HLS" else if (link.isDash) "DASH" else "Direct",
                            link.getAllHeaders()
                        )
                    },
                    tvTypeName = series.type.name,
                    year = series.year,
                    malId = series.getMalId()?.toIntOrNull(),
                    tmdbId = series.getTMDbId(),
                    imdbId = series.getImdbId(),
                    absoluteEpisodeIndex = flatIndex + 1,
                    hasNextEpisode = hasFollowing
                )
            }.getOrNull()
        }
    }

    suspend fun loadNextDestination(): NavDestination.Player? {
        val series = ensureSeries() ?: return null
        val next = findNextEpisode(series.episodes, episodeIndex, seasonIndex) ?: return null
        return loadEpisodeDestination(next.episode, next.flatIndex, next.hasFollowing)
    }

    // The resolved handoff is cached: it is prefetched as soon as the up-next
    // card appears, so the card can name the episode and pressing it navigates
    // straight away instead of querying the provider a second time.
    var nextEpisodeDestination by remember(url, episodeIndex, seasonIndex) {
        mutableStateOf<NavDestination.Player?>(null)
    }

    // Autoplay countdown. Cancel is a latch for this offer only: it clears when
    // the next episode starts (the remember keys change), so a cancelled offer
    // never sneaks back on the following recomposition.
    var autoAdvanceCancelled by remember(url, episodeIndex, seasonIndex) { mutableStateOf(false) }
    var autoAdvanceSeconds by remember(url, episodeIndex, seasonIndex) { mutableIntStateOf(0) }

    fun playNextEpisode() {
        nextEpisodeDestination?.let { cached ->
            nextEpisodeError = null
            NavigationManager.replace(cached)
            return
        }
        if (nextEpisodeLoading) return
        nextEpisodeLoading = true
        nextEpisodeError = null
        playerListScope.launch {
            val destination = loadNextDestination()
            nextEpisodeLoading = false
            if (destination == null) {
                nextEpisodeError =
                    "Could not load the next episode. Try again, or pick it from the episode list."
                return@launch
            }
            nextEpisodeDestination = destination
            NavigationManager.replace(destination)
        }
    }

    // Episode sidebar. Every episode the provider published is listed here, so
    // any of them can be started without leaving playback. The list is only
    // fetched when the sidebar is first opened.
    val episodeKeyOfCurrent = episodeIndex?.let { "${seasonIndex ?: 0}:$it" }
    var showEpisodeSidebar by remember(url, apiName) { mutableStateOf(false) }
    var episodeListLoading by remember(url, apiName) { mutableStateOf(false) }
    var episodeListError by remember(url, apiName) { mutableStateOf<String?>(null) }
    var episodeListAttempt by remember(url, apiName) { mutableIntStateOf(0) }
    var pendingEpisodeKey by remember(url, apiName) { mutableStateOf<String?>(null) }
    var episodeSwitchError by remember(url, apiName) { mutableStateOf<String?>(null) }
    val sidebarEpisodes = loadedSeries?.episodes.orEmpty()

    LaunchedEffect(showEpisodeSidebar, url, episodeListAttempt) {
        if (!showEpisodeSidebar || loadedSeries != null) return@LaunchedEffect
        episodeListLoading = true
        episodeListError = null
        val series = ensureSeries()
        episodeListLoading = false
        if (series == null) {
            episodeListError =
                "Could not load the episode list. Check the connection, then try again."
        }
    }

    fun playEpisode(episode: Episode, flatIndex: Int) {
        if (pendingEpisodeKey != null) return
        pendingEpisodeKey = episodeKey(episode)
        episodeSwitchError = null
        playerListScope.launch {
            val destination = loadEpisodeDestination(
                episode = episode,
                flatIndex = flatIndex,
                hasFollowing = flatIndex < sidebarEpisodes.lastIndex
            )
            pendingEpisodeKey = null
            if (destination == null) {
                episodeSwitchError = "Could not start that episode. Try another one."
                return@launch
            }
            showEpisodeSidebar = false
            NavigationManager.replace(destination)
        }
    }

    // Artwork-derived accent for player UI only (seek bar, active controls,
    // selection highlights). Cached by artwork URL; falls back to CloudStream
    // red. Resolved off the UI thread; never tints the video image.
    var playerAccent by remember { mutableStateOf(com.lagradost.cloudstream4.playback.PlayerArtworkAccent.fallback()) }
    LaunchedEffect(posterUrl, title) {
        val artworkLoader = com.lagradost.cloudstream4.playback.PlayerArtworkAccent.ArtworkBytesLoader { url ->
            withContext(Dispatchers.IO) {
                runCatching {
                    val connection = java.net.URL(url).openConnection().apply {
                        connectTimeout = 5_000
                        readTimeout = 5_000
                        useCaches = true
                    }
                    if (connection.contentLengthLong > 8L * 1024 * 1024) return@runCatching null
                    connection.getInputStream().buffered().use { it.readNBytes(8 * 1024 * 1024 + 1) }
                        .takeIf { it.size <= 8 * 1024 * 1024 }
                }.getOrNull()
            }
        }
        val accent = withContext(Dispatchers.IO) {
            com.lagradost.cloudstream4.playback.PlayerArtworkAccent.accentFor(posterUrl, artworkLoader)
        }
        playerAccent = accent
    }
    val playerAccentColor = com.lagradost.cloudstream4.playback.PlayerArtworkAccent.toColor(playerAccent)
    var skipUsedKinds by remember { mutableStateOf(setOf<String>()) }
    var skipRange by remember(url, apiName, episodeIndex, seasonIndex) {
        mutableStateOf(DesktopStorage.getSkipSegment(apiName ?: "", url, episodeIndex, seasonIndex))
    }

    // Start playback before reading duration-dependent skip metadata. playAsync
    // clears the old stream's duration immediately so the new episode cannot
    // use a stale length (and cache a false AniSkip miss) while VLC is loading.
    LaunchedEffect(url, mediaUrl) {
        val streamUrl = mediaUrl ?: url
        DesktopPlayer.playAsync(
            url = streamUrl,
            title = title,
            episodeTitle = episodeTitle,
            startMs = startPositionMs,
            headers = mediaHeaders
        )
    }

    // A dead mirror (403, expired token, an HTML page instead of a file) must
    // not end the session. Step through the other sources once each and say so,
    // instead of leaving the user on a black screen with an error. Stop after a
    // few tries: the list is sorted by quality, so walking further would drop
    // into much worse copies of the film.
    var triedSourceUrls by remember(url) { mutableStateOf(emptySet<String>()) }
    var mirrorFallbacks by remember(url) { mutableIntStateOf(0) }
    LaunchedEffect(DesktopPlayer.startFailed, sources) {
        if (!DesktopPlayer.startFailed) return@LaunchedEffect
        if (mirrorFallbacks >= MAX_MIRROR_FALLBACKS) return@LaunchedEffect
        val current = DesktopPlayer.currentMediaUrl
        val ordered = sortPlaybackSources(sources, { it.name }, { it.quality })
        val next = ordered.firstOrNull { it.url != current && it.url !in triedSourceUrls }
            ?: return@LaunchedEffect
        triedSourceUrls = triedSourceUrls + next.url + listOfNotNull(current)
        mirrorFallbacks++
        NotificationService.info("This mirror did not start. Trying the next one…")
        DesktopPlayer.playAsync(next.url, title, episodeTitle, 0L, headers = next.headers)
    }

    // Automatic skip markers: manual/persisted result first, then provider
    // lookup off the UI thread. Retry when this stream's duration becomes
    // available (AniSkip needs episode length). Never reuse a previous stream's
    // duration. Missing metadata or service data simply hides the button.
    val skipDurationKnown = DesktopPlayer.totalDurationMs > 0L &&
        DesktopPlayer.currentTitle == title && DesktopPlayer.currentEpisodeTitle == episodeTitle
    LaunchedEffect(url, apiName, episodeIndex, seasonIndex) {
        skipUsedKinds = emptySet()
    }
    LaunchedEffect(url, apiName, episodeIndex, seasonIndex, skipDurationKnown) {
        val fresh = withContext(Dispatchers.IO) {
            DesktopStorage.resolveEpisodeMarkers(
                apiName = apiName ?: "",
                seriesUrl = url,
                title = title,
                tvTypeName = tvTypeName,
                year = year,
                malId = malId,
                tmdbId = tmdbId,
                imdbId = imdbId,
                seasonIndex = seasonIndex,
                episodeIndex = episodeIndex,
                durationMs = DesktopPlayer.totalDurationMs,
                absoluteEpisodeIndex = absoluteEpisodeIndex
            )
        }
        if (fresh != null) skipRange = fresh
    }

    LaunchedEffect(isFullscreen) {
        delay(200)
        DesktopPlayer.refreshVideoSurface()
    }

    val videoComponent = DesktopPlayer.mediaPlayerComponent
    val videoSurface = DesktopPlayer.videoSurfaceComponent()
    DisposableEffect(videoSurface, revealControls) {
        var lastMeaningfulPoint: java.awt.Point? = null
        fun onMeaningfulMove(event: MouseEvent) {
            val point = event.point
            val previous = lastMeaningfulPoint
            // Compare to the last accepted point (not the prior raw event) so
            // sub-pixel/one-pixel cursor vibration cannot keep controls alive,
            // while gradual deliberate movement still crosses the threshold.
            if (previous == null || previous.distanceSq(point) >= 25.0) {
                lastMeaningfulPoint = point
                revealControls()
            }
        }
        val activityListener = object : MouseAdapter() {
            override fun mouseEntered(event: MouseEvent) = revealControls()
            override fun mouseMoved(event: MouseEvent) = onMeaningfulMove(event)
            override fun mouseDragged(event: MouseEvent) = revealControls()
            override fun mousePressed(event: MouseEvent) = revealControls()
        }
        videoSurface?.addMouseListener(activityListener)
        videoSurface?.addMouseMotionListener(activityListener)
        onDispose {
            videoSurface?.removeMouseListener(activityListener)
            videoSurface?.removeMouseMotionListener(activityListener)
        }
    }

    // OTT-style behavior: hide shortly after active playback goes idle; keep
    // controls available while paused, loading, or choosing a track/source.
    LaunchedEffect(lastInteractionTime, controlsVisible, DesktopPlayer.isPlaying,
        DesktopPlayer.isBuffering, showAudioDialog, showSubtitleDialog,
        speedOrResizeMenuOpen, showSourceDialog
    ) {
        val menuOpen = showAudioDialog || showSubtitleDialog || speedOrResizeMenuOpen || showSourceDialog
        if (controlsVisible && DesktopPlayer.isPlaying && !DesktopPlayer.isBuffering && !menuOpen) {
            delay(1800)
            controlsVisible = false
        }
    }

    // Continuously save history progress — throttled to one write every 5s so
    // playback doesn't rewrite the whole file on every position tick (~4x
    // sec). The final position is written on exit via the DisposableEffect.
    var lastHistorySaveMs by remember { mutableStateOf(0L) }
    LaunchedEffect(DesktopPlayer.currentTimeMs) {
        val now = System.currentTimeMillis()
        if (DesktopPlayer.currentTimeMs > 5000L && DesktopPlayer.totalDurationMs > 0L &&
            shouldSaveHistory(lastHistorySaveMs, now)
        ) {
            lastHistorySaveMs = now
            val entry = HistoryItem(
                url = url,
                apiName = apiName ?: "External",
                title = title,
                posterUrl = posterUrl,
                type = tvTypeName,
                episodeTitle = episodeTitle,
                episodeIndex = episodeIndex,
                seasonIndex = seasonIndex,
                positionMs = DesktopPlayer.currentTimeMs,
                durationMs = DesktopPlayer.totalDurationMs
            )
            // Writing the history file used to run on the UI thread every five
            // seconds, which showed up as a periodic hitch in the controls.
            withContext(Dispatchers.IO) { DesktopStorage.saveHistory(entry) }
        }
    }

    // Stop playback on exit and persist the final resume position.
    DisposableEffect(Unit) {
        onDispose {
            val finalPositionMs = DesktopPlayer.currentTimeMs
            val finalDurationMs = DesktopPlayer.totalDurationMs
            DesktopPlayer.stop()
            if (finalPositionMs > 5000L && finalDurationMs > 0L) {
                DesktopStorage.saveHistory(
                    HistoryItem(
                        url = url,
                        apiName = apiName ?: "External",
                        title = title,
                        posterUrl = posterUrl,
                        type = tvTypeName,
                        episodeTitle = episodeTitle,
                        episodeIndex = episodeIndex,
                        seasonIndex = seasonIndex,
                        positionMs = finalPositionMs,
                        durationMs = finalDurationMs
                    )
                )
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    var lastMeaningfulPosition: Offset? = null
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.type == PointerEventType.Press) {
                            revealControls()
                        } else if (event.type == PointerEventType.Move) {
                            val point = event.changes.firstOrNull()?.position
                            val previous = lastMeaningfulPosition
                            if (point != null && (previous == null ||
                                    (point - previous).getDistanceSquared() >= 25f)
                            ) {
                                lastMeaningfulPosition = point
                                revealControls()
                            }
                        }
                    }
                }
            }
    ) {
        // Video Surface
        val component = DesktopPlayer.mediaPlayerComponent
        if (component != null) {
            SwingPanel(
                factory = { component },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // Simulated video view if VLC is in fallback
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("🎬", fontSize = 64.sp)
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge.copy(color = Color.White, fontWeight = FontWeight.Bold)
                    )
                    if (!episodeTitle.isNullOrBlank()) {
                        Text(
                            text = episodeTitle,
                            style = MaterialTheme.typography.bodyMedium.copy(color = Color.White.copy(alpha = 0.8f))
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (!DesktopPlayer.isVlcAvailable) "(Playing in fallback video mode - LibVLC not detected)" else "Buffering stream...",
                        color = Color(0xFFF59E0B),
                        fontSize = 12.sp
                    )
                }
            }
        }

        // Buffering Indicator (also covers seeking catch-up after coalesced seeks)
        if (showLoadingIndicator) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x990A0A0D))
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                ) {
                    CircularProgressIndicator(color = playerAccentColor, modifier = Modifier.size(44.dp))
                    Text(
                        text = if (DesktopPlayer.isSeeking) "Seeking…" else "Buffering…",
                        color = Color.White.copy(alpha = 0.9f),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }

        // Audio-only / black-screen recovery banner. VLC advances the clock even
        // when no video frames arrive (unsupported 4K/DV/AVC path), so surface this.
        val playerError = DesktopPlayer.lastError
        val audioOnly = !DesktopPlayer.hasVideo && DesktopPlayer.currentTimeMs > 3000L && DesktopPlayer.isPlaying
        if (playerError != null) {
            // Sits below the header row so the title and episode name stay
            // readable while a playback problem is explained.
            Box(
                modifier = Modifier.fillMaxSize().padding(top = 78.dp, start = 24.dp, end = 24.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Surface(
                    color = Color(0xCC1A1A22),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.widthIn(max = 620.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    audioOnly && DesktopPlayer.usingHardwareDecoding -> "Audio playing — no video frames (HW decode)"
                                    audioOnly -> "Audio playing — no video frames (SW decode)"
                                    else -> "Playback needs attention"
                                },
                                color = Color(0xFFF59E0B),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = playerError,
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 11.sp,
                                lineHeight = 14.sp
                            )
                        }
                        Box(
                            modifier = Modifier.clip(RoundedCornerShape(20.dp))
                                .background(Color.White)
                                .clickable { DesktopPlayer.retryWithOtherRenderer() }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = if (DesktopPlayer.usingHardwareDecoding) "Retry software decode" else "Retry hardware decode",
                                color = Color.Black,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Overlay Controls
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top Gradient & Header Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.85f), Color.Transparent)
                            )
                        )
                        .padding(horizontal = 24.dp, vertical = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.2f))
                                .clickable { onPlayerBack() },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("←", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        }

                        Spacer(modifier = Modifier.width(16.dp))

                        Column(
                            modifier = Modifier.weight(1f).padding(end = 16.dp)
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                ),
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                            if (!episodeTitle.isNullOrBlank()) {
                                Text(
                                    text = episodeTitle,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = Color.White.copy(alpha = 0.8f)
                                    ),
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Native window chrome (including its close button) is
                        // intentionally hidden by true fullscreen. Keep a clear
                        // on-screen escape route alongside the keyboard shortcut.
                        if (isFullscreen) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color.White.copy(alpha = 0.18f))
                                    .clickable { onForceExitFullscreen() }
                                    .padding(horizontal = 14.dp, vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "↙ Exit fullscreen",
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                // Center transport cluster in a frosted pill for clear hierarchy
                PlayerTransportCluster(
                    accent = playerAccentColor,
                    isPlaying = DesktopPlayer.isPlaying,
                    seekSeconds = DesktopStorage.settings.defaultSeekSeconds,
                    onPlayPause = { DesktopPlayer.togglePlay() },
                    onSeekBack = {
                        DesktopPlayer.seekRelative(-DesktopStorage.settings.defaultSeekSeconds.toLong())
                    },
                    onSeekForward = {
                        DesktopPlayer.seekRelative(DesktopStorage.settings.defaultSeekSeconds.toLong())
                    },
                    modifier = Modifier.align(Alignment.Center)
                )

                // Bottom gradient & control bar (roomier in fullscreen). The bar
                // itself is PlayerControlBar; this only supplies state and the
                // scrub preview bubble above it.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isFullscreen) 168.dp else 148.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.94f))
                            )
                        )
                        .padding(horizontal = if (isFullscreen) 40.dp else 20.dp, vertical = 10.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter)) {
                        // Seek Bar: click jumps, drag scrubs with a live preview,
                        // backend commit happens once on release. While scrubbing
                        // the thumb shows the preview position; otherwise it
                        // follows live playback, so bar and video stay in sync.
                        // Unknown duration (live): preview in %, commit via the
                        // fractional API — no division by zero anywhere.
                        val scrubDuration = DesktopPlayer.totalDurationMs
                        val liveProgress = if (scrubDuration > 0) {
                            msToFraction(DesktopPlayer.currentTimeMs, scrubDuration)
                        } else DesktopPlayer.position
                        var scrubFraction by remember { mutableStateOf<Float?>(null) }
                        val scrubbing = scrubFraction != null
                        val sliderValue = scrubFraction ?: liveProgress

                        if (scrubbing) {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    color = Color.Black.copy(alpha = 0.80f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f))
                                ) {
                                    Text(
                                        text = if (scrubDuration > 0) {
                                            "${formatMs(fractionToMs(sliderValue, scrubDuration))} → ${formatMs(scrubDuration)}"
                                        } else {
                                            "${(sliderValue * 100).toInt()}%"
                                        },
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }

                        PlayerControlBar(
                            accent = playerAccentColor,
                            isPlaying = DesktopPlayer.isPlaying,
                            positionFraction = sliderValue,
                            currentLabel = formatMs(DesktopPlayer.currentTimeMs),
                            durationLabel = formatMs(DesktopPlayer.totalDurationMs),
                            volumeFraction = DesktopPlayer.volume / 100f,
                            muted = DesktopPlayer.isMuted || DesktopPlayer.volume == 0,
                            speedLabel = "${DesktopPlayer.playbackSpeed}x",
                            sizeLabel = DesktopPlayer.resizeMode.label,
                            audioLabel = if (!DesktopPlayer.tracksReady) "Audio …" else "Audio",
                            subtitlesActive = DesktopPlayer.selectedSubtitleTrackId != -1,
                            showSourceButton = sources.isNotEmpty(),
                            isFullscreen = isFullscreen,
                            onTogglePlay = { DesktopPlayer.togglePlay() },
                            onScrub = { scrubFraction = it },
                            onSeekCommit = { fraction ->
                                scrubFraction = null
                                if (scrubDuration > 0) {
                                    DesktopPlayer.seekToTime(fractionToMs(fraction, scrubDuration))
                                } else {
                                    DesktopPlayer.seekTo(fraction)
                                }
                            },
                            onToggleMute = { DesktopPlayer.togglePlayerMute() },
                            onVolumeChange = { DesktopPlayer.setPlayerVolume((it * 100).toInt()) },
                            onSelectSpeed = { DesktopPlayer.setSpeed(it) },
                            onSelectResize = { DesktopPlayer.changeResizeMode(it) },
                            onAudio = { showAudioDialog = true },
                            onSubtitles = { showSubtitleDialog = true },
                            onSource = { showSourceDialog = true },
                            onToggleFullscreen = onToggleFullscreen,
                            showEpisodes = episodeIndex != null,
                            episodesActive = showEpisodeSidebar,
                            onEpisodes = { showEpisodeSidebar = !showEpisodeSidebar },
                            onMenuExpandedChange = { open -> speedOrResizeMenuOpen = open }
                        )
                    }
                }
            }
        }

        // Skip actions are independent of the auto-hiding transport controls.
        // OTT skip prompts must appear as soon as the current playhead enters a
        // known range, even if the mouse has been idle and the control bar has
        // faded out. They still disappear at the segment end, after use, or
        // when seeking outside the range.
        val skipButton = selectSkipButton(
            skipRange, DesktopPlayer.currentTimeMs,
            DesktopPlayer.totalDurationMs, skipUsedKinds
        )
        AnimatedVisibility(
            visible = skipButton != null && skipRange != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            val activeButton = skipButton ?: return@AnimatedVisibility
            val activeRange = skipRange ?: return@AnimatedVisibility
            val segmentEndMs = when (activeButton) {
                SkipButtonKind.INTRO -> activeRange.introEndMs
                SkipButtonKind.RECAP -> activeRange.recapEndMs
                SkipButtonKind.ENDING -> activeRange.endingEndMs
            }
            // Ending with a known next episode and autoplay enabled lands near
            // the credits tail so the normal finished flow picks up promptly.
            val durationMs = DesktopPlayer.totalDurationMs
            val targetMs = if (activeButton == SkipButtonKind.ENDING &&
                hasNextEpisode && DesktopStorage.settings.autoPlayNextEpisode && durationMs > 0
            ) {
                maxOf(segmentEndMs, durationMs - 2000L)
            } else segmentEndMs
            Column(
                modifier = Modifier.fillMaxSize().padding(top = 108.dp, end = 20.dp),
                verticalArrangement = Arrangement.Top,
                horizontalAlignment = Alignment.End
            ) {
                SkipJumpButton(
                    when (activeButton) {
                        SkipButtonKind.INTRO -> "Skip Intro ▶"
                        SkipButtonKind.RECAP -> "Skip Recap ▶"
                        SkipButtonKind.ENDING -> "Skip Ending ▶"
                    }
                ) {
                    val positionAtClick = DesktopPlayer.currentTimeMs
                    DesktopPlayer.seekToTime(targetMs)
                    if (!DesktopPlayer.isPlaying) DesktopPlayer.togglePlay()
                    skipUsedKinds = skipUsedKinds + activeButton.key
                    // A seek can be dropped while VLC is still refilling its
                    // cache. Mark the kind used only when the jump lands; if
                    // the playhead never moved, put the button back so the
                    // press is not silently lost.
                    playerListScope.launch {
                        delay(4_000)
                        val stillThere = selectSkipButton(
                            skipRange, DesktopPlayer.currentTimeMs,
                            DesktopPlayer.totalDurationMs, emptySet()
                        ) == activeButton
                        val moved = kotlin.math.abs(DesktopPlayer.currentTimeMs - positionAtClick) > 2_000L
                        if (stillThere && !moved) skipUsedKinds = skipUsedKinds - activeButton.key
                    }
                }
            }
        }
    }

    // Up-next card. It sits outside the auto-hiding controls so it stays
    // readable while the credits play and after the transport bar fades.
    // Timing: offered from the moment the credits scene starts (or the
    // last NEXT_EPISODE_FALLBACK_LEAD_MS when the episode has no credits
    // markers), and kept through the end. Never on the intro or recap. The
    // handoff is resolved while the card is up so pressing it is instant.
    val offerNextEpisode = shouldOfferNextEpisode(
        hasNextEpisode = hasNextEpisode,
        positionMs = DesktopPlayer.currentTimeMs,
        durationMs = DesktopPlayer.totalDurationMs,
        range = skipRange,
        playbackEnded = DesktopPlayer.playbackEnded
    )

    LaunchedEffect(offerNextEpisode) {
        if (!offerNextEpisode) return@LaunchedEffect
        if (nextEpisodeDestination != null || nextEpisodeLoading || nextEpisodeError != null) {
            return@LaunchedEffect
        }
        nextEpisodeLoading = true
        val destination = loadNextDestination()
        nextEpisodeLoading = false
        if (destination != null) {
            nextEpisodeDestination = destination
        } else {
            nextEpisodeError =
                "Could not load the next episode. Try again, or pick it from the episode list."
        }
    }

    // Autoplay: with the handoff resolved the card counts down and then moves on
    // by itself. Cancelling flips the latch, which cancels this effect mid-delay
    // and leaves the card on screen as a manual choice.
    val autoAdvanceNext = shouldAutoAdvanceNextEpisode(
        autoPlayEnabled = DesktopStorage.settings.autoPlayNextEpisode,
        offerVisible = offerNextEpisode,
        destinationReady = nextEpisodeDestination != null,
        cancelled = autoAdvanceCancelled
    )

    LaunchedEffect(autoAdvanceNext) {
        if (!autoAdvanceNext) {
            autoAdvanceSeconds = 0
            return@LaunchedEffect
        }
        for (remaining in NEXT_EPISODE_AUTO_ADVANCE_SECONDS downTo 1) {
            autoAdvanceSeconds = remaining
            delay(1_000L)
        }
        playNextEpisode()
        autoAdvanceSeconds = 0
    }

    val countingDown = autoAdvanceSeconds > 0

    if (offerNextEpisode) {
        Box(
            modifier = Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 24.dp),
            contentAlignment = Alignment.BottomEnd
        ) {
            Surface(
                color = Color(0xF20B0B12),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
            ) {
                Column(
                    modifier = Modifier.widthIn(max = 340.dp).padding(horizontal = 18.dp, vertical = 16.dp)
                ) {
                    Text(
                        text = "UP NEXT",
                        color = Color.White.copy(alpha = 0.55f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = nextEpisodeError
                            ?: when {
                                nextEpisodeLoading -> "Preparing the next episode…"
                                nextEpisodeDestination != null ->
                                    "Up next: ${nextEpisodeDestination?.episodeTitle ?: "the next episode"}"
                                else -> "The next episode is ready to play."
                            },
                        color = Color.White,
                        fontSize = 13.sp,
                        lineHeight = 17.sp
                    )
                    if (countingDown) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Starting in ${autoAdvanceSeconds}s",
                            color = playerAccentColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (nextEpisodeLoading) {
                            CircularProgressIndicator(
                                color = playerAccentColor,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Text("Finding a source…", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                        } else {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color.White)
                                    .focusable()
                                    .clickable { playNextEpisode() }
                                    .padding(horizontal = 18.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = if (nextEpisodeError != null) "Try again" else "Next Episode ▶",
                                    color = Color.Black,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (countingDown) {
                                Text(
                                    text = "Cancel",
                                    color = Color.White.copy(alpha = 0.75f),
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(20.dp))
                                        .clickable { autoAdvanceCancelled = true }
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Episode sidebar: a right-hand sheet over the video, listing every
    // episode so one can be started from here. It is independent of the
    // auto-hiding transport bar.
    if (showEpisodeSidebar) {
        EpisodeSidebarSheet(
            episodes = sidebarEpisodes,
            loading = episodeListLoading,
            loadError = episodeListError,
            switchError = episodeSwitchError,
            currentKey = episodeKeyOfCurrent,
            pendingKey = pendingEpisodeKey,
            seriesThumb = loadedSeries?.posterUrl ?: posterUrl,
            accent = playerAccentColor,
            onClose = { showEpisodeSidebar = false },
            onRetry = { episodeListAttempt += 1 },
            onPlayEpisode = { episode, index -> playEpisode(episode, index) }
        )
    }

    // Audio Track Selection Dialog
    if (showAudioDialog) {
        AlertDialog(
            onDismissRequest = { showAudioDialog = false },
            title = { Text("Audio Track") },
            text = {
                Column {
                    if (DesktopPlayer.audioTracks.isEmpty()) {
                        Text(if (DesktopPlayer.tracksReady) "This video has no selectable audio tracks." else "Reading audio tracks…")
                    } else {
                        for (track in DesktopPlayer.audioTracks) {
                            val isSelected = track.id == DesktopPlayer.selectedAudioTrackId
                            val channelSuffix = track.channels?.let { " · ${it}ch" } ?: ""
                            Text(
                                text = "${track.name}$channelSuffix ${if (isSelected) "✓" else ""}",
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        DesktopPlayer.selectAudioTrack(track.id)
                                        showAudioDialog = false
                                    }
                                    .padding(vertical = 8.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Column {
                    if (DesktopPlayer.diagnostics.isNotBlank()) {
                        Text(
                            text = DesktopPlayer.diagnostics,
                            fontSize = 10.5.sp,
                            color = ShiopaStyle.TextMuted,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                        )
                    }
                    TextButton(onClick = { showAudioDialog = false }) {
                        Text("Close")
                    }
                }
            }
        )
    }

    // Subtitle Track Selection Dialog
    if (showSubtitleDialog) {
        AlertDialog(
            onDismissRequest = { showSubtitleDialog = false },
            title = { Text("Subtitles & Timing") },
            text = {
                Column {
                    Text("Subtitle Delay: ${DesktopPlayer.subtitleDelayMs} ms", fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { DesktopPlayer.setSubtitleDelay(-500L) }) { Text("-500ms") }
                        Button(onClick = { DesktopPlayer.setSubtitleDelay(500L) }) { Text("+500ms") }
                        TextButton(onClick = { DesktopPlayer.setSubtitleDelay(-DesktopPlayer.subtitleDelayMs) }) { Text("Reset") }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text("Available Tracks:", fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "Turn subtitles off${if (DesktopPlayer.selectedSubtitleTrackId == -1) "  ✓" else ""}",
                        color = if (DesktopPlayer.selectedSubtitleTrackId == -1) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.fillMaxWidth().clickable {
                            DesktopPlayer.selectSubtitleTrack(-1)
                            showSubtitleDialog = false
                        }.padding(vertical = 8.dp)
                    )

                    if (DesktopPlayer.subtitleTracks.isEmpty()) {
                        Text(if (DesktopPlayer.tracksReady) "No embedded subtitle tracks detected." else "Reading subtitle tracks…")
                    } else {
                        for (track in DesktopPlayer.subtitleTracks) {
                            val isSelected = track.id == DesktopPlayer.selectedSubtitleTrackId
                            Text(
                                text = "${track.name} ${if (isSelected) "✓" else ""}",
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        DesktopPlayer.selectSubtitleTrack(track.id)
                                        showSubtitleDialog = false
                                    }
                                    .padding(vertical = 8.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(onClick = {
                        showSubtitleDialog = false
                        SwingUtilities.invokeLater {
                            val chooser = JFileChooser().apply { dialogTitle = "Select subtitle file" }
                            if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                                DesktopPlayer.addSubtitleFile(chooser.selectedFile)
                            }
                        }
                    }) { Text("Load subtitle file…") }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSubtitleDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    if (showSourceDialog) {
        val sortedPlaybackSources = sortPlaybackSources(sources, { it.name }, { it.quality })
        AlertDialog(
            onDismissRequest = { showSourceDialog = false },
            title = { Text("Playback source") },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "${sortedPlaybackSources.size} streams available:",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    Text(
                        text = "Recommended option is listed first. SDR 1080p is preferred when available; 4K/HDR remains selectable.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    // Scroll state is keyed by playback so switching streams
                    // restarts at the top; the set is fixed while picking.
                    val playbackListFocus = remember { FocusRequester() }
                    val playbackSourceListState = remember(title, mediaUrl ?: url) { LazyListState() }
                    LaunchedEffect(showSourceDialog) {
                        if (showSourceDialog) {
                            playbackSourceListState.scrollToItem(0)
                            runCatching { playbackListFocus.requestFocus() }
                        }
                    }
                    // Picker shares one measured viewport capped to the dialog
                    // space: no dead area, no desync in any window mode.
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val playbackViewportMax = (maxHeight * 0.62f).coerceIn(220.dp, 480.dp)
                        val playbackLayout = playbackSourceListState.layoutInfo
                        val playbackTotal = playbackLayout.totalItemsCount
                        val playbackFirst = playbackLayout.visibleItemsInfo.firstOrNull()?.index ?: 0
                        val playbackLast = playbackLayout.visibleItemsInfo.lastOrNull()?.index ?: -1
                        if (playbackFirst > 0) {
                            Text(
                                text = "↑ Scroll up — $playbackFirst above",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = playerAccentColor,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                        }
                            // Overlay pattern (same as Available Streams): the list sets
                            // the height; the scrollbar overlays at the measured
                            // height and shows only when content scrolls.
                            var playbackListHeightPx by remember { mutableIntStateOf(0) }
                            val playbackScrollable = playbackSourceListState.canScrollForward || playbackSourceListState.canScrollBackward
                            Box(modifier = Modifier.fillMaxWidth()) {
                        LazyColumn(
                            state = playbackSourceListState,
                            modifier = Modifier.fillMaxWidth().heightIn(max = playbackViewportMax)
                                .onSizeChanged { playbackListHeightPx = it.height }
                                .focusRequester(playbackListFocus).focusable()
                                .onPreviewKeyEvent { handleSourceListKey(it, playbackSourceListState, playerListScope) },
                            contentPadding = PaddingValues(end = 16.dp, top = 2.dp, bottom = 2.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            items(sortedPlaybackSources, key = { it.url }) { source ->
                                Text(
                                    text = "${source.name} · ${source.quality}p · ${source.type}${if (source.url == sortedPlaybackSources.firstOrNull()?.url) " · Recommended" else ""}${if (source.url == DesktopPlayer.currentMediaUrl) "  ✓ Playing" else ""}",
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        showSourceDialog = false
                                        DesktopPlayer.playAsync(
                                            source.url, title, episodeTitle, DesktopPlayer.currentTimeMs,
                                            headers = source.headers
                                        )
                                    }.padding(vertical = 10.dp),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                            if (playbackScrollable && playbackListHeightPx > 0) {
                                VerticalScrollbar(
                                    adapter = rememberScrollbarAdapter(playbackSourceListState),
                                    style = ScrollbarStyle(
                                        minimalHeight = 48.dp,
                                        thickness = 10.dp,
                                        shape = RoundedCornerShape(5.dp),
                                        hoverDurationMillis = 300,
                                        unhoverColor = playerAccentColor.copy(alpha = 0.55f),
                                        hoverColor = playerAccentColor
                                    ),
                                    modifier = Modifier.align(Alignment.CenterEnd)
                                        .height(with(LocalDensity.current) { playbackListHeightPx.toDp() })
                                )
                            }
                            }
                        if (playbackLast < playbackTotal - 1) {
                            val playbackRemaining = playbackTotal - 1 - playbackLast
                            Text(
                                text = "↓ Scroll for more — $playbackRemaining of $playbackTotal remaining",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = playerAccentColor,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSourceDialog = false }) { Text("Close") } }
        )
    }

    // Manual skip-marking dialog removed: automatic detection works without any
    // setup, and previously stored marks are still honored by the lookup.
    // (Manual capture rows removed with the setup dialog; kept functions below
    // are the jump button used by automatic detection.)
}

/**
 * Right-hand episode sheet for the player: every episode the provider listed,
 * the one playing now, and a row that starts any other. Purely presentational —
 * the caller owns loading, the failures, and the act of starting an episode.
 */
@Composable
private fun EpisodeSidebarSheet(
    episodes: List<Episode>,
    loading: Boolean,
    loadError: String?,
    switchError: String?,
    currentKey: String?,
    pendingKey: String?,
    seriesThumb: String?,
    accent: Color,
    onClose: () -> Unit,
    onRetry: () -> Unit,
    onPlayEpisode: (Episode, Int) -> Unit
) {
    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.End) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(Color.Black.copy(alpha = 0.32f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onClose() }
        )
        Surface(
            color = Color(0xF70B0B12),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
            modifier = Modifier.fillMaxHeight().width(384.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Episodes",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = when {
                                episodes.isEmpty() -> "Series episodes"
                                episodes.size == 1 -> "1 episode"
                                else -> "${episodes.size} episodes"
                            },
                            color = Color.White.copy(alpha = 0.55f),
                            fontSize = 11.5.sp
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .clickable { onClose() },
                        contentAlignment = Alignment.Center
                    ) {
                        ShiopaIcon(
                            icon = ShiopaIcon.Close,
                            size = 13.dp,
                            tint = Color.White.copy(alpha = 0.75f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Box(modifier = Modifier.weight(1f)) {
                    when {
                        loading && episodes.isEmpty() -> Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(
                                color = accent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Loading episodes…",
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = 12.5.sp
                            )
                        }

                        loadError != null -> Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = loadError ?: "",
                                color = Color.White.copy(alpha = 0.8f),
                                fontSize = 12.5.sp
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color.White)
                                    .clickable { onRetry() }
                                    .padding(horizontal = 18.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = "Try again",
                                    color = Color.Black,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        episodes.isEmpty() -> Text(
                            text = "This provider did not list any episodes for this series.",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 12.5.sp
                        )

                        else -> {
                            val sidebarListState = rememberLazyListState()
                            // Open on the playing row (plus one above it for
                            // context) instead of at episode one: provider
                            // lists can run to hundreds of rows. currentIndex
                            // changes from -1 to the real index when the list
                            // arrives, so keying on it alone covers loading.
                            val currentIndex = episodes.indexOfFirst {
                                episodeKey(it) == currentKey
                            }
                            LaunchedEffect(currentIndex) {
                                if (currentIndex >= 0) {
                                    sidebarListState.scrollToItem(
                                        (currentIndex - 1).coerceAtLeast(0)
                                    )
                                }
                            }
                            LazyColumn(
                                state = sidebarListState,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                itemsIndexed(episodes) { index, episode ->
                                    val key = episodeKey(episode)
                                    EpisodeListRow(
                                        positionLabel = episodeLabel(episode, episodes),
                                        title = episode.name
                                            ?: "Episode ${episode.episode ?: "?"}",
                                        thumbUrl = episode.posterUrl
                                            ?.takeIf { it.isNotBlank() }
                                            ?: seriesThumb,
                                        active = key == currentKey,
                                        busy = key == pendingKey,
                                        accent = accent,
                                        onClick = {
                                            if (key == currentKey) {
                                                onClose()
                                            } else {
                                                onPlayEpisode(episode, index)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                if (switchError != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = switchError ?: "",
                        color = Color(0xFFFF8A8A),
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

/**
 * One row of the player's episode sidebar: the provider's own artwork, its
 * numbering, the episode name, and whether it is the one playing now.
 */
@Composable
private fun EpisodeListRow(
    positionLabel: String,
    title: String,
    thumbUrl: String?,
    active: Boolean,
    busy: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(
                when {
                    active -> accent.copy(alpha = 0.16f)
                    hovered -> Color.White.copy(alpha = 0.07f)
                    else -> Color.Transparent
                }
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 16:9 frame; when the provider ships no episode still the series poster
        // stands in, and with neither the row keeps the frame with a glyph so
        // the list never jitters between rows of different heights.
        Box(
            modifier = Modifier
                .size(width = 96.dp, height = 54.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(Color.White.copy(alpha = 0.07f)),
            contentAlignment = Alignment.Center
        ) {
            if (!thumbUrl.isNullOrBlank()) {
                AsyncImage(
                    model = thumbUrl,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                ShiopaIcon(
                    icon = ShiopaIcon.EpisodeList,
                    size = 18.dp,
                    tint = Color.White.copy(alpha = 0.35f)
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(
                text = positionLabel,
                color = if (active) accent else Color.White.copy(alpha = 0.45f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = title,
                color = if (active) Color.White else Color.White.copy(alpha = 0.88f),
                fontSize = 12.5.sp,
                lineHeight = 16.sp,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
        }

        if (busy) {
            CircularProgressIndicator(
                color = accent,
                strokeWidth = 2.dp,
                modifier = Modifier.size(14.dp)
            )
        } else if (active) {
            Text(
                text = "NOW",
                color = accent,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
    }
}

/** Stable identity of an episode inside one series ("season:episode"). */
private fun episodeKey(episode: Episode): String =
    "${episode.season ?: 0}:${episode.episode ?: 0}"

/** "E4", or "S2 E4" when the series numbers more than one season. */
private fun episodeLabel(episode: Episode, all: List<Episode>): String {
    val seasons = all.mapNotNull { it.season }.distinct()
    val number = episode.episode?.toString() ?: "?"
    return if (seasons.size > 1 && episode.season != null) {
        "S${episode.season} E$number"
    } else {
        "E$number"
    }
}

@Composable
private fun SkipJumpButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier.clip(RoundedCornerShape(20.dp))
            .background(Color.White)
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
        Text(label, color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

private fun formatMs(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}
