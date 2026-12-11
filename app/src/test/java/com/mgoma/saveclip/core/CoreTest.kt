package com.mgoma.saveclip.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkUtilsTest {
    @Test fun extractsUrlFromShareText() {
        val text = "شاهد هذا الفيديو الرائع https://youtu.be/dQw4w9WgXcQ?si=abc شكرا"
        assertEquals("https://youtu.be/dQw4w9WgXcQ?si=abc", LinkUtils.extractUrl(text))
    }

    @Test fun trimsTrailingPunctuation() {
        assertEquals("https://fb.watch/abc123/", LinkUtils.extractUrl("(https://fb.watch/abc123/)."))
    }

    @Test fun noUrlGivesNull() {
        assertNull(LinkUtils.extractUrl("hello world"))
        assertNull(LinkUtils.extractUrl(null))
        assertNull(LinkUtils.extractUrl("   "))
    }

    @Test fun detectsPlatforms() {
        assertEquals(Platform.YOUTUBE, LinkUtils.platformOf("https://www.youtube.com/watch?v=x"))
        assertEquals(Platform.YOUTUBE, LinkUtils.platformOf("https://m.youtube.com/shorts/x"))
        assertEquals(Platform.YOUTUBE, LinkUtils.platformOf("https://youtu.be/x"))
        assertEquals(Platform.FACEBOOK, LinkUtils.platformOf("https://www.facebook.com/watch/?v=1"))
        assertEquals(Platform.FACEBOOK, LinkUtils.platformOf("https://fb.watch/abc/"))
        assertEquals(Platform.LINKEDIN, LinkUtils.platformOf("https://www.linkedin.com/posts/someone_activity-1"))
        assertEquals(Platform.LINKEDIN, LinkUtils.platformOf("https://lnkd.in/abc"))
        assertEquals(Platform.INSTAGRAM, LinkUtils.platformOf("https://www.instagram.com/reel/x/"))
        assertEquals(Platform.TIKTOK, LinkUtils.platformOf("https://vm.tiktok.com/x/"))
        assertEquals(Platform.X, LinkUtils.platformOf("https://x.com/user/status/1"))
        assertEquals(Platform.X, LinkUtils.platformOf("https://twitter.com/user/status/1"))
    }

    @Test fun lookalikeDomainsAreNotMatched() {
        assertEquals(Platform.OTHER, LinkUtils.platformOf("https://notyoutube.com/watch"))
        assertEquals(Platform.OTHER, LinkUtils.platformOf("https://evil-facebook.com/x"))
        assertEquals(Platform.OTHER, LinkUtils.platformOf("https://example.com/youtube.com"))
        assertEquals(Platform.OTHER, LinkUtils.platformOf("https://youtube.com.evil.io/x"))
    }
}

class QualityTest {
    @Test fun snapsOddHeightsToTiers() {
        assertEquals(1080, Quality.tierOf(1080))
        assertEquals(1080, Quality.tierOf(1088))
        assertEquals(720, Quality.tierOf(720))
        assertEquals(360, Quality.tierOf(362))
        assertEquals(144, Quality.tierOf(144))
        assertEquals(100, Quality.tierOf(100)) // below the lowest tier: keep as is
    }

    @Test fun buildsOptionsBestFirstAudioLast() {
        val ids = Quality.buildOptions(listOf(360, 1080, 720, 1080, 1088)).map { it.id }
        assertEquals(listOf("best", "h1080", "h720", "h360", "audio"), ids)
    }

    @Test fun noHeightsStillOffersBestAndAudio() {
        assertEquals(listOf("best", "audio"), Quality.buildOptions(emptyList()).map { it.id })
        assertEquals(listOf("best", "audio"), Quality.buildOptions(listOf(0, -1)).map { it.id })
    }

    @Test fun idRoundTrips() {
        listOf(QualityOption.BEST, QualityOption.AUDIO, QualityOption.height(720)).forEach {
            assertEquals(it, QualityOption.fromId(it.id))
        }
        assertEquals(QualityOption.BEST, QualityOption.fromId("garbage"))
        assertEquals(QualityOption.BEST, QualityOption.fromId("hxyz"))
    }

    @Test fun audioArgsExtractMp3() {
        val a = Quality.args(QualityOption.AUDIO)
        assertTrue("-x" in a)
        assertEquals("mp3", a[a.indexOf("--audio-format") + 1])
    }

    @Test fun videoArgsRespectHeightAndMergeToMp4() {
        val a = Quality.args(QualityOption.height(720))
        val selector = a[a.indexOf("-f") + 1]
        assertTrue(selector.contains("height<=720"))
        assertEquals("mp4", a[a.indexOf("--merge-output-format") + 1])
        assertFalse(Quality.args(QualityOption.BEST)[1].contains("height<="))
    }
}

class ErrorMapperTest {
    @Test fun classifiesCommonFailures() {
        assertEquals(ErrorKind.BLOCKED, ErrorMapper.classify("ERROR: Sign in to confirm you’re not a bot"))
        assertEquals(ErrorKind.BLOCKED, ErrorMapper.classify("HTTP Error 429: Too Many Requests"))
        assertEquals(ErrorKind.PRIVATE, ErrorMapper.classify("ERROR: This video is private. Sign in if you've been granted access"))
        assertEquals(ErrorKind.PRIVATE, ErrorMapper.classify("ERROR: [facebook] Cannot parse data; you need to log in"))
        assertEquals(ErrorKind.UNSUPPORTED, ErrorMapper.classify("ERROR: Unsupported URL: https://example.com/"))
        assertEquals(ErrorKind.NETWORK, ErrorMapper.classify("ERROR: Unable to download webpage: <urlopen error [Errno -2] Name or service not known>"))
        assertEquals(ErrorKind.UNKNOWN, ErrorMapper.classify("something strange"))
        assertEquals(ErrorKind.UNKNOWN, ErrorMapper.classify(null))
    }

    @Test fun extractsFirstErrorLine() {
        val raw = "WARNING: x\nERROR: Unsupported URL: https://a.b\nmore"
        assertEquals("Unsupported URL: https://a.b", ErrorMapper.firstError(raw))
        assertEquals("", ErrorMapper.firstError(null))
        assertEquals(200, ErrorMapper.firstError("ERROR: " + "x".repeat(500)).length)
    }
}

class ModelsTest {
    @Test fun historyRoundTrip() {
        val items = listOf(
            DownloadItem("1", "https://youtu.be/x", "عنوان \"مقتبس\"", "https://t/x.jpg", Platform.YOUTUBE, "h720",
                DownloadStatus.DONE, fileUri = "content://media/1", createdAt = 5L),
            DownloadItem("2", "https://fb.watch/y", "t", null, Platform.FACEBOOK, "audio", DownloadStatus.FAILED, error = "boom")
        )
        val back = DownloadItem.listFromJson(DownloadItem.listToJson(items))
        assertEquals(2, back.size)
        assertEquals("عنوان \"مقتبس\"", back[0].title)
        assertEquals(DownloadStatus.DONE, back[0].status)
        assertEquals("content://media/1", back[0].fileUri)
        assertNull(back[1].thumbnail)
        assertEquals("boom", back[1].error)
        assertEquals(Platform.FACEBOOK, back[1].platform)
    }

    @Test fun corruptHistoryGivesEmptyList() {
        assertTrue(DownloadItem.listFromJson("not json").isEmpty())
    }
}
