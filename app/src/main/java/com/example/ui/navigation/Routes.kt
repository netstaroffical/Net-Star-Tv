package com.example.ui.navigation

object Routes {
    const val HOME = "home"
    const val LIVE_TV = "live_tv"
    const val KIDS = "kids"
    const val FAVORITES = "favorites"
    const val EXPLORE = "explore"
    const val DOWNLOADS = "downloads"
    const val SETTINGS = "settings"
    const val DETAIL = "detail/{mediaId}"
    const val PLAYER = "player"
    const val WEB_BRIDGE = "web_bridge"

    fun detail(mediaId: String): String = "detail/$mediaId"
}
