package com.idlix.tv.data.api

import android.content.Context
import android.os.Build
import com.idlix.tv.BuildConfig
import com.idlix.tv.IdlixTvApp
import com.idlix.tv.data.local.AuthCookieJar
import com.idlix.tv.data.model.ApiErrorResponse
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import okhttp3.Authenticator
import okhttp3.Dns
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.Route
import okhttp3.dnsoverhttps.DnsOverHttps
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.net.InetAddress
import java.net.URI
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

object ApiClient {

    private const val PREFS_CONFIG = "idlix_config"
    private const val PREF_KEY_MIRROR_URL = "custom_backend_url"
    private const val PREF_KEY_DNS_PROVIDER = "dns_provider"

    const val DNS_CLOUDFLARE = "cloudflare"
    const val DNS_ADGUARD = "adguard"
    const val DNS_GOOGLE = "google"
    const val DNS_SYSTEM = "system"

    private val DID_COOKIE_REGEX = Regex("did=([a-fA-F0-9]{20,64})")

    @OptIn(ExperimentalSerializationApi::class)
    val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
        // IDLIX menolak claim jika field opsional dikirim sebagai null eksplisit.
        // Field nullable bernilai null harus dihilangkan dari body JSON.
        explicitNulls = false
    }

    @Volatile
    private var currentBaseUrl: String? = null

    @Volatile
    private var currentDnsProvider: String? = null

    private val refreshLock = Any()

    val cookieJar: AuthCookieJar by lazy {
        AuthCookieJar.getInstance(IdlixTvApp.appContext)
    }

    fun getDnsProvider(): String {
        currentDnsProvider?.let { return it }
        val saved = runCatching {
            val prefs = IdlixTvApp.appContext.getSharedPreferences(PREFS_CONFIG, Context.MODE_PRIVATE)
            prefs.getString(PREF_KEY_DNS_PROVIDER, null)
        }.getOrNull()
        val resolved = saved?.takeIf { it.isNotBlank() } ?: DNS_CLOUDFLARE
        currentDnsProvider = resolved
        return resolved
    }

    fun setDnsProvider(provider: String) {
        val normalized = when (provider.lowercase()) {
            DNS_ADGUARD -> DNS_ADGUARD
            DNS_GOOGLE -> DNS_GOOGLE
            DNS_SYSTEM -> DNS_SYSTEM
            else -> DNS_CLOUDFLARE
        }
        currentDnsProvider = normalized
        runCatching {
            val prefs = IdlixTvApp.appContext.getSharedPreferences(PREFS_CONFIG, Context.MODE_PRIVATE)
            prefs.edit().putString(PREF_KEY_DNS_PROVIDER, normalized).apply()
        }
    }

    private fun migrateLegacyUrl(url: String): String {
        val host = runCatching { URI(url).host }.getOrNull() ?: return url
        return if (IdlixSource.LEGACY_HOSTS.any { it.equals(host, ignoreCase = true) }) {
            IdlixSource.DEFAULT_BASE_URL
        } else {
            url
        }
    }

    fun getBaseUrl(): String {
        currentBaseUrl?.let { return it }
        val saved = runCatching {
            val prefs = IdlixTvApp.appContext.getSharedPreferences(PREFS_CONFIG, Context.MODE_PRIVATE)
            prefs.getString(PREF_KEY_MIRROR_URL, null)
        }.getOrNull()

        val raw = if (!saved.isNullOrBlank()) {
            val withSlash = if (saved.endsWith("/")) saved else "$saved/"
            migrateLegacyUrl(withSlash)
        } else {
            val configured = BuildConfig.BACKEND_API_URL.ifBlank { IdlixSource.DEFAULT_BASE_URL }
            val withSlash = if (configured.endsWith("/")) configured else "$configured/"
            migrateLegacyUrl(withSlash)
        }

        val normalized = if (raw.endsWith("/")) raw else "$raw/"
        if (!saved.isNullOrBlank() && !saved.equals(normalized, ignoreCase = true)) {
            setBaseUrl(normalized)
        } else {
            currentBaseUrl = normalized
        }
        return normalized
    }

    fun setBaseUrl(newUrl: String) {
        val trimmed = newUrl.trim()
        if (trimmed.isBlank()) return
        val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
        val formatted = if (withScheme.endsWith("/")) withScheme else "$withScheme/"
        val migrated = migrateLegacyUrl(formatted)
        currentBaseUrl = migrated
        runCatching {
            val prefs = IdlixTvApp.appContext.getSharedPreferences(PREFS_CONFIG, Context.MODE_PRIVATE)
            prefs.edit().putString(PREF_KEY_MIRROR_URL, migrated).apply()
        }
        synchronized(this) {
            _authApi = null
            _idlixApi = null
            _majorplayApi = null
            _v1Api = null
        }
    }

    fun resetBaseUrl() {
        setBaseUrl(IdlixSource.DEFAULT_BASE_URL)
    }

    fun getActiveOrigin(): String {
        val parsed = getBaseUrl().toHttpUrlOrNull() ?: return IdlixSource.DEFAULT_ORIGIN
        return originOf(parsed)
    }

    fun originOf(url: HttpUrl): String {
        val defaultPort = if (url.scheme == "https") 443 else 80
        val portSuffix = if (url.port != defaultPort) ":${url.port}" else ""
        return "${url.scheme}://${url.host}$portSuffix"
    }

    private fun buildClientFingerprint(): String {
        val brand = runCatching { Build.BRAND }.getOrDefault("android")
        val model = runCatching { Build.MODEL }.getOrDefault("device")
        val device = runCatching { Build.DEVICE }.getOrDefault("generic")
        val did = cookieJar.getOrCreateDeviceId()
        val payload = "$brand|$model|$device|$did"
        val digest = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private val bootstrapDnsClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    private fun buildDoh(url: String, vararg bootstrapIps: String): DnsOverHttps {
        val addresses = bootstrapIps.map { InetAddress.getByName(it) }
        return DnsOverHttps.Builder()
            .client(bootstrapDnsClient)
            .url(url.toHttpUrl())
            .bootstrapDnsHosts(addresses)
            .build()
    }

    private val cloudflareDoh: DnsOverHttps by lazy {
        buildDoh("https://cloudflare-dns.com/dns-query", "1.1.1.1", "1.0.0.1")
    }

    private val adguardDoh: DnsOverHttps by lazy {
        buildDoh("https://dns.adguard-dns.com/dns-query", "94.140.14.14", "94.140.15.15")
    }

    private val googleDoh: DnsOverHttps by lazy {
        buildDoh("https://dns.google/dns-query", "8.8.8.8", "8.8.4.4")
    }

    private val dynamicDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val provider = getDnsProvider()
            if (provider == DNS_SYSTEM) {
                return Dns.SYSTEM.lookup(hostname)
            }
            val resolver: Dns = when (provider) {
                DNS_ADGUARD -> adguardDoh
                DNS_GOOGLE -> googleDoh
                else -> cloudflareDoh
            }
            return try {
                resolver.lookup(hostname)
            } catch (_: Exception) {
                Dns.SYSTEM.lookup(hostname)
            }
        }
    }

    private val headerAndMirrorInterceptor = Interceptor { chain ->
        val original = chain.request()
        val url = original.url
        val origin = originOf(url)
        val path = url.encodedPath
        val host = url.host

        val builder = original.newBuilder()
            .header("Accept", "application/json, text/plain, */*")

        if (original.header("User-Agent") == null) {
            builder.header("User-Agent", "IdlixTV-Client/1.0 (Android TV)")
        }
        if (original.header("Referer") == null) {
            builder.header("Referer", "$origin/")
        }
        if (original.header("Origin") == null) {
            builder.header("Origin", origin)
        }

        val isIdlixDomain = host.equals("idlixku.com", ignoreCase = true) ||
            host.endsWith(".idlixku.com", ignoreCase = true) ||
            host.contains("idlix", ignoreCase = true)

        if (isIdlixDomain) {
            if (path.startsWith("/api/auth/") || path.startsWith("/api/watch/") || path.startsWith("/api/playback/")) {
                cookieJar.ensureDeviceCookie(url)
                if (original.header("X-Client-Version") == null) {
                    builder.header("X-Client-Version", IdlixSource.CLIENT_VERSION)
                }
            }
            if (path == "/api/auth/login" || path == "/api/auth/register") {
                if (original.header("X-Client-Fp") == null) {
                    builder.header("X-Client-Fp", buildClientFingerprint())
                }
            }
        }

        val response = chain.proceed(builder.build())

        // Capture server-issued device cookie (did)
        val setCookies = response.headers("Set-Cookie")
        for (rawCookie in setCookies) {
            val match = DID_COOKIE_REGEX.find(rawCookie)
            val didVal = match?.groupValues?.getOrNull(1)
            if (!didVal.isNullOrBlank()) {
                cookieJar.saveDeviceId(response.request.url, didVal)
            }
        }

        // Auto-follow mirror host redirect on GET requests
        val finalUrl = response.request.url
        if (original.method.equals("GET", ignoreCase = true) &&
            host.contains("idlix", ignoreCase = true) &&
            finalUrl.host.contains("idlix", ignoreCase = true) &&
            !host.equals(finalUrl.host, ignoreCase = true)
        ) {
            val newMirrorBase = "${originOf(finalUrl)}/"
            val activeBase = getBaseUrl()
            if (activeBase.contains("idlix", ignoreCase = true) &&
                !activeBase.equals(newMirrorBase, ignoreCase = true)
            ) {
                setBaseUrl(newMirrorBase)
            }
        }

        response
    }

    private val refreshHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(dynamicDns)
            .cookieJar(cookieJar)
            .addInterceptor(headerAndMirrorInterceptor)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    private val sessionAuthenticator = Authenticator { _: Route?, response: Response ->
        val req = response.request
        val url = req.url
        val path = url.encodedPath

        if (!url.host.contains("idlix", ignoreCase = true)) return@Authenticator null
        if (req.header("X-Auth-Retried") == "1") return@Authenticator null
        if (path.endsWith("/api/auth/login") ||
            path.endsWith("/api/auth/register") ||
            path.endsWith("/api/auth/refresh") ||
            path.endsWith("/api/auth/logout")
        ) {
            return@Authenticator null
        }

        if (!cookieJar.hasAuthCookies(url) && !cookieJar.isLoggedIn()) {
            return@Authenticator null
        }

        val cookieBefore = cookieJar.cookieHeaderFor(url)
        synchronized(refreshLock) {
            val cookieNow = cookieJar.cookieHeaderFor(url)
            if (cookieNow != cookieBefore && cookieJar.hasAuthCookies(url)) {
                return@Authenticator req.newBuilder()
                    .header("X-Auth-Retried", "1")
                    .build()
            }

            val origin = originOf(url)
            val refreshReq = Request.Builder()
                .url("$origin/api/auth/refresh?bootstrap=0")
                .post("{}".toRequestBody("application/json".toMediaType()))
                .header("X-Client-Version", IdlixSource.CLIENT_VERSION)
                .header("X-Refresh-Recovery", cookieJar.getOrCreateRefreshRecovery())
                .build()

            val refreshResp = runCatching {
                refreshHttpClient.newCall(refreshReq).execute()
            }.getOrNull() ?: return@Authenticator null

            refreshResp.use { resp ->
                val bodyText = runCatching { resp.body?.string().orEmpty() }.getOrDefault("")
                if (resp.isSuccessful) {
                    return@Authenticator req.newBuilder()
                        .header("X-Auth-Retried", "1")
                        .build()
                }

                val parsedErr = runCatching {
                    json.decodeFromString<ApiErrorResponse>(bodyText)
                }.getOrNull()

                if (resp.code == 409 || parsedErr?.code == "REFRESH_RACE") {
                    runCatching { Thread.sleep(350) }
                    val meReq = Request.Builder()
                        .url("$origin/api/auth/me")
                        .get()
                        .header("X-Client-Version", IdlixSource.CLIENT_VERSION)
                        .build()
                    val meOk = runCatching {
                        refreshHttpClient.newCall(meReq).execute().use { it.isSuccessful }
                    }.getOrDefault(false)
                    if (meOk) {
                        return@Authenticator req.newBuilder()
                            .header("X-Auth-Retried", "1")
                            .build()
                    }
                }

                if (resp.code == 401) {
                    cookieJar.clearAuthSession()
                }
            }
            null
        }
    }

    val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(dynamicDns)
            .cookieJar(cookieJar)
            .authenticator(sessionAuthenticator)
            .addInterceptor(headerAndMirrorInterceptor)
            .addInterceptor(HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            })
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    val playerOkHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(dynamicDns)
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    private fun buildRetrofit(baseUrl: String): Retrofit {
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
    }

    @Volatile
    private var _authApi: AuthApiService? = null
    val authApi: AuthApiService
        get() = _authApi ?: synchronized(this) {
            _authApi ?: buildRetrofit(getBaseUrl()).create(AuthApiService::class.java).also { _authApi = it }
        }

    @Volatile
    private var _idlixApi: IdlixApiService? = null
    val idlixApi: IdlixApiService
        get() = _idlixApi ?: synchronized(this) {
            _idlixApi ?: buildRetrofit(getBaseUrl()).create(IdlixApiService::class.java).also { _idlixApi = it }
        }

    @Volatile
    private var _majorplayApi: MajorplayApiService? = null
    val majorplayApi: MajorplayApiService
        get() = _majorplayApi ?: synchronized(this) {
            _majorplayApi ?: buildRetrofit(getBaseUrl()).create(MajorplayApiService::class.java).also { _majorplayApi = it }
        }

    @Volatile
    private var _v1Api: ApiV1Service? = null
    val v1Api: ApiV1Service
        get() = _v1Api ?: synchronized(this) {
            _v1Api ?: buildRetrofit(getBaseUrl()).create(ApiV1Service::class.java).also { _v1Api = it }
        }
}
