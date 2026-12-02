package com.esrrhs.spp.client.util

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Resources
import android.util.Log
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import java.io.File
import java.util.Locale
import java.util.WeakHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * User-loaded external JSON language pack module.
 *
 * The application ships with built-in English strings only; users can optionally
 * import a JSON file mapping string resource keys (e.g. `"app_name"`) to translated
 * text in either of two formats:
 * 1. Metadata wrapper: `{"name": "My Pack", "strings": {"app_name": "..."}}`
 * 2. Flat object: `{"app_name": "..."}`
 */
object LanguagePack {

    private const val TAG = "LanguagePack"
    private const val FILE_NAME = "language_pack.json"

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
    }

    @Serializable
    data class ParsedLanguagePack(
        val name: String,
        val strings: Map<String, String>,
    )

    private val versionCounter = AtomicInteger(0)

    @Volatile
    private var loadedPack: ParsedLanguagePack? = null

    @Volatile
    private var loadAttempted = false

    private val wrapperLock = Any()
    private val resourceWrappers = WeakHashMap<Resources, Pair<Int, LanguagePackResources>>()

    /**
     * Parses raw JSON into a [ParsedLanguagePack].
     *
     * @throws IllegalArgumentException if the input is not a valid JSON object or has no valid string entries.
     */
    fun parseJson(rawJson: String, fallbackName: String = "Custom"): ParsedLanguagePack {
        val root = try {
            json.parseToJsonElement(rawJson).jsonObject
        } catch (e: Exception) {
            throw IllegalArgumentException("Invalid JSON object", e)
        }

        val stringsElement = root["strings"]
        val (packName, entriesObj) = if (stringsElement is JsonObject) {
            val rawName = (root["name"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim()
            val resolvedName = rawName?.takeIf { it.isNotEmpty() } ?: fallbackName.ifBlank { "Custom" }
            resolvedName to stringsElement
        } else {
            val resolvedName = fallbackName.ifBlank { "Custom" }
            resolvedName to root
        }

        val map = LinkedHashMap<String, String>()
        for ((key, value) in entriesObj) {
            val k = key.trim()
            if (k.isEmpty()) continue
            val primitive = value as? JsonPrimitive ?: continue
            if (!primitive.isString) continue
            map[k] = primitive.content
        }

        require(map.isNotEmpty()) { "Language pack contains no valid string entries" }
        return ParsedLanguagePack(name = packName, strings = map)
    }

    private fun packFile(context: Context): File? {
        // In Application.attachBaseContext(base), base.applicationContext is null because
        // the Application instance has not been attached yet; fall back to context directly.
        val dir = runCatching { (context.applicationContext ?: context).filesDir }.getOrNull()
            ?: return null
        return File(dir, FILE_NAME)
    }

    fun load(context: Context): ParsedLanguagePack? {
        if (loadAttempted) return loadedPack
        synchronized(this) {
            if (loadAttempted) return loadedPack
            val file = packFile(context) ?: return null
            val parsed = if (!file.exists()) {
                null
            } else {
                runCatching { parseJson(file.readText()) }
                    .onFailure { Log.e(TAG, "failed to load language pack", it) }
                    .getOrNull()
            }
            loadedPack = parsed
            loadAttempted = true
            return parsed
        }
    }

    fun import(context: Context, rawJson: String, fallbackName: String = "Custom"): ParsedLanguagePack {
        val parsed = parseJson(rawJson, fallbackName)
        synchronized(this) {
            val dir = (context.applicationContext ?: context).filesDir
            dir.mkdirs()
            val file = File(dir, FILE_NAME)
            file.writeText(json.encodeToString(parsed))
            loadedPack = parsed
            loadAttempted = true
            versionCounter.incrementAndGet()
        }
        return parsed
    }

    fun clear(context: Context) {
        synchronized(this) {
            packFile(context)?.delete()
            loadedPack = null
            loadAttempted = true
            versionCounter.incrementAndGet()
        }
    }

    fun wrapContext(base: Context): Context {
        val pack = load(base) ?: return base
        return LanguagePackContextWrapper(base, pack)
    }

    fun wrapResources(context: Context, base: Resources): Resources {
        if (base is LanguagePackResources) return base
        val pack = load(context) ?: return base
        val currentVersion = versionCounter.get()
        synchronized(wrapperLock) {
            val cached = resourceWrappers[base]
            if (cached != null && cached.first == currentVersion) {
                return cached.second
            }
            val wrapped = LanguagePackResources(base, pack.strings)
            resourceWrappers[base] = currentVersion to wrapped
            return wrapped
        }
    }

    private class LanguagePackContextWrapper(
        base: Context,
        private val pack: ParsedLanguagePack,
    ) : ContextWrapper(base) {
        private var cachedResources: Resources? = null
        private var cachedVersion: Int = -1

        override fun getResources(): Resources {
            val baseRes = super.getResources()
            val v = versionCounter.get()
            val existing = cachedResources
            if (existing != null && cachedVersion == v) return existing
            val wrapped = LanguagePackResources(baseRes, pack.strings)
            cachedResources = wrapped
            cachedVersion = v
            return wrapped
        }
    }

    @Suppress("DEPRECATION")
    class LanguagePackResources(
        private val base: Resources,
        private val overrides: Map<String, String>,
    ) : Resources(base.assets, base.displayMetrics, base.configuration) {

        private fun overrideFor(id: Int): String? {
            val key = runCatching { base.getResourceEntryName(id) }.getOrNull() ?: return null
            return overrides[key]
        }

        override fun getText(id: Int): CharSequence =
            overrideFor(id) ?: super.getText(id)

        override fun getText(id: Int, def: CharSequence?): CharSequence? =
            overrideFor(id) ?: super.getText(id, def)

        override fun getString(id: Int): String =
            overrideFor(id) ?: super.getString(id)

        override fun getString(id: Int, vararg formatArgs: Any): String {
            val template = overrideFor(id) ?: return super.getString(id, *formatArgs)
            val locale = if (configuration.locales.isEmpty) {
                Locale.getDefault()
            } else {
                configuration.locales[0]
            }
            return runCatching { String.format(locale, template, *formatArgs) }
                .getOrElse { super.getString(id, *formatArgs) }
        }
    }
}
