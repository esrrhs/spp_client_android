package com.esrrhs.spp.client.util

import android.content.Context
import android.util.Log
import java.io.File

/**
 * Storage and parser for user-imported routing rules (CIDR ranges and domain lists).
 *
 * Stored under `context.filesDir` so the client ships with zero built-in regional or
 * circumvention rulesets; users explicitly import their own rule files when needed.
 */
object CustomRouteStore {

    private const val TAG = "CustomRouteStore"
    private const val CIDRS_FILE = "custom_direct_cidrs.txt"
    private const val DOMAINS_FILE = "custom_direct_domains.txt"

    data class ParsedCidrs(
        val ipv4: List<String> = emptyList(),
        val ipv6: List<String> = emptyList(),
    ) {
        val isEmpty: Boolean get() = ipv4.isEmpty() && ipv6.isEmpty()
    }

    @Volatile
    private var cachedCidrs: ParsedCidrs? = null

    @Volatile
    private var cachedDomains: Set<String>? = null

    /**
     * Parses raw text into validated IPv4 and IPv6 CIDR lists.
     * Blank lines, `#` comments, and malformed entries are ignored.
     */
    fun parseCidrs(text: String): ParsedCidrs {
        val v4 = ArrayList<String>()
        val v6 = ArrayList<String>()
        text.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEach
            if (line.contains(':')) {
                if (IpRouteMatcher.isValidIpv6Cidr(line)) v6.add(line)
            } else {
                if (IpRouteMatcher.isValidIpv4Cidr(line)) v4.add(line)
            }
        }
        return ParsedCidrs(ipv4 = v4, ipv6 = v6)
    }

    fun loadCidrs(context: Context): ParsedCidrs {
        cachedCidrs?.let { return it }
        synchronized(this) {
            cachedCidrs?.let { return it }
            val file = File(context.applicationContext.filesDir, CIDRS_FILE)
            val parsed = if (!file.exists()) {
                ParsedCidrs()
            } else {
                runCatching { parseCidrs(file.readText()) }
                    .onFailure { Log.e(TAG, "failed to load custom CIDRs", it) }
                    .getOrDefault(ParsedCidrs())
            }
            cachedCidrs = parsed
            return parsed
        }
    }

    fun saveCidrs(context: Context, rawText: String): ParsedCidrs {
        val parsed = parseCidrs(rawText)
        synchronized(this) {
            val file = File(context.applicationContext.filesDir, CIDRS_FILE)
            if (parsed.isEmpty) {
                file.delete()
            } else {
                val combined = (parsed.ipv4 + parsed.ipv6).joinToString("\n")
                file.writeText(combined)
            }
            cachedCidrs = parsed
        }
        return parsed
    }

    fun clearCidrs(context: Context) {
        synchronized(this) {
            File(context.applicationContext.filesDir, CIDRS_FILE).delete()
            cachedCidrs = ParsedCidrs()
        }
    }

    fun loadDomains(context: Context): Set<String> {
        cachedDomains?.let { return it }
        synchronized(this) {
            cachedDomains?.let { return it }
            val file = File(context.applicationContext.filesDir, DOMAINS_FILE)
            val parsed = if (!file.exists()) {
                emptySet()
            } else {
                runCatching { DomainRuleMatcher.parse(file.readText()) }
                    .onFailure { Log.e(TAG, "failed to load custom domains", it) }
                    .getOrDefault(emptySet())
            }
            cachedDomains = parsed
            return parsed
        }
    }

    fun saveDomains(context: Context, rawText: String): Int {
        val parsed = DomainRuleMatcher.parse(rawText)
        synchronized(this) {
            val file = File(context.applicationContext.filesDir, DOMAINS_FILE)
            if (parsed.isEmpty()) {
                file.delete()
            } else {
                file.writeText(parsed.sorted().joinToString("\n"))
            }
            cachedDomains = parsed
        }
        return parsed.size
    }

    fun clearDomains(context: Context) {
        synchronized(this) {
            File(context.applicationContext.filesDir, DOMAINS_FILE).delete()
            cachedDomains = emptySet()
        }
    }
}
