package com.idlix.tv.data.api

object IdlixSource {
    const val DEFAULT_BASE_URL = "https://z3.idlixku.com/"
    const val DEFAULT_ORIGIN = "https://z3.idlixku.com"
    const val DEFAULT_REDEEM_URL = "https://e2e.majorplay.net/api/play"
    const val CLIENT_VERSION = "1.9.0"

    val LEGACY_HOSTS = setOf(
        "idlixku.com",
        "z1.idlixku.com",
        "z2.idlixku.com",
        "streamapi.abdiworks.my.id"
    )

    val BASE_URL: String
        get() = ApiClient.getActiveOrigin()

    val ORIGIN: String
        get() = ApiClient.getActiveOrigin()

    val REFERER: String
        get() = "${ApiClient.getActiveOrigin()}/"
}
