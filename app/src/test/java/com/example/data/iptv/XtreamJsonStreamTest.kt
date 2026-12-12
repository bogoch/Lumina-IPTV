package com.example.data.iptv

import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class XtreamJsonStreamTest {

    private val keys = setOf("stream_id", "name", "num", "tv_archive", "backdrop_path", "rating")

    private fun read(json: String): Pair<Boolean, List<Map<String, String>>> {
        val items = ArrayList<Map<String, String>>()
        val isArray = XtreamJsonStream.readObjects(Buffer().writeUtf8(json), keys) { fields, _ -> items.add(fields) }
        return isArray to items
    }

    @Test
    fun readsArrayWithMixedValueTypes() {
        val (isArray, items) = read(
            """[{"stream_id":12,"name":"Kan 11","num":"3","tv_archive":true,"rating":null,"extra":{"a":[1,2]}},
               {"stream_id":"13","name":"Keshet 12","num":4.0,"tv_archive":0}]"""
        )
        assertTrue(isArray)
        assertEquals(2, items.size)
        assertEquals("12", items[0]["stream_id"])
        assertEquals("Kan 11", items[0]["name"])
        assertEquals("true", items[0]["tv_archive"])
        assertNull(items[0]["rating"])
        assertNull(items[0]["extra"])
        assertEquals("13", items[1]["stream_id"])
        assertEquals("0", items[1]["tv_archive"])
    }

    @Test
    fun keepsFirstNonBlankStringOfArrayField() {
        val (_, items) = read("""[{"stream_id":"1","backdrop_path":["","http://img/1.jpg","http://img/2.jpg"]}]""")
        assertEquals("http://img/1.jpg", items.single()["backdrop_path"])
    }

    @Test
    fun readsObjectKeyedByIdAsList() {
        val (isArray, items) = read("""{"1":{"stream_id":"1","name":"A"},"2":{"stream_id":"2","name":"B"},"total":2}""")
        assertFalse(isArray)
        assertEquals(listOf("A", "B"), items.map { it["name"] })
    }

    @Test
    fun errorObjectAndEmptyBodiesGiveNoItems() {
        val (isArray, items) = read("""{"user_info":{"auth":0}}""")
        assertFalse(isArray)
        assertEquals(1, items.size) // the caller drops it: it has no stream_id
        assertNull(items.single()["stream_id"])

        assertFalse(read("").first)
        assertFalse(read("null").first)
        val (emptyIsArray, emptyItems) = read("[]")
        assertTrue(emptyIsArray)
        assertTrue(emptyItems.isEmpty())
    }

    @Test
    fun indexCountsArrayPositions() {
        val indexes = ArrayList<Int>()
        XtreamJsonStream.readObjects(Buffer().writeUtf8("""[{"num":"1"}, 5, {"num":"2"}]"""), keys) { _, i -> indexes.add(i) }
        assertEquals(listOf(0, 2), indexes)
    }
}
