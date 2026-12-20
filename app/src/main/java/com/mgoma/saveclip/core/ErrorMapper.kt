package com.mgoma.saveclip.core

enum class ErrorKind { PRIVATE, UNSUPPORTED, NETWORK, BLOCKED, UNKNOWN }

object ErrorMapper {
    fun classify(message: String?): ErrorKind {
        val m = (message ?: "").lowercase()
        return when {
            "not a bot" in m || "429" in m || "too many requests" in m || "403" in m || "forbidden" in m -> ErrorKind.BLOCKED
            "login" in m || "log in" in m || "sign in" in m || "private" in m || "cookies" in m ||
                "members-only" in m || "http error 401" in m || "empty media response" in m || "age-restricted" in m || "confirm your age" in m -> ErrorKind.PRIVATE
            "unsupported url" in m || "no video formats" in m || "no video could be found" in m ||
                "there is no video" in m -> ErrorKind.UNSUPPORTED
            "unable to download webpage" in m || "timed out" in m || "network is unreachable" in m ||
                "name or service not known" in m || "temporary failure in name resolution" in m ||
                "connection reset" in m || "unknownhost" in m -> ErrorKind.NETWORK
            else -> ErrorKind.UNKNOWN
        }
    }

    /** The most useful single line out of yt-dlp's stderr dump. */
    fun firstError(message: String?): String {
        val lines = (message ?: "").lines().map { it.trim() }.filter { it.isNotEmpty() }
        val err = lines.firstOrNull { it.startsWith("ERROR", ignoreCase = true) } ?: lines.firstOrNull() ?: ""
        return err.removePrefix("ERROR:").trim().take(200)
    }
}
