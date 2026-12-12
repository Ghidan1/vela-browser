package com.ahmed.vela.browser

/**
 * Domain-based ad/tracker blocker.
 *
 * Matching is a HashSet lookup over the host and each of its parent
 * domains, so "ads.example.com" is blocked when "example.com" (or the
 * full host) is in the list. Lookups are O(labels) and safe to call
 * from WebView's background request thread: the set reference is
 * swapped atomically when a new list is loaded.
 */
class AdBlocker {

    @Volatile
    private var domains: Set<String> = emptySet()

    val size: Int get() = domains.size

    /** Replaces the active list. Input may contain comments/blank lines. */
    fun load(lines: Iterable<String>) {
        val parsed = HashSet<String>(lines.count().coerceAtLeast(16))
        for (line in lines) {
            val d = sanitize(line) ?: continue
            parsed.add(d)
        }
        domains = parsed
    }

    /** Merges additional domains into the active list. */
    fun merge(lines: Iterable<String>) {
        val merged = HashSet(domains)
        for (line in lines) {
            val d = sanitize(line) ?: continue
            merged.add(d)
        }
        domains = merged
    }

    fun isBlocked(host: String?): Boolean {
        if (host.isNullOrBlank()) return false
        val set = domains
        if (set.isEmpty()) return false
        var candidate = host.lowercase().trim().trimEnd('.')
        // Walk up: a.b.example.com -> b.example.com -> example.com
        while (true) {
            if (set.contains(candidate)) return true
            val dot = candidate.indexOf('.')
            if (dot < 0) return false
            candidate = candidate.substring(dot + 1)
            if (!candidate.contains('.')) {
                // Last label pair already checked as candidate above on
                // the next iteration only if it still has a dot; a bare
                // TLD is never a blocklist entry.
                return set.contains(candidate)
            }
        }
    }

    companion object {
        private val DOMAIN_PATTERN = Regex(
            "^([a-z0-9-]+\\.)+[a-z]{2,}$"
        )

        /** Returns a clean lowercase domain, or null for junk lines. */
        fun sanitize(raw: String): String? {
            var line = raw.trim().lowercase()
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("!")) return null
            line = line.removePrefix("*.").removePrefix("www.")
            line = line.substringBefore('/').substringBefore(':').trimEnd('.')
            if (line.isEmpty() || line.contains(' ') || line.contains('*')) return null
            return if (DOMAIN_PATTERN.matches(line)) line else null
        }

        /**
         * Extracts blockable domains from an EasyList/EasyPrivacy style
         * filter list. Only plain domain rules (||example.com^) are kept;
         * cosmetic, exception and path rules are ignored on purpose —
         * domain blocking is what shouldInterceptRequest can enforce
         * safely without breaking pages.
         */
        fun extractDomainsFromFilterList(text: String): List<String> {
            val result = ArrayList<String>()
            for (rawLine in text.lineSequence()) {
                val line = rawLine.trim()
                if (!line.startsWith("||")) continue
                if (line.startsWith("||*")) continue
                var rest = line.substring(2)
                // Cut at the first rule separator.
                val cut = rest.indexOfFirst { it == '^' || it == '$' || it == '/' || it == ':' }
                if (cut >= 0) rest = rest.substring(0, cut)
                val domain = sanitize(rest) ?: continue
                result.add(domain)
            }
            return result
        }
    }
}
