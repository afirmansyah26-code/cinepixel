package com.idlix.tv.ui.util

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Menempelkan token query HLS IDLIX (mis. `t=...&pm=browser`) ke URL playlist, segmen, atau
 * subtitle yang belum memiliki parameter `t`.
 *
 * Segmen di dalam playlist IDLIX berada di host CDN yang berbeda dari host master playlist
 * (`g5.*`, dll.), sehingga token harus ditempel tanpa membatasi host tujuan.
 */
internal fun appendPlaybackTokenQuery(url: String, tokenQuery: String): String {
    if (tokenQuery.isBlank()) return url
    val parsed = url.toHttpUrlOrNull() ?: return url
    if (parsed.queryParameter("t") != null) return url
    val delimiter = if (url.contains("?")) "&" else "?"
    return "$url$delimiter$tokenQuery"
}
