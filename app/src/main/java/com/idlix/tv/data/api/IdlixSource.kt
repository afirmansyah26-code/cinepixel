package com.idlix.tv.data.api

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

object IdlixSource {
    const val DEFAULT_BASE_URL = "https://z4.idlixku.com/"
    const val DEFAULT_ORIGIN = "https://z4.idlixku.com"
    const val DEFAULT_REDEEM_URL = "https://e2e.majorplay.net/api/play"
    const val CLIENT_VERSION = "1.9.0"

    val LEGACY_HOSTS = setOf(
        "idlixku.com",
        "z1.idlixku.com",
        "z2.idlixku.com",
        "z3.idlixku.com",
        "streamapi.abdiworks.my.id"
    )

    val BASE_URL: String
        get() = ApiClient.getActiveOrigin()

    val ORIGIN: String
        get() = ApiClient.getActiveOrigin()

    val REFERER: String
        get() = "${ApiClient.getActiveOrigin()}/"

    fun canonicalOrigin(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isBlank()) return DEFAULT_ORIGIN
        val parsed = trimmed.toHttpUrlOrNull() ?: return trimmed
        return if (LEGACY_HOSTS.any { it.equals(parsed.host, ignoreCase = true) }) {
            DEFAULT_ORIGIN
        } else {
            ApiClient.originOf(parsed)
        }
    }
}
