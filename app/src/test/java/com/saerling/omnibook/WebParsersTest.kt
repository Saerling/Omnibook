package com.saerling.omnibook

import com.saerling.omnibook.data.Media
import com.saerling.omnibook.data.Network
import com.saerling.omnibook.data.web.WebParsers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Respuestas recortadas con la misma forma que mandan las webs (vista en sus páginas en diciembre de 2026). */
class WebParsersTest {
    private val x = """
        {"data":{"home":{"home_timeline_urt":{"instructions":[{"type":"TimelineAddEntries","entries":[
          {"entryId":"tweet-1","content":{"entryType":"TimelineTimelineItem","itemContent":{"itemType":"TimelineTweet",
            "tweet_results":{"result":{"__typename":"Tweet","rest_id":"111",
              "core":{"user_results":{"result":{"rest_id":"9","avatar":{"image_url":"https://pbs.twimg.com/a_normal.jpg"},
                "core":{"name":"Ana","screen_name":"ana_dev"}}}},
              "views":{"count":"32206","state":"EnabledWithCount"},
              "legacy":{"full_text":"Hola mundo https://t.co/abc","created_at":"Mon Dec 07 15:00:01 +0000 2026",
                "favorite_count":10,"reply_count":2,"retweet_count":3,"quote_count":1,"favorited":true,"retweeted":false,
                "entities":{"urls":[]},
                "extended_entities":{"media":[{"type":"video","url":"https://t.co/abc","media_url_https":"https://pbs.twimg.com/v.jpg",
                  "original_info":{"width":1080,"height":2316},
                  "video_info":{"duration_millis":2254,"variants":[{"content_type":"application/x-mpegURL","url":"https://video.twimg.com/a.m3u8"},
                    {"content_type":"video/mp4","bitrate":632000,"url":"https://video.twimg.com/low.mp4"},
                    {"content_type":"video/mp4","bitrate":2176000,"url":"https://video.twimg.com/mid.mp4"},
                    {"content_type":"video/mp4","bitrate":10368000,"url":"https://video.twimg.com/high.mp4"}]}}]}}}}}}},
          {"entryId":"promoted-tweet-2","content":{"entryType":"TimelineTimelineItem","itemContent":{"itemType":"TimelineTweet","promotedMetadata":{"advertiser":"x"},
            "tweet_results":{"result":{"__typename":"Tweet","rest_id":"222",
              "core":{"user_results":{"result":{"core":{"name":"Marca","screen_name":"marca"}}}},
              "legacy":{"full_text":"Compra","created_at":"Mon Dec 07 14:00:00 +0000 2026","favorite_count":0}}}}}},
          {"entryId":"cursor-bottom-1","content":{"entryType":"TimelineTimelineCursor","cursorType":"Bottom","value":"abc"}}
        ]}]}}}}
    """.trimIndent()

    private val ig = """
        {"data":{"xdt_api__v1__feed__timeline__connection":{"edges":[
          {"node":{"__typename":"XDTFeedItem","ad":null,"media":{"pk":"5","id":"5_1","code":"ABC","media_type":8,"product_type":"carousel_container",
            "taken_at":1765000000,"like_count":45,"comment_count":3,"has_liked":false,"caption":{"text":"Paseo"},
            "user":{"pk":"1","username":"lucia","full_name":"Lucía","profile_pic_url":"https://ig/p.jpg"},
            "carousel_media":[{"media_type":1,"original_width":1080,"original_height":1350,"image_versions2":{"candidates":[{"url":"https://ig/1.jpg","width":1080,"height":1350}]}},
                              {"media_type":1,"original_width":1080,"original_height":1350,"image_versions2":{"candidates":[{"url":"https://ig/2.jpg","width":1080,"height":1350}]}}]}}},
          {"node":{"__typename":"XDTFeedItem","media":{"pk":"6","code":"REEL","media_type":2,"product_type":"clips","taken_at":1765000100,
            "like_count":7,"comment_count":0,"user":{"username":"leo","full_name":""},
            "original_width":720,"original_height":1280,"video_versions":[{"type":101,"url":"https://ig/v.mp4","width":720,"height":1280}],
            "image_versions2":{"candidates":[{"url":"https://ig/c.jpg","width":720,"height":1280}]}}}}
        ],"page_info":{"has_next_page":true}}}}
    """.trimIndent()

    private val threads = """
        {"data":{"feedData":{"edges":[{"node":{"text_post_app_thread":{"id":"t1","thread_items":[
          {"post":{"pk":"77","code":"DXYZ","media_type":19,"taken_at":1765000200,"like_count":12,"has_liked":true,
            "caption":{"text":"Hilo sobre Compose"},"user":{"username":"mara","full_name":"Mara","profile_pic_url":"https://th/p.jpg"},
            "text_post_app_info":{"direct_reply_count":4,"repost_count":2,"quote_count":1,
              "link_preview_attachment":{"url":"https://developer.android.com","title":"Android","display_url":"developer.android.com"}}}}
        ]}}}]}}}
    """.trimIndent()

    private val tiktok = """
        {"itemList":[{"id":"999","desc":"Receta rápida","createTime":1765000300,"isAd":false,
          "author":{"id":"3","uniqueId":"chef","nickname":"Chef","avatarThumb":"https://tt/a.jpg"},
          "stats":{"diggCount":1200,"commentCount":30,"shareCount":5,"playCount":90000},
          "music":{"title":"sonido original","authorName":"Chef"},
          "video":{"cover":"https://tt/c.jpg","playAddr":"https://v16-webapp.tiktok.com/v.mp4","duration":31,"width":576,"height":1024}}],
         "hasMore":true}
    """.trimIndent()

    @Test
    fun leeElInicioDeX() {
        val posts = WebParsers.parse(Network.X, x)
        assertEquals(2, posts.size)
        val p = posts.first { it.id == "x:111" }
        assertEquals("@ana_dev", p.author.handle)
        assertEquals("Hola mundo", p.text)
        assertEquals(10, p.likes)
        assertEquals(4, p.reposts)
        assertEquals(32206, p.views)
        assertTrue(p.liked)
        val v = p.media as Media.Video
        assertEquals("https://video.twimg.com/mid.mp4", v.playlist)
        assertTrue(v.vertical)
        assertEquals("0:02", v.duration)
        assertEquals("https://x.com/ana_dev/status/111", p.url)
        assertTrue(posts.first { it.id == "x:222" }.sponsored)
    }

    @Test
    fun leeElInicioDeInstagram() {
        val posts = WebParsers.parse(Network.INSTAGRAM, ig)
        assertEquals(2, posts.size)
        val car = posts.first { it.id == "ig:5" }
        assertEquals(2, (car.media as Media.Images).items.size)
        assertEquals("Paseo", car.text)
        assertEquals(1_765_000_000_000L, car.createdAt)
        assertEquals("https://www.instagram.com/p/ABC/", car.url)
        val reel = posts.first { it.id == "ig:6" }
        assertEquals("leo", reel.author.name)
        assertEquals("https://ig/v.mp4", (reel.media as Media.Video).playlist)
        assertEquals("https://www.instagram.com/reel/REEL/", reel.url)
    }

    @Test
    fun leeElInicioDeThreads() {
        val p = WebParsers.parse(Network.THREADS, threads).single()
        assertEquals("Hilo sobre Compose", p.text)
        assertEquals(4, p.replies)
        assertEquals(3, p.reposts)
        assertTrue(p.media is Media.Link)
        assertEquals("https://www.threads.com/@mara/post/DXYZ", p.url)
    }

    @Test
    fun leeParaTiDeTikTok() {
        val p = WebParsers.parse(Network.TIKTOK, tiktok).single()
        assertEquals("@chef", p.author.handle)
        assertEquals(1200, p.likes)
        assertEquals(90000, p.views)
        val v = p.media as Media.Video
        assertTrue(v.vertical)
        assertEquals("0:31", v.duration)
        assertEquals("https://www.tiktok.com/@chef/video/999", p.url)
    }

    @Test
    fun ignoraLoQueNoEsFeed() {
        assertTrue(WebParsers.parse(Network.X, "{\"data\":{}}").isEmpty())
        assertTrue(WebParsers.parse(Network.TIKTOK, "no es json").isEmpty())
    }
}
