package com.example.data.iptv

import com.squareup.moshi.JsonReader
import okio.BufferedSource

/**
 * Reads Xtream list responses (get_live_streams, get_vod_streams, get_series, categories)
 * one object at a time straight from the network stream.
 *
 * The old code loaded the whole response into a String and then into an org.json tree.
 * A large VOD list is tens of MB of JSON, so that briefly needed several times that in heap
 * and crashed weak Android TV boxes during sync. Here only the fields we use are kept,
 * one item at a time.
 *
 * Accepts the shapes real panels return: a JSON array of objects, an object whose values are
 * the item objects (some panels key items by id), or null / empty / an error object.
 * Every scalar is read as a string, because panels mix "123", 123, true and null freely.
 * For an array value (e.g. backdrop_path) the first string in it is kept.
 */
internal object XtreamJsonStream {

    /**
     * Calls [onItem] for every item object. Returns true when the response was a JSON array,
     * which is how a valid (possibly empty) Xtream list looks; callers use this to tell an
     * error object apart from a real list.
     */
    fun readObjects(
        source: BufferedSource,
        wantedKeys: Set<String>,
        onItem: (fields: Map<String, String>, index: Int) -> Unit
    ): Boolean {
        if (source.exhausted()) return false
        val reader = JsonReader.of(source)
        reader.isLenient = true
        var index = 0
        return when (reader.peek()) {
            JsonReader.Token.BEGIN_ARRAY -> {
                reader.beginArray()
                while (reader.hasNext()) {
                    if (reader.peek() == JsonReader.Token.BEGIN_OBJECT) {
                        onItem(readFields(reader, wantedKeys), index)
                    } else {
                        reader.skipValue()
                    }
                    index++
                }
                reader.endArray()
                true
            }
            JsonReader.Token.BEGIN_OBJECT -> {
                reader.beginObject()
                while (reader.hasNext()) {
                    reader.nextName()
                    if (reader.peek() == JsonReader.Token.BEGIN_OBJECT) {
                        onItem(readFields(reader, wantedKeys), index)
                        index++
                    } else {
                        reader.skipValue()
                    }
                }
                reader.endObject()
                false
            }
            else -> {
                reader.skipValue()
                false
            }
        }
    }

    private fun readFields(reader: JsonReader, wantedKeys: Set<String>): Map<String, String> {
        val fields = HashMap<String, String>(wantedKeys.size * 2)
        reader.beginObject()
        while (reader.hasNext()) {
            val name = reader.nextName()
            if (name !in wantedKeys) {
                reader.skipValue()
                continue
            }
            val value = when (reader.peek()) {
                JsonReader.Token.BEGIN_ARRAY -> readFirstString(reader)
                else -> readScalar(reader)
            }
            if (value != null) fields[name] = value
        }
        reader.endObject()
        return fields
    }

    private fun readScalar(reader: JsonReader): String? = when (reader.peek()) {
        JsonReader.Token.STRING, JsonReader.Token.NUMBER -> reader.nextString()
        JsonReader.Token.BOOLEAN -> reader.nextBoolean().toString()
        JsonReader.Token.NULL -> reader.nextNull<Any>().let { null }
        else -> {
            reader.skipValue()
            null
        }
    }

    private fun readFirstString(reader: JsonReader): String? {
        var first: String? = null
        reader.beginArray()
        while (reader.hasNext()) {
            val v = if (first == null) readScalar(reader) else {
                reader.skipValue()
                null
            }
            if (first == null && !v.isNullOrBlank()) first = v
        }
        reader.endArray()
        return first
    }
}
