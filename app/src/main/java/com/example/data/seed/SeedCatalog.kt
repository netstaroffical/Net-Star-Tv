package com.example.data.seed

import com.example.R
import com.example.data.local.ContinueWatchingEntity
import com.example.data.local.ExtensionEntity
import com.example.data.local.LiveChannelEntity
import com.example.data.model.EpisodeItem
import com.example.data.model.ExtensionType
import com.example.data.model.MediaItem
import com.example.data.model.MediaType
import com.example.data.model.StreamFormat
import com.example.data.model.StreamSource

object SeedCatalog {

    // Open-license Creative Commons films (Blender Foundation) & public adaptive streaming test endpoints.
    val featuredHero: MediaItem = MediaItem(
        id = "tears_of_steel",
        title = "Tears of Steel",
        subtitle = "Open Sci-Fi Feature · 4K HDR",
        description = "In a neon-drenched future Amsterdam, a band of scientists and warriors gather at the Oude Kerk to stage a desperate experiment that could reverse a robotic apocalypse.",
        type = MediaType.MOVIE,
        year = "2024 Remaster",
        rating = "8.7",
        durationLabel = "12m · Sci-Fi",
        genres = listOf("Sci-Fi", "Action", "Cyberpunk"),
        qualityBadge = "4K · HLS/MP4",
        posterRes = R.drawable.img_poster_cyber_1798489310510,
        backdropRes = R.drawable.img_hero_cosmos_1798489310339,
        providerName = "Blender Open Cinema",
        sources = listOf(
            StreamSource(
                id = "tos_hls",
                label = "Adaptive HLS Master",
                url = "https://demo.unified-streaming.com/k8s/features/stable/video/tears-of-steel/tears-of-steel.ism/.m3u8",
                quality = "1080p HLS",
                format = StreamFormat.HLS,
                provider = "Unified Stream"
            ),
            StreamSource(
                id = "tos_dash",
                label = "MPEG-DASH Stream",
                url = "https://dash.akamaized.net/envivio/EnvivioDash3/manifest.mpd",
                quality = "1080p DASH",
                format = StreamFormat.DASH,
                provider = "Akamai DASH"
            ),
            StreamSource(
                id = "tos_mp4",
                label = "Direct MP4 (Offline Ready)",
                url = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4",
                quality = "720p MP4",
                format = StreamFormat.MP4,
                provider = "Direct CDN",
                isDownloadable = true
            )
        )
    )

    val movies: List<MediaItem> = listOf(
        featuredHero,
        MediaItem(
            id = "sintel_fantasy",
            title = "Sintel",
            subtitle = "Epic Fantasy Short · Open Film",
            description = "A lone young woman searches across jagged peaks and crystal spires for a lost dragon companion in this breathtaking fantasy adventure.",
            type = MediaType.MOVIE,
            year = "Open Film",
            rating = "9.1",
            durationLabel = "15m · Fantasy",
            genres = listOf("Fantasy", "Adventure", "Animation"),
            qualityBadge = "FHD · MP4/HLS",
            posterRes = R.drawable.img_poster_citadel_1798489311183,
            backdropRes = R.drawable.img_poster_citadel_1798489311183,
            providerName = "Blender Open Cinema",
            sources = listOf(
                StreamSource(
                    id = "sintel_mp4",
                    label = "Direct MP4 (Offline Ready)",
                    url = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4",
                    quality = "720p MP4",
                    format = StreamFormat.MP4,
                    provider = "Direct CDN",
                    isDownloadable = true
                ),
                StreamSource(
                    id = "sintel_hls",
                    label = "Bitmovin Adaptive HLS",
                    url = "https://bitdash-a.akamaihd.net/content/sintel/hls/playlist.m3u8",
                    quality = "1080p HLS",
                    format = StreamFormat.HLS,
                    provider = "HLS Mirror"
                )
            )
        ),
        MediaItem(
            id = "big_buck_bunny",
            title = "Big Buck Bunny",
            subtitle = "Animated Classic · 60fps",
            description = "A giant, peace-loving rabbit finally decides enough is enough when a trio of mischievous forest rodents push him past his breaking point.",
            type = MediaType.MOVIE,
            year = "Open Film",
            rating = "8.9",
            durationLabel = "10m · Comedy",
            genres = listOf("Animation", "Comedy", "Family"),
            qualityBadge = "1080p · HLS/MP4",
            posterRes = R.drawable.img_hero_cosmos_1798489310339,
            backdropRes = R.drawable.img_hero_cosmos_1798489310339,
            providerName = "Blender Open Cinema",
            sources = listOf(
                StreamSource(
                    id = "bbb_hls",
                    label = "Mux Adaptive HLS",
                    url = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
                    quality = "1080p HLS",
                    format = StreamFormat.HLS,
                    provider = "Mux Stream"
                ),
                StreamSource(
                    id = "bbb_mp4",
                    label = "Direct MP4 (Offline Ready)",
                    url = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4",
                    quality = "720p MP4",
                    format = StreamFormat.MP4,
                    provider = "Direct CDN",
                    isDownloadable = true
                )
            )
        ),
        MediaItem(
            id = "elephants_dream",
            title = "Elephants Dream",
            subtitle = "Surreal Sci-Fi Anthology",
            description = "Two companions navigate an infinite, clockwork cybernetic machine whose rooms shift with memory, perception, and stark neon geometry.",
            type = MediaType.MOVIE,
            year = "Open Film",
            rating = "8.2",
            durationLabel = "11m · Sci-Fi",
            genres = listOf("Sci-Fi", "Mystery", "Art"),
            qualityBadge = "HD · MP4",
            posterRes = R.drawable.img_poster_cyber_1798489310510,
            backdropRes = R.drawable.img_poster_cyber_1798489310510,
            providerName = "Blender Open Cinema",
            sources = listOf(
                StreamSource(
                    id = "ed_mp4",
                    label = "Direct MP4 (Offline Ready)",
                    url = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4",
                    quality = "720p MP4",
                    format = StreamFormat.MP4,
                    provider = "Direct CDN",
                    isDownloadable = true
                )
            )
        )
    )

    val webSeries: List<MediaItem> = listOf(
        MediaItem(
            id = "horizon_chronicles",
            title = "Starlight Chronicles",
            subtitle = "Season 1 · 3 Open Episodes",
            description = "A curated web-series showcase demonstrating multi-episode playback, adaptive HLS/DASH switching, subtitle support, and auto-resume progress.",
            type = MediaType.SERIES,
            year = "Season 1",
            rating = "9.0",
            durationLabel = "3 Episodes",
            genres = listOf("Web Series", "Sci-Fi", "Showcase"),
            qualityBadge = "4K · MULTI",
            posterRes = R.drawable.img_live_broadcast_1798489310968,
            backdropRes = R.drawable.img_hero_cosmos_1798489310339,
            providerName = "Net Star Originals Demo",
            episodes = listOf(
                EpisodeItem(
                    id = "sc_s1e1",
                    season = 1,
                    number = 1,
                    title = "Pilot: Blazing Horizons",
                    durationLabel = "1m 15s",
                    synopsis = "Opening showcase episode testing fast MP4 buffering and crisp 720p/1080p scaling.",
                    thumbnailRes = R.drawable.img_hero_cosmos_1798489310339,
                    sources = listOf(
                        StreamSource(
                            id = "sc_e1_mp4",
                            label = "Direct MP4 (Offline Ready)",
                            url = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
                            quality = "720p MP4",
                            format = StreamFormat.MP4,
                            provider = "Direct CDN",
                            isDownloadable = true
                        )
                    )
                ),
                EpisodeItem(
                    id = "sc_s1e2",
                    season = 1,
                    number = 2,
                    title = "Signal: Great Escape",
                    durationLabel = "1m 20s",
                    synopsis = "High-contrast dynamic episode ideal for testing aspect ratio Fill/Zoom and playback speed controls.",
                    thumbnailRes = R.drawable.img_poster_cyber_1798489310510,
                    sources = listOf(
                        StreamSource(
                            id = "sc_e2_mp4",
                            label = "Direct MP4 (Offline Ready)",
                            url = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4",
                            quality = "720p MP4",
                            format = StreamFormat.MP4,
                            provider = "Direct CDN",
                            isDownloadable = true
                        )
                    )
                ),
                EpisodeItem(
                    id = "sc_s1e3",
                    season = 1,
                    number = 3,
                    title = "Finale: Joyride Protocol",
                    durationLabel = "1m 05s",
                    synopsis = "Wrap up the season with rapid adaptive switching and instant offline download verification.",
                    thumbnailRes = R.drawable.img_poster_citadel_1798489311183,
                    sources = listOf(
                        StreamSource(
                            id = "sc_e3_mp4",
                            label = "Direct MP4 (Offline Ready)",
                            url = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerJoyrides.mp4",
                            quality = "720p MP4",
                            format = StreamFormat.MP4,
                            provider = "Direct CDN",
                            isDownloadable = true
                        )
                    )
                )
            )
        ),
        MediaItem(
            id = "format_lab_series",
            title = "Format Lab Episodes",
            subtitle = "Multi-Codec Stream Tests",
            description = "Verify HLS, MPEG-DASH, and progressive Web/MP4 streams side-by-side inside Net Star's universal ExoPlayer engine.",
            type = MediaType.SERIES,
            year = "Lab Suite",
            rating = "8.8",
            durationLabel = "3 Streams",
            genres = listOf("HLS", "DASH", "MP4"),
            qualityBadge = "MULTI-CODEC",
            posterRes = R.drawable.img_poster_cyber_1798489310510,
            backdropRes = R.drawable.img_live_broadcast_1798489310968,
            providerName = "Media3 Engine",
            episodes = listOf(
                EpisodeItem(
                    id = "fl_s1e1",
                    season = 1,
                    number = 1,
                    title = "Adaptive HLS (.m3u8)",
                    durationLabel = "Live Test",
                    synopsis = "Apple BipBop advanced HLS stream with multi-bitrate video & audio track switching.",
                    thumbnailRes = R.drawable.img_live_broadcast_1798489310968,
                    sources = listOf(
                        StreamSource(
                            id = "fl_hls_src",
                            label = "Apple HLS BipBop",
                            url = "https://devstreaming-cdn.apple.com/videos/streaming/examples/img_bipbop_adv_example_fmp4/master.m3u8",
                            quality = "1080p HLS",
                            format = StreamFormat.HLS,
                            provider = "Apple CDN"
                        )
                    )
                ),
                EpisodeItem(
                    id = "fl_s1e2",
                    season = 1,
                    number = 2,
                    title = "MPEG-DASH (.mpd)",
                    durationLabel = "10m",
                    synopsis = "Adaptive MPEG-DASH segmented stream for testing low-latency seeking.",
                    thumbnailRes = R.drawable.img_hero_cosmos_1798489310339,
                    sources = listOf(
                        StreamSource(
                            id = "fl_dash_src",
                            label = "Akamai DASH Feed",
                            url = "https://dash.akamaized.net/envivio/EnvivioDash3/manifest.mpd",
                            quality = "1080p DASH",
                            format = StreamFormat.DASH,
                            provider = "Akamai"
                        )
                    )
                ),
                EpisodeItem(
                    id = "fl_s1e3",
                    season = 1,
                    number = 3,
                    title = "Subaru Outback Documentary Clip",
                    durationLabel = "47m",
                    synopsis = "Extended MP4 progressive stream great for scrubbing and offline resume tests.",
                    thumbnailRes = R.drawable.img_poster_citadel_1798489311183,
                    sources = listOf(
                        StreamSource(
                            id = "fl_mp4_src",
                            label = "Direct MP4",
                            url = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/SubaruOutbackOnStreetAndDirt.mp4",
                            quality = "720p MP4",
                            format = StreamFormat.MP4,
                            provider = "Direct CDN",
                            isDownloadable = true
                        )
                    )
                )
            )
        )
    )

    val allCatalogItems: List<MediaItem> = (movies + webSeries).distinctBy { it.id }

    fun seedLiveChannels(): List<LiveChannelEntity> = listOf(
        LiveChannelEntity(
            id = "live_nasa_tv",
            name = "Mux Adaptive Cinema 1",
            category = "Cinema",
            streamUrl = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
            quality = "1080p HLS",
            country = "INTL",
            sourcePlaylist = "Built-in",
            isFavorite = true
        ),
        LiveChannelEntity(
            id = "live_sintel_loop",
            name = "Open Fantasy Live",
            category = "Movies",
            streamUrl = "https://bitdash-a.akamaihd.net/content/sintel/hls/playlist.m3u8",
            quality = "1080p HLS",
            country = "INTL",
            sourcePlaylist = "Built-in",
            isFavorite = true
        ),
        LiveChannelEntity(
            id = "live_tos_scifi",
            name = "Sci-Fi Showcase HD",
            category = "Sci-Fi",
            streamUrl = "https://demo.unified-streaming.com/k8s/features/stable/video/tears-of-steel/tears-of-steel.ism/.m3u8",
            quality = "1080p HLS",
            country = "NL",
            sourcePlaylist = "Built-in"
        ),
        LiveChannelEntity(
            id = "live_bipbop_fmp4",
            name = "Multi-Audio Test Feed",
            category = "Tech",
            streamUrl = "https://devstreaming-cdn.apple.com/videos/streaming/examples/img_bipbop_adv_example_fmp4/master.m3u8",
            quality = "FHD HLS",
            country = "US",
            sourcePlaylist = "Built-in"
        ),
        LiveChannelEntity(
            id = "live_dw_dash",
            name = "DASH Ultra Stream",
            category = "Tech",
            streamUrl = "https://dash.akamaized.net/envivio/EnvivioDash3/manifest.mpd",
            quality = "1080p DASH",
            country = "INTL",
            sourcePlaylist = "Built-in"
        ),
        LiveChannelEntity(
            id = "live_mux_sintel",
            name = "Blender Shorts 24/7",
            category = "Animation",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4",
            quality = "720p MP4",
            country = "INTL",
            sourcePlaylist = "Built-in"
        )
    )

    fun seedExtensions(): List<ExtensionEntity> = listOf(
        ExtensionEntity(
            id = "ext_builtin_open_cinema",
            name = "Open Cinema Core",
            version = "1.0.0",
            typeName = ExtensionType.STREMIO_ADDON.name,
            endpointUrl = "https://peach.blender.org/",
            description = "Built-in open-license movies, web series episodes, and adaptive HLS/DASH test streams.",
            isEnabled = true,
            itemCount = allCatalogItems.size,
            lastSyncedAt = System.currentTimeMillis(),
            statusMessage = "Built-in · Active"
        ),
        ExtensionEntity(
            id = "ext_builtin_iptv_starter",
            name = "Starter Live TV Pack",
            version = "1.0",
            typeName = ExtensionType.M3U_PLAYLIST.name,
            endpointUrl = "builtin://livetv-starter.m3u",
            description = "Public test HLS/DASH live channels. Import any custom M3U/M3U8 playlist to expand Live TV.",
            isEnabled = true,
            itemCount = 6,
            lastSyncedAt = System.currentTimeMillis(),
            statusMessage = "Built-in · 6 channels"
        ),
        ExtensionEntity(
            id = "ext_builtin_torrserver",
            name = "TorrServer HTTP Bridge",
            version = "LAN",
            typeName = ExtensionType.TORRENT_BRIDGE.name,
            endpointUrl = "http://127.0.0.1:8090",
            description = "Bridge magnet & .torrent links into instant HTTP streams for Net Star's ExoPlayer.",
            isEnabled = true,
            itemCount = 1,
            lastSyncedAt = 0L,
            statusMessage = "Configure endpoint in Settings"
        )
    )

    fun seedInitialContinueWatching(): List<ContinueWatchingEntity> = listOf(
        ContinueWatchingEntity(
            mediaId = "tears_of_steel",
            title = "Tears of Steel",
            subtitle = "Sci-Fi · 1080p HLS",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4",
            formatName = StreamFormat.MP4.name,
            mediaTypeName = MediaType.MOVIE.name,
            positionMs = 195_000L,
            durationMs = 734_000L,
            artworkRes = R.drawable.img_hero_cosmos_1798489310339,
            isLive = false,
            updatedAt = System.currentTimeMillis() - 1000L
        ),
        ContinueWatchingEntity(
            mediaId = "sintel_fantasy",
            title = "Sintel",
            subtitle = "Fantasy · Direct MP4",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4",
            formatName = StreamFormat.MP4.name,
            mediaTypeName = MediaType.MOVIE.name,
            positionMs = 420_000L,
            durationMs = 888_000L,
            artworkRes = R.drawable.img_poster_citadel_1798489311183,
            isLive = false,
            updatedAt = System.currentTimeMillis() - 60_000L
        ),
        ContinueWatchingEntity(
            mediaId = "sc_s1e1",
            title = "Starlight Chronicles",
            subtitle = "S1 E1 · Blazing Horizons",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
            formatName = StreamFormat.MP4.name,
            mediaTypeName = MediaType.EPISODE.name,
            positionMs = 28_000L,
            durationMs = 75_000L,
            artworkRes = R.drawable.img_poster_cyber_1798489310510,
            isLive = false,
            updatedAt = System.currentTimeMillis() - 180_000L
        )
    )
}
