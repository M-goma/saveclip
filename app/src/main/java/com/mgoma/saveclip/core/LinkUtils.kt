package com.mgoma.saveclip.core

enum class Platform(val label: String) {
    YOUTUBE("YouTube"),
    FACEBOOK("Facebook"),
    LINKEDIN("LinkedIn"),
    INSTAGRAM("Instagram"),
    TIKTOK("TikTok"),
    X("X"),
    OTHER("")
}

object LinkUtils {
    private val urlRegex = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)
    private val hostRegex = Regex("""^https?://(?:[^/@]*@)?([^/:?#]+)""", RegexOption.IGNORE_CASE)

    /** Finds the first http(s) link inside shared/pasted text. */
    fun extractUrl(text: String?): String? {
        if (text.isNullOrBlank()) return null
        val found = urlRegex.find(text)?.value ?: return null
        return found.trimEnd('.', ',', ')', ']', '!', '?', ';', '،')
    }

    fun hostOf(url: String): String? =
        hostRegex.find(url.trim())?.groupValues?.get(1)?.lowercase()?.removePrefix("www.")

    private fun hostIs(host: String, domain: String) = host == domain || host.endsWith(".$domain")

    fun platformOf(url: String): Platform {
        val host = hostOf(url) ?: return Platform.OTHER
        return when {
            hostIs(host, "youtube.com") || host == "youtu.be" || hostIs(host, "youtube-nocookie.com") -> Platform.YOUTUBE
            hostIs(host, "facebook.com") || hostIs(host, "fb.com") || host == "fb.watch" -> Platform.FACEBOOK
            hostIs(host, "linkedin.com") || host == "lnkd.in" -> Platform.LINKEDIN
            hostIs(host, "instagram.com") -> Platform.INSTAGRAM
            hostIs(host, "tiktok.com") -> Platform.TIKTOK
            hostIs(host, "x.com") || hostIs(host, "twitter.com") -> Platform.X
            else -> Platform.OTHER
        }
    }
}
