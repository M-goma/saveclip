package com.mgoma.saveclip.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BatchLinksTest {
    @Test fun extractsEveryLinkInOrderWithoutDuplicates() {
        val text = """
            https://youtu.be/a
            شاهد https://www.facebook.com/watch/?v=1,
            https://youtu.be/a
            (https://www.linkedin.com/posts/x_1).
        """.trimIndent()
        assertEquals(
            listOf("https://youtu.be/a", "https://www.facebook.com/watch/?v=1", "https://www.linkedin.com/posts/x_1"),
            LinkUtils.extractUrls(text)
        )
    }

    @Test fun emptyOrNoLinksGivesEmptyList() {
        assertTrue(LinkUtils.extractUrls(null).isEmpty())
        assertTrue(LinkUtils.extractUrls("  \n ").isEmpty())
        assertTrue(LinkUtils.extractUrls("no links here").isEmpty())
    }
}

class AppUpdaterTest {
    @Test fun comparesVersionsNumerically() {
        assertTrue(AppUpdater.isNewer("v1.1.1", "1.1.0"))
        assertTrue(AppUpdater.isNewer("1.2.0", "1.1.9"))
        assertTrue(AppUpdater.isNewer("v1.10.0", "1.9.0")) // not string comparison
        assertTrue(AppUpdater.isNewer("2.0", "1.9.9"))
        assertFalse(AppUpdater.isNewer("v1.1.0", "1.1.0"))
        assertFalse(AppUpdater.isNewer("1.1", "1.1.0"))
        assertFalse(AppUpdater.isNewer("v1.0.9", "1.1.0"))
        assertFalse(AppUpdater.isNewer("garbage", "1.1.0"))
    }

    private val release = """
        {"tag_name":"v1.2.0","assets":[
          {"name":"SaveClip-1.2.0-armv7.apk","size":111,"browser_download_url":"https://x/armv7.apk"},
          {"name":"SaveClip-1.2.0-arm64.apk","size":222,"browser_download_url":"https://x/arm64.apk"},
          {"name":"notes.txt","size":1,"browser_download_url":"https://x/notes.txt"}
        ]}
    """.trimIndent()

    @Test fun picksTheApkThatMatchesTheCpu() {
        val a = AppUpdater.parseRelease(release, listOf("arm64-v8a", "armeabi-v7a", "armeabi"))!!
        assertEquals("v1.2.0", a.version)
        assertEquals("https://x/arm64.apk", a.url)
        assertEquals(222L, a.sizeBytes)
        val b = AppUpdater.parseRelease(release, listOf("armeabi-v7a", "armeabi"))!!
        assertEquals("https://x/armv7.apk", b.url)
    }

    @Test fun fallsBackToNextSupportedAbi() {
        val onlyArm64 = """{"tag_name":"v1.2.0","assets":[{"name":"SaveClip-arm64.apk","size":5,"browser_download_url":"https://x/a.apk"}]}"""
        assertEquals("https://x/a.apk", AppUpdater.parseRelease(onlyArm64, listOf("x86_64", "arm64-v8a"))!!.url)
    }

    @Test fun badOrEmptyReleasesGiveNull() {
        assertNull(AppUpdater.parseRelease("not json", listOf("arm64-v8a")))
        assertNull(AppUpdater.parseRelease("""{"tag_name":"v2","assets":[]}""", listOf("arm64-v8a")))
        assertNull(AppUpdater.parseRelease("""{"tag_name":"v2","assets":[{"name":"x.zip","size":1,"browser_download_url":"u"}]}""", listOf("arm64-v8a")))
        assertNull(AppUpdater.parseRelease(release, listOf("x86_64")))
    }
}

class DeveloperInfoTest {
    @Test fun whatsappLinkUsesInternationalEgyptFormat() {
        assertEquals("201284133000", DeveloperInfo.whatsappDigits())
        assertEquals("https://wa.me/201284133000", DeveloperInfo.whatsappUrl())
    }

    @Test fun dialUriUsesLocalNumber() {
        assertEquals("tel:01284133000", DeveloperInfo.dialUri())
    }
}

class ErrorMapperLoginTest {
    @Test fun http401IsTreatedAsLoginRequired() {
        assertEquals(ErrorKind.PRIVATE, ErrorMapper.classify("ERROR: [Instagram] x: Unable to download webpage: HTTP Error 401: Unauthorized"))
    }

    @Test fun emptyMediaResponseIsTreatedAsLoginRequired() {
        assertEquals(ErrorKind.PRIVATE, ErrorMapper.classify("ERROR: [Instagram] x: Instagram sent an empty media response."))
    }

    @Test fun plainWebpageFailureStaysNetwork() {
        assertEquals(ErrorKind.NETWORK, ErrorMapper.classify("ERROR: [Instagram] x: Unable to download webpage: <urlopen error timed out>"))
    }
}
