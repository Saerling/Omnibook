package com.saerling.omnibook

import com.saerling.omnibook.data.Network
import com.saerling.omnibook.data.web.WebParsers
import org.junit.Assert.assertEquals
import org.junit.Test

class ComentariosWebTest {
    @Test fun comentariosDeInstagram() {
        val body = """{"data":{"xdt_api__v1__media__media_id__comments__connection":{"edges":[{"node":{"pk":"901","text":"Qué foto","created_at":1765300000,"comment_like_count":12,"child_comment_count":2,"user":{"username":"ana.m","full_name":"Ana","profile_pic_url":"https://x/a.jpg"}}}]}}}"""
        val c = WebParsers.comments(Network.INSTAGRAM, body)
        assertEquals(1, c.size)
        assertEquals("igc:901", c[0].id)
        assertEquals("Qué foto", c[0].text)
        assertEquals(12, c[0].likes)
        assertEquals("@ana.m", c[0].author.handle)
    }

    @Test fun comentariosDeTikTok() {
        val body = """{"comments":[{"cid":"77","text":"jajaja","create_time":1765300000,"digg_count":40,"reply_comment_total":3,"user":{"unique_id":"luz","nickname":"Luz","avatar_thumb":{"url_list":["https://x/l.jpg"]}}}]}"""
        val c = WebParsers.comments(Network.TIKTOK, body)
        assertEquals(listOf("ttc:77"), c.map { it.id })
        assertEquals(3, c[0].replies)
    }

    @Test fun perfilDeX() {
        val body = """{"data":{"user":{"result":{"legacy":{"screen_name":"nicoq","name":"Nico","description":"Hago mapas","followers_count":1200,"friends_count":80,"statuses_count":4000}}}}}"""
        val p = WebParsers.profile("@NicoQ", body)!!
        assertEquals("Hago mapas", p.bio)
        assertEquals(1200, p.followers)
        assertEquals(80, p.following)
    }

    @Test fun perfilDeTikTok() {
        val body = """{"userInfo":{"user":{"uniqueId":"luz","nickname":"Luz","signature":"bailo"},"stats":{"followerCount":50000,"followingCount":10,"videoCount":99}}}"""
        val p = WebParsers.profile("luz", body)!!
        assertEquals("bailo", p.bio)
        assertEquals(50000, p.followers)
        assertEquals(99, p.posts)
    }

    @Test fun relevanciaDescartaLoParecido() {
        val a = com.saerling.omnibook.data.Author("Emily", "@emily.desserts")
        val b = com.saerling.omnibook.data.Author("CheeseCrumbles", "@chcrumbles.bsky.social")
        val w = com.saerling.omnibook.data.Relevance.words("cheesecrumbles")
        val pastel = com.saerling.omnibook.data.Post("1", Network.THREADS, a, "apple crumble cheesecake", 0)
        val cuenta = com.saerling.omnibook.data.Post("2", Network.BLUESKY, b, "Wow wow wow!", 0)
        assertEquals(0, com.saerling.omnibook.data.Relevance.score(pastel, w))
        org.junit.Assert.assertTrue(com.saerling.omnibook.data.Relevance.score(cuenta, w) > 0)
        org.junit.Assert.assertTrue(com.saerling.omnibook.data.Relevance.matches("Canción de Café", com.saerling.omnibook.data.Relevance.words("cancion cafe")))
    }
}
