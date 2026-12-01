package com.cyberos.app.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Stores the read-only feed token encrypted with an Android Keystore key. The token never leaves the device. */
class RadarSecret(context: Context) {
    private val prefs = context.getSharedPreferences("cyberos_radar", Context.MODE_PRIVATE)

    fun hasToken(): Boolean = prefs.contains("tok")

    fun save(token: String) {
        val t = token.trim()
        if (t.isEmpty()) return
        val c = Cipher.getInstance(TRANSFORM)
        c.init(Cipher.ENCRYPT_MODE, key())
        val enc = c.doFinal(t.toByteArray(Charsets.UTF_8))
        prefs.edit()
            .putString("tok", Base64.encodeToString(enc, Base64.NO_WRAP))
            .putString("iv", Base64.encodeToString(c.iv, Base64.NO_WRAP))
            .apply()
    }

    fun clear() {
        prefs.edit().remove("tok").remove("iv").apply()
    }

    fun read(): String? {
        val tok = prefs.getString("tok", null) ?: return null
        val iv = prefs.getString("iv", null) ?: return null
        return try {
            val c = Cipher.getInstance(TRANSFORM)
            c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
            String(c.doFinal(Base64.decode(tok, Base64.NO_WRAP)), Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        g.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return g.generateKey()
    }

    companion object {
        private const val ALIAS = "cyberos_radar_token"
        private const val TRANSFORM = "AES/GCM/NoPadding"
    }
}

sealed class RadarLoad {
    data class Ok(val feed: RadarFeed, val fromCache: Boolean, val fetchedAtMs: Long) : RadarLoad()
    data class Error(val message: String, val cached: RadarFeed?) : RadarLoad()
}

/** Downloads board.json from the private repo (ETag aware) and caches it in filesDir for offline use. */
class RadarRepository(context: Context) {
    private val cacheFile = File(context.filesDir, "radar_board.json")
    private val prefs = context.getSharedPreferences("cyberos_radar", Context.MODE_PRIVATE)
    private val secret = RadarSecret(context)
    private val http = OkHttpClient()

    fun hasToken(): Boolean = secret.hasToken()
    fun saveToken(t: String) = secret.save(t)
    fun clearToken() { secret.clear(); prefs.edit().remove("etag").apply() }

    fun cached(): RadarFeed? = try {
        if (cacheFile.exists()) RadarParser.parse(cacheFile.readText()) else null
    } catch (_: Exception) {
        null
    }

    suspend fun refresh(): RadarLoad = withContext(Dispatchers.IO) {
        val token = secret.read()
        val old = cached()
        if (token == null) return@withContext RadarLoad.Error("no token", old)
        try {
            val b = Request.Builder()
                .url(FEED_URL)
                .header("Authorization", "token $token")
                .header("Accept", "application/vnd.github.raw")
                .header("User-Agent", "cyberos-radar")
            val etag = prefs.getString("etag", null)
            if (etag != null && old != null) b.header("If-None-Match", etag)
            http.newCall(b.build()).execute().use { r ->
                when {
                    r.code == 304 && old != null ->
                        RadarLoad.Ok(old, true, System.currentTimeMillis())
                    r.isSuccessful -> {
                        val text = r.body?.string().orEmpty()
                        val feed = RadarParser.parse(text)
                        cacheFile.writeText(text)
                        prefs.edit().putString("etag", r.header("ETag")).apply()
                        RadarLoad.Ok(feed, false, System.currentTimeMillis())
                    }
                    r.code == 401 || r.code == 403 || r.code == 404 ->
                        RadarLoad.Error("HTTP ${r.code}: check the token and repo access", old)
                    else -> RadarLoad.Error("HTTP ${r.code}", old)
                }
            }
        } catch (e: Exception) {
            RadarLoad.Error(e.message ?: "network error", old)
        }
    }

    companion object {
        const val FEED_URL = "https://api.github.com/repos/Tawffik/radar-data/contents/board.json"
    }
}
