package com.idlix.tv.data.local

import android.content.Context
import android.content.SharedPreferences
import com.idlix.tv.data.model.IdlixUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import java.util.Locale
import java.util.UUID

class AuthCookieJar private constructor(context: Context) : CookieJar {

    @Serializable
    data class StoredCookie(
        val name: String,
        val value: String,
        val expiresAt: Long,
        val domain: String,
        val path: String,
        val secure: Boolean,
        val httpOnly: Boolean,
        val hostOnly: Boolean
    ) {
        fun toOkHttpCookie(): Cookie? {
            return runCatching {
                val normalizedDomain = if (domain == "idlixku.com" || domain.endsWith(".idlixku.com")) {
                    "idlixku.com"
                } else {
                    domain
                }
                val builder = Cookie.Builder()
                    .name(name)
                    .value(value)
                    .expiresAt(expiresAt)
                    .path(path)
                if (hostOnly && normalizedDomain != "idlixku.com") {
                    builder.hostOnlyDomain(normalizedDomain)
                } else {
                    builder.domain(normalizedDomain)
                }
                if (secure) builder.secure()
                if (httpOnly) builder.httpOnly()
                builder.build()
            }.getOrNull()
        }

        companion object {
            fun from(cookie: Cookie): StoredCookie = StoredCookie(
                name = cookie.name,
                value = cookie.value,
                expiresAt = cookie.expiresAt,
                domain = cookie.domain,
                path = cookie.path,
                secure = cookie.secure,
                httpOnly = cookie.httpOnly,
                hostOnly = cookie.hostOnly
            )
        }
    }

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val cookiesMap = LinkedHashMap<String, Cookie>()
    private val lock = Any()

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    @Volatile
    private var cachedDeviceId: String? = null

    @Volatile
    private var cachedRefreshRecovery: String? = null

    private val _currentUser = MutableStateFlow<IdlixUser?>(null)
    val currentUser: StateFlow<IdlixUser?> = _currentUser.asStateFlow()

    init {
        loadPersistedState()
    }

    private fun loadPersistedState() {
        runCatching {
            val rawCookies = prefs.getString(KEY_COOKIES, "[]") ?: "[]"
            val now = System.currentTimeMillis()
            val stored = json.decodeFromString<List<StoredCookie>>(rawCookies)
            synchronized(lock) {
                stored
                    .filter { it.expiresAt > now }
                    .mapNotNull { it.toOkHttpCookie() }
                    .forEach { cookie ->
                        cookiesMap[cookieKey(cookie)] = cookie
                    }
            }
        }

        runCatching {
            val rawUser = prefs.getString(KEY_CACHED_USER, null)
            if (!rawUser.isNullOrBlank()) {
                val user = json.decodeFromString<IdlixUser>(rawUser)
                if (user.id.isNotBlank() || user.username.isNotBlank()) {
                    _currentUser.value = user
                }
            }
        }
    }

    private fun isIdlixHost(host: String): Boolean {
        val lower = host.lowercase(Locale.ROOT)
        return lower == "idlixku.com" || lower.endsWith(".idlixku.com") || lower.contains("idlix")
    }

    private fun cookieKey(cookie: Cookie): String = "${cookie.domain}|${cookie.path}|${cookie.name}"

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (!isIdlixHost(url.host)) return
        val now = System.currentTimeMillis()
        synchronized(lock) {
            for (rawCookie in cookies) {
                val normalized = normalizeForIdlix(rawCookie, url)
                val key = cookieKey(normalized)
                if (normalized.expiresAt <= now) {
                    cookiesMap.remove(key)
                } else {
                    cookiesMap[key] = normalized
                    if (normalized.name == "did" && normalized.value.isNotBlank()) {
                        cachedDeviceId = normalized.value
                        runCatching {
                            prefs.edit().putString(KEY_DEVICE_ID, normalized.value).apply()
                        }
                    }
                }
            }
            persistCookiesLocked()
        }
    }

    private fun normalizeForIdlix(cookie: Cookie, url: HttpUrl): Cookie {
        val domain = if (cookie.domain.endsWith(".idlixku.com") || cookie.domain == "idlixku.com") {
            "idlixku.com"
        } else {
            cookie.domain
        }
        if (domain == cookie.domain && !cookie.hostOnly) return cookie
        return runCatching {
            val builder = Cookie.Builder()
                .name(cookie.name)
                .value(cookie.value)
                .expiresAt(cookie.expiresAt)
                .path(cookie.path)
            if (domain == "idlixku.com") {
                builder.domain("idlixku.com")
            } else if (cookie.hostOnly) {
                builder.hostOnlyDomain(url.host)
            } else {
                builder.domain(domain)
            }
            if (cookie.secure) builder.secure()
            if (cookie.httpOnly) builder.httpOnly()
            builder.build()
        }.getOrDefault(cookie)
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        if (!isIdlixHost(url.host)) return emptyList()
        val now = System.currentTimeMillis()
        synchronized(lock) {
            val valid = ArrayList<Cookie>()
            val iterator = cookiesMap.entries.iterator()
            var removedExpired = false
            while (iterator.hasNext()) {
                val cookie = iterator.next().value
                if (cookie.expiresAt <= now) {
                    iterator.remove()
                    removedExpired = true
                } else if (cookie.matches(url)) {
                    valid.add(cookie)
                }
            }
            if (removedExpired) {
                persistCookiesLocked()
            }
            return valid
        }
    }

    fun getCookiesForUrl(url: HttpUrl): List<Cookie> = loadForRequest(url)

    fun cookieHeaderFor(url: HttpUrl): String {
        return loadForRequest(url)
            .sortedBy { it.name }
            .joinToString("; ") { "${it.name}=${it.value}" }
    }

    fun hasAuthCookies(url: HttpUrl): Boolean {
        return loadForRequest(url).any { cookie ->
            !PRESERVED_COOKIE_NAMES.contains(cookie.name.lowercase(Locale.ROOT))
        }
    }

    fun isLoggedIn(): Boolean = _currentUser.value != null

    fun setCachedUser(user: IdlixUser) {
        _currentUser.value = user
        runCatching {
            prefs.edit().putString(KEY_CACHED_USER, json.encodeToString(user)).apply()
        }
    }

    fun clearAuthSession() {
        synchronized(lock) {
            val iterator = cookiesMap.entries.iterator()
            while (iterator.hasNext()) {
                val name = iterator.next().value.name.lowercase(Locale.ROOT)
                if (!PRESERVED_COOKIE_NAMES.contains(name)) {
                    iterator.remove()
                }
            }
            persistCookiesLocked()
        }
        _currentUser.value = null
        runCatching {
            prefs.edit().remove(KEY_CACHED_USER).apply()
        }
    }

    fun getOrCreateDeviceId(): String {
        cachedDeviceId?.takeIf { it.isNotBlank() }?.let { return it }
        val saved = prefs.getString(KEY_DEVICE_ID, null)?.trim()
        if (!saved.isNullOrBlank()) {
            cachedDeviceId = saved
            return saved
        }
        val generated = UUID.randomUUID().toString().replace("-", "")
        cachedDeviceId = generated
        runCatching {
            prefs.edit().putString(KEY_DEVICE_ID, generated).apply()
        }
        return generated
    }

    fun getOrCreateRefreshRecovery(): String {
        cachedRefreshRecovery?.takeIf { it.isNotBlank() }?.let { return it }
        val saved = prefs.getString(KEY_REFRESH_RECOVERY, null)?.trim()
        if (!saved.isNullOrBlank() && saved.length >= 32) {
            cachedRefreshRecovery = saved
            return saved
        }
        val generated = (UUID.randomUUID().toString() + UUID.randomUUID().toString())
            .replace("-", "")
            .take(64)
        cachedRefreshRecovery = generated
        runCatching {
            prefs.edit().putString(KEY_REFRESH_RECOVERY, generated).apply()
        }
        return generated
    }

    fun ensureDeviceCookie(url: HttpUrl) {
        if (!isIdlixHost(url.host)) return
        synchronized(lock) {
            val exists = cookiesMap.values.any {
                it.name == "did" && it.matches(url) && it.expiresAt > System.currentTimeMillis()
            }
            if (!exists) {
                val did = getOrCreateDeviceId()
                putDeviceCookieLocked(url, did)
            }
        }
    }

    fun saveDeviceId(url: HttpUrl, value: String) {
        val trimmed = value.trim()
        if (trimmed.isBlank()) return
        cachedDeviceId = trimmed
        runCatching {
            prefs.edit().putString(KEY_DEVICE_ID, trimmed).apply()
        }
        if (!isIdlixHost(url.host)) return
        synchronized(lock) {
            putDeviceCookieLocked(url, trimmed)
        }
    }

    private fun putDeviceCookieLocked(url: HttpUrl, did: String) {
        val domain = if (url.host.endsWith(".idlixku.com") || url.host == "idlixku.com") {
            "idlixku.com"
        } else {
            url.host
        }
        val cookie = Cookie.Builder()
            .name("did")
            .value(did)
            .expiresAt(System.currentTimeMillis() + ONE_YEAR_MS)
            .domain(domain)
            .path("/")
            .apply { if (url.isHttps) secure() }
            .build()
        cookiesMap[cookieKey(cookie)] = cookie
        persistCookiesLocked()
    }

    private fun persistCookiesLocked() {
        runCatching {
            val serialized = json.encodeToString(cookiesMap.values.map { StoredCookie.from(it) })
            prefs.edit().putString(KEY_COOKIES, serialized).apply()
        }
    }

    companion object {
        private const val PREFS_NAME = "idlix_auth"
        private const val KEY_COOKIES = "cookies"
        private const val KEY_CACHED_USER = "cached_user_json"
        private const val KEY_DEVICE_ID = "device_id"
        private const val KEY_REFRESH_RECOVERY = "refresh_recovery"
        private const val ONE_YEAR_MS = 365L * 24L * 60L * 60L * 1000L

        private val PRESERVED_COOKIE_NAMES = setOf("cf_clearance", "__cf_bm", "did")

        @Volatile
        private var INSTANCE: AuthCookieJar? = null

        fun getInstance(context: Context): AuthCookieJar {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: AuthCookieJar(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
