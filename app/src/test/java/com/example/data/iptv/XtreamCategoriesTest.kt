package com.example.data.iptv

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

/** A category list that can't be loaded must fail its section, not move everything to one category. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class XtreamCategoriesTest {

    /** Action to body; null answers 500. */
    private fun client(answers: Map<String, String?>) = XtreamClient(
        OkHttpClient.Builder().addInterceptor { chain ->
            val body = answers[chain.request().url.queryParameter("action")]
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(if (body == null) 500 else 200).message("x").body(body.orEmpty().toResponseBody()).build()
        }.build()
    )

    private fun live(categories: String?) = runBlocking {
        client(
            mapOf(
                "get_live_categories" to categories,
                "get_live_streams" to """[{"stream_id":1,"name":"One","category_id":"7"}]"""
            )
        ).fetchLiveChannels("pl", "http://provider.test", "u", "p").map { it.categoryName }
    }

    @Test
    fun namesComeFromTheCategoryList() {
        assertEquals(listOf("News"), live("""[{"category_id":"7","category_name":"News"}]"""))
    }

    @Test
    fun providerWithoutCategoriesStillWorks() {
        for (empty in listOf("[]", "{}", "null", " { }\n")) assertEquals(empty, listOf("כללי"), live(empty))
    }

    @Test
    fun failedCategoryListFailsTheLiveSection() {
        val bad = listOf(null, "", "<html>busy</html>", """{"user_info":{"auth":0}}""", """[{"category_id":"7",""")
        for (answer in bad) assertThrows("answer: $answer", IOException::class.java) { live(answer) }
    }

    @Test
    fun failedCategoryListFailsMoviesAndSeries() {
        val c = client(
            mapOf(
                "get_vod_streams" to """[{"stream_id":1,"name":"One","category_id":"7"}]""",
                "get_series" to """[{"series_id":1,"name":"One","category_id":"7"}]"""
            )
        )
        assertThrows(IOException::class.java) { runBlocking { c.fetchVodMovies("pl", "http://provider.test", "u", "p") } }
        assertThrows(IOException::class.java) { runBlocking { c.fetchSeriesList("pl", "http://provider.test", "u", "p") } }
    }
}
