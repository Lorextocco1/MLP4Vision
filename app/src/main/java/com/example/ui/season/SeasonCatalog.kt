package com.example.ui.season

/**
 * Central season-to-playlist catalog for Equestria Hub.
 * Each season maps directly to its canonical YouTube playlist URL for Seal extraction.
 */
object SeasonCatalog {
    private val playlistBySeason: Map<Int, String> = mapOf(
        1 to "https://www.youtube.com/playlist?list=PLU9ooKuzeNWOrSAHNunmOsrxuSPCYGO_j",
        2 to "https://www.youtube.com/playlist?list=PLU9ooKuzeNWN8C0rk4cx3Zf_fUeyk32RJ",
        3 to "https://www.youtube.com/playlist?list=PLU9ooKuzeNWO1PVKWjHDixZlDxuaYoj5b",
        4 to "https://www.youtube.com/playlist?list=PLU9ooKuzeNWN1AyNoY1-CTDBTdky7UL6d",
        5 to "https://www.youtube.com/playlist?list=PLU9ooKuzeNWMIRyHxq8j-Q0kfxB609nIj",
        6 to "https://www.youtube.com/playlist?list=PLU9ooKuzeNWN2XKzbnr8lzQ1JZ7COq2sk",
        7 to "https://www.youtube.com/playlist?list=PLU9ooKuzeNWOKJv4SZhg_dxAKCjmqHQyY",
        8 to "https://www.youtube.com/playlist?list=PLU9ooKuzeNWMYABfXPjSE3B-7lCLPu9dg",
        9 to "https://www.youtube.com/playlist?list=PLU9ooKuzeNWN6Q7ZEzxvrupjUpBkyjcJK"
    )

    fun playlistUrlFor(seasonNumber: Int): String? = playlistBySeason[seasonNumber]
}
