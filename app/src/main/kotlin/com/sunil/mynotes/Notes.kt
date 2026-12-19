package com.sunil.mynotes

import org.json.JSONArray
import org.json.JSONObject

/** [completed] records that the item was ticked off in the to-do list it came from. */
data class Note(val id: Long, val text: String, val completed: Boolean, val updated: Long)

fun encodeNotes(notes: List<Note>): String {
  val arr = JSONArray()
  notes.forEach {
    arr.put(JSONObject().put("id", it.id).put("text", it.text).put("completed", it.completed).put("updated", it.updated))
  }
  return JSONObject().put("version", 1).put("notes", arr).toString()
}

/** Throws if [json] is not a notes file, so callers never mistake a damaged file for an empty one. */
fun decodeNotes(json: String): List<Note> {
  val arr = JSONObject(json).getJSONArray("notes")
  return (0 until arr.length()).map {
    val o = arr.getJSONObject(it)
    Note(o.getLong("id"), o.getString("text"), o.optBoolean("completed"), o.optLong("updated"))
  }
}

/** Adds the notes from [incoming] that [current] lacks. Genuine duplicates in the backup are kept. */
fun mergeNotes(current: List<Note>, incoming: List<Note>): List<Note> {
  val have = current.groupingBy { it.text }.eachCount().toMutableMap()
  var nextId = (current.maxOfOrNull { it.id } ?: 0L) + 1
  val added = incoming.filter {
    val n = have[it.text] ?: 0
    if (n > 0) have[it.text] = n - 1
    n == 0
  }
  return current + added.map { it.copy(id = nextId++) }
}
