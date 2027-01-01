package com.instaget.downloader.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Characterization tests for InstagramScraper's offline parsing. They pin down current
 * behaviour so dependency bumps / R8 changes can't silently break scraping.
 * Fixtures mirror the JSON shapes the scraper reads (GraphQL xdt_shortcode_media and the
 * media-info "items" API) with fake CDN URLs.
 */
class InstagramScraperTest {

    private val scraper = InstagramScraper()

    @Test
    fun extractShortcode_handlesReelPostAndUserPrefixedUrls() {
        assertEquals("ABC123", scraper.extractShortcode("https://www.instagram.com/reel/ABC123/?igsh=xyz"))
        assertEquals("Xy_z-9", scraper.extractShortcode("https://instagram.com/p/Xy_z-9/"))
        assertEquals("TVcode", scraper.extractShortcode("https://www.instagram.com/someuser/tv/TVcode/"))
        assertEquals("Q1w2", scraper.extractShortcode("https://www.instagram.com/someuser/p/Q1w2/"))
        assertEquals("ABC123", scraper.extractShortcode("https://www.instagram.com/reels/ABC123/"))
    }

    @Test
    fun extractShortcode_doesNotTreatShareTokensAsShortcodes() {
        assertNull(scraper.extractShortcode("https://www.instagram.com/share/reel/BAtoken123/"))
        assertNull(scraper.extractShortcode("https://www.instagram.com/share/p/BAtoken123/"))
        assertNull(scraper.extractShortcode("https://www.instagram.com/share/BAtoken123/"))
    }

    @Test
    fun extractShortcode_convertsStoryMediaIdToShortcode() {
        assertEquals("BA", scraper.extractShortcode("https://www.instagram.com/stories/someuser/64/"))
        assertEquals("BA", scraper.mediaIdToShortcode("64"))
        assertEquals("B", scraper.mediaIdToShortcode("1"))
    }

    @Test
    fun extractShortcode_returnsNullForNonPostUrls() {
        assertNull(scraper.extractShortcode("https://www.instagram.com/someuser/"))
        assertNull(scraper.extractShortcode("https://example.com/p/ABC/"))
    }

    @Test
    fun parseResponse_xdtVideo() {
        val json = """
            {"data":{"xdt_shortcode_media":{
              "__typename":"XDTGraphVideo","is_video":true,
              "video_url":"https://scontent.cdninstagram.com/v/t50/video.mp4?a=1",
              "display_url":"https://scontent.cdninstagram.com/v/t51/thumb.jpg",
              "owner":{"username":"alice"},
              "edge_media_to_caption":{"edges":[{"node":{"text":"hello world"}}]}
            }}}
        """.trimIndent()
        val info = scraper.parseResponse(json)!!
        assertEquals("video", info.mediaType)
        assertEquals("https://scontent.cdninstagram.com/v/t50/video.mp4?a=1", info.videoUrl)
        assertEquals("https://scontent.cdninstagram.com/v/t51/thumb.jpg", info.imageUrl)
        assertEquals("https://scontent.cdninstagram.com/v/t51/thumb.jpg", info.thumbnailUrl)
        assertEquals("alice", info.username)
        assertEquals("hello world", info.caption)
        assertTrue(info.carouselItems.isEmpty())
    }

    @Test
    fun parseResponse_xdtImageFallsBackToThumbnailSrc() {
        val json = """
            {"data":{"xdt_shortcode_media":{
              "__typename":"XDTGraphImage",
              "thumbnail_src":"https://scontent.cdninstagram.com/v/t51/img.jpg",
              "owner":{"username":"bob"}
            }}}
        """.trimIndent()
        val info = scraper.parseResponse(json)!!
        assertEquals("image", info.mediaType)
        assertNull(info.videoUrl)
        assertEquals("https://scontent.cdninstagram.com/v/t51/img.jpg", info.imageUrl)
        assertEquals("", info.caption)
    }

    @Test
    fun parseResponse_xdtSidecarCarousel() {
        val json = """
            {"data":{"xdt_shortcode_media":{
              "__typename":"XDTGraphSidecar",
              "display_url":"https://scontent.cdninstagram.com/v/t51/cover.jpg",
              "owner":{"username":"carol"},
              "edge_sidecar_to_children":{"edges":[
                {"node":{"display_url":"https://scontent.cdninstagram.com/v/t51/1.jpg"}},
                {"node":{"is_video":true,"video_url":"https://scontent.cdninstagram.com/v/t50/2.mp4",
                         "display_url":"https://scontent.cdninstagram.com/v/t51/2.jpg"}}
              ]}
            }}}
        """.trimIndent()
        val info = scraper.parseResponse(json)!!
        assertEquals("carousel", info.mediaType)
        assertEquals(2, info.carouselItems.size)
        assertEquals(CarouselItem("image", null, "https://scontent.cdninstagram.com/v/t51/1.jpg"), info.carouselItems[0])
        assertEquals(
            CarouselItem("video", "https://scontent.cdninstagram.com/v/t50/2.mp4", "https://scontent.cdninstagram.com/v/t51/2.jpg"),
            info.carouselItems[1]
        )
    }

    @Test
    fun parseResponse_webInfoCarouselItems() {
        val json = """
            {"data":{"xdt_api__v1__media__shortcode__web_info":{"items":[{
              "media_type":8,"user":{"username":"dave"},"caption":{"text":"cap"},
              "carousel_media":[
                {"media_type":1,"image_versions2":{"candidates":[{"url":"https://scontent.cdninstagram.com/v/a.jpg"}]}},
                {"media_type":2,"video_versions":[{"url":"https://scontent.cdninstagram.com/v/b.mp4"}],
                 "image_versions2":{"candidates":[{"url":"https://scontent.cdninstagram.com/v/b.jpg"}]}}
              ]
            }]}}}
        """.trimIndent()
        val info = scraper.parseResponse(json)!!
        assertEquals("carousel", info.mediaType)
        assertEquals("dave", info.username)
        assertEquals("cap", info.caption)
        assertEquals("image", info.carouselItems[0].mediaType)
        assertEquals("video", info.carouselItems[1].mediaType)
        assertEquals("https://scontent.cdninstagram.com/v/b.mp4", info.carouselItems[1].videoUrl)
    }

    @Test
    fun parseItem_videoUrlOverridesImageMediaType() {
        val item = JSONObject(
            """{"media_type":1,"video_versions":[{"url":"https://scontent.cdninstagram.com/v/s.mp4"}],
                "image_versions2":{"candidates":[{"url":"https://scontent.cdninstagram.com/v/s.jpg"}]}}"""
        )
        val info = scraper.parseItem(item)
        assertEquals("video", info.mediaType)
        assertEquals("https://scontent.cdninstagram.com/v/s.mp4", info.videoUrl)
        assertEquals("https://scontent.cdninstagram.com/v/s.jpg", info.imageUrl)
    }

    @Test
    fun parseResponse_returnsNullForUnknownOrBrokenPayloads() {
        assertNull(scraper.parseResponse("""{"data":{}}"""))
        assertNull(scraper.parseResponse("""{"status":"fail"}"""))
        assertNull(scraper.parseResponse("<html>login</html>"))
        assertNull(scraper.parseResponse("""{"data":{"xdt_api__v1__media__shortcode__web_info":{"items":[]}}}"""))
    }

    @Test
    fun flattenStoryResult_keepsOnlyFirstCarouselFrame() {
        val carousel = MediaInfo(
            shortcode = "", username = "u", caption = "", mediaType = "carousel",
            videoUrl = null, imageUrl = "cover", thumbnailUrl = "cover",
            carouselItems = listOf(CarouselItem("video", "v1.mp4", "v1.jpg"), CarouselItem("image", null, "i2.jpg"))
        )
        val single = scraper.flattenStoryResult(carousel)
        assertEquals("video", single.mediaType)
        assertEquals("v1.mp4", single.videoUrl)
        assertEquals("v1.jpg", single.imageUrl)
        assertEquals("v1.jpg", single.thumbnailUrl)
        assertTrue(single.carouselItems.isEmpty())

        val image = carousel.copy(mediaType = "image", carouselItems = emptyList())
        assertEquals(image, scraper.flattenStoryResult(image))
    }

    // ---- Post page (embedded JSON) -------------------------------------------------

    private fun postPage(mediaJson: String) = """
        <html><head><script type="application/json" data-sjs>{"require":[["x",null,null,[{"__bbox":{"other":"CODE1"}}]]]}</script>
        <script type="application/json" data-content-len="10" data-sjs>
        {"require":[["ScheduledServerJS","handle",null,[{"__bbox":{"require":[["RelayPrefetchedStreamCache","next",[],
        ["q",{"__bbox":{"result":{"data":{"xig_polaris_media":{"if_not_gated_logged_out":$mediaJson}}}}}]]]}}]]]}
        </script></head><body></body></html>
    """.trimIndent()

    @Test
    fun parsePostPage_video() {
        val html = postPage("""
            {"code":"CODE1","pk":"1","media_type":2,"user":{"username":"creator"},
             "caption":{"text":"hello"},
             "image_versions2":{"candidates":[{"url":"https://cdn.example/thumb.jpg"}]},
             "video_versions":[{"type":101,"url":"https://cdn.example/video.mp4?a=1&b=2"}]}
        """)
        val info = scraper.parsePostPage(html, "CODE1")!!
        assertEquals("video", info.mediaType)
        assertEquals("https://cdn.example/video.mp4?a=1&b=2", info.videoUrl)
        assertEquals("https://cdn.example/thumb.jpg", info.thumbnailUrl)
        assertEquals("creator", info.username)
        assertEquals("hello", info.caption)
    }

    @Test
    fun parsePostPage_carouselIgnoresChildCodes() {
        val html = postPage("""
            {"code":"CODE1","media_type":8,"user":{"username":"creator"},"caption":null,
             "image_versions2":{"candidates":[{"url":"https://cdn.example/cover.jpg"}]},
             "carousel_media":[
               {"code":"CHILD1","media_type":1,"image_versions2":{"candidates":[{"url":"https://cdn.example/1.jpg"}]}},
               {"code":"CHILD2","media_type":2,"image_versions2":{"candidates":[{"url":"https://cdn.example/2.jpg"}]},
                "video_versions":[{"url":"https://cdn.example/2.mp4"}]}]}
        """)
        val info = scraper.parsePostPage(html, "CODE1")!!
        assertEquals("carousel", info.mediaType)
        assertEquals(2, info.carouselItems.size)
        assertEquals("https://cdn.example/1.jpg", info.carouselItems[0].imageUrl)
        assertEquals("video", info.carouselItems[1].mediaType)
        assertEquals("https://cdn.example/2.mp4", info.carouselItems[1].videoUrl)
    }

    @Test
    fun parsePostPage_returnsNullWhenMediaNotEmbedded() {
        // Login-wall / shell page: shortcode appears but no media object
        val html = """<script type="application/json">{"a":{"shortcode":"CODE1"}}</script>"""
        assertNull(scraper.parsePostPage(html, "CODE1"))
        assertNull(scraper.parsePostPage(postPage("""{"code":"OTHER","image_versions2":{"candidates":[]}}"""), "CODE1"))
    }

    @Test
    fun isStoryAccountLink_onlyMatchesLinksWithoutAStoryId() {
        assertTrue(scraper.isStoryAccountLink("https://www.instagram.com/stories/some.user_1/"))
        assertTrue(scraper.isStoryAccountLink("https://www.instagram.com/stories/someuser"))
        assertTrue(scraper.isStoryAccountLink("https://instagram.com/stories/someuser/?igsh=abc "))
        for (url in listOf(
            "https://www.instagram.com/stories/someuser/4065160959277439644/",
            "https://www.instagram.com/stories/someuser/4065160959277439644?igsh=abc",
            "https://www.instagram.com/stories/highlights/17900000000000000/",
            "https://www.instagram.com/someuser/",
            "https://www.instagram.com/p/ABC123/",
            "https://www.instagram.com/reel/ABC123/?igsh=abc"
        )) assertEquals(url, false, scraper.isStoryAccountLink(url))
    }

    // ---- Story embed page ----------------------------------------------------------

    private fun storyEmbed(mediaId: String, type: String, img: String?, context: String?): String {
        val imgTag = img?.let {
            """<img class="EmbeddedMediaImage" alt="Instagram post shared by &#064;creator" src="$it" srcset="https://scontent.cdninstagram.com/v/small.jpg 320w" />"""
        } ?: ""
        // The page carries the media JSON as a string inside JSON, so it is escaped once more
        val contextJson = context?.let { JSONObject.quote(it) } ?: "null"
        return """
            <div class="Embed" data-media-type="$type" data-media-id="$mediaId" data-owner-id="1">
            <span class="UsernameText">creator</span>$imgTag</div>
            <script>requireLazy([],function(){s.handle({"require":[["PolarisEmbedSimple","init",[],[{"contextJSON":$contextJson}]],["Other","x",[],[]]]})})</script>
        """.trimIndent()
    }

    private val storyVideoContext = """
        {"context":{"type":"GraphVideo","shortcode":"BA"},"gql_data":{"shortcode_media":{
          "__typename":"GraphVideo","id":"64","is_video":true,"product_type":"story",
          "video_url":"https:\/\/instagram.fdel27-1.fna.fbcdn.net\/o1\/v\/t2\/story.mp4?a=1\u0026b=2",
          "display_url":"https:\/\/instagram.fdel1-5.fna.fbcdn.net\/v\/t51\/cover.jpg?x=1\u0026y=2",
          "owner":{"username":"creator"},
          "edge_media_to_caption":{"edges":[{"node":{"text":"say \"hi\" \ud83c\udf89"}}]}}}}
    """.trimIndent()

    @Test
    fun parseStoryEmbedPage_video() {
        val html = storyEmbed("64", "GraphVideo", "https://scontent.cdninstagram.com/v/cover.jpg", storyVideoContext)
        val info = scraper.parseStoryEmbedPage(html, "64")!!
        assertEquals("video", info.mediaType)
        assertEquals("https://instagram.fdel27-1.fna.fbcdn.net/o1/v/t2/story.mp4?a=1&b=2", info.videoUrl)
        assertEquals("https://instagram.fdel1-5.fna.fbcdn.net/v/t51/cover.jpg?x=1&y=2", info.thumbnailUrl)
        assertEquals("creator", info.username)
        assertEquals("say \"hi\" \uD83C\uDF89", info.caption)
        assertTrue(info.carouselItems.isEmpty())
    }

    @Test
    fun parseStoryEmbedPage_photo() {
        val html = storyEmbed("64", "GraphImage", "https://instagram.fdel1-5.fna.fbcdn.net/v/t51/full.jpg?stp=a&amp;b=2", null)
        val info = scraper.parseStoryEmbedPage(html, "64")!!
        assertEquals("image", info.mediaType)
        assertNull(info.videoUrl)
        assertEquals("https://instagram.fdel1-5.fna.fbcdn.net/v/t51/full.jpg?stp=a&b=2", info.imageUrl)
        assertEquals("creator", info.username)
    }

    @Test
    fun parseStoryEmbedPage_videoWithoutUrlIsNeverReturnedAsAPhoto() {
        for (context in listOf(null, """{"gql_data":null}""", "{broken")) {
            val html = storyEmbed("64", "GraphVideo", "https://scontent.cdninstagram.com/v/cover.jpg", context)
            val info = scraper.parseStoryEmbedPage(html, "64")!!
            assertEquals("video", info.mediaType)
            assertNull(info.videoUrl)
        }
    }

    @Test
    fun asPictureIfVideoBlocked_keepsTheStillAndMarksIt() {
        val cover = "https://scontent.cdninstagram.com/v/cover.jpg"
        val blocked = scraper.parseStoryEmbedPage(
            storyEmbed("64", "GraphVideo", cover, """{"context":{"copyright_blocked":true},"gql_data":{"shortcode_media":{"__typename":"GraphVideo","is_video":true}}}"""), "64")!!
        val picture = scraper.asPictureIfVideoBlocked(blocked)!!
        assertEquals("image", picture.mediaType)
        assertEquals(cover, picture.imageUrl)
        assertNull(picture.videoUrl)
        assertTrue(picture.isPictureOnly)

        assertNull(scraper.asPictureIfVideoBlocked(blocked.copy(imageUrl = null)))

        // Ordinary stories pass through untouched
        val video = scraper.parseStoryEmbedPage(storyEmbed("64", "GraphVideo", cover, storyVideoContext), "64")!!
        assertEquals(video, scraper.asPictureIfVideoBlocked(video))
        val photo = scraper.parseStoryEmbedPage(storyEmbed("64", "GraphImage", cover, null), "64")!!
        assertEquals(photo, scraper.asPictureIfVideoBlocked(photo))
        assertEquals(false, video.isPictureOnly || photo.isPictureOnly)
    }

    @Test
    fun parseStoryEmbedPage_returnsNullForUnavailableOrDifferentStories() {
        // Expired / private / deleted: a page with no media
        assertNull(scraper.parseStoryEmbedPage("<html><body>View on Instagram</body></html>", "64"))
        assertNull(scraper.parseStoryEmbedPage("", "64"))
        // Another post's embed
        val other = storyEmbed("65", "GraphImage", "https://scontent.cdninstagram.com/v/o.jpg", null)
        assertNull(scraper.parseStoryEmbedPage(other, "64"))
        // Photo without a usable image, and a URL that isn't Instagram's CDN
        assertNull(scraper.parseStoryEmbedPage(storyEmbed("64", "GraphImage", null, null), "64"))
        assertNull(scraper.parseStoryEmbedPage(storyEmbed("64", "GraphImage", "https://evil.example/cdninstagram.com/x.jpg", null), "64"))
    }

    @Test
    fun parseStoryEmbedPage_survivesATruncatedPage() {
        val html = storyEmbed("64", "GraphVideo", "https://scontent.cdninstagram.com/v/cover.jpg", storyVideoContext)
        val cut = html.substring(0, html.indexOf("contextJSON") + 60)
        assertNull(scraper.parseStoryEmbedPage(cut, "64")!!.videoUrl)
    }
}
