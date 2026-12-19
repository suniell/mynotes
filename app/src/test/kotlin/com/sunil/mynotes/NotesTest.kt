package com.sunil.mynotes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class NotesTest {
  private fun n(id: Long, t: String) = Note(id, t, id % 2 == 0L, 5L)

  @Test fun roundTripKeepsLinesEmojiAndHindi() {
    val notes = listOf(n(1, "a\n\nb \"q\" \\ /"), n(2, "केला 🍌"))
    assertEquals(notes, decodeNotes(encodeNotes(notes)))
  }

  @Test fun damagedFileThrows() {
    assertThrows(Exception::class.java) { decodeNotes("{\"notes\":[{\"id\"") }
    assertThrows(Exception::class.java) { decodeNotes("{}") }
  }

  @Test fun restoringTwiceAddsNothing() {
    val b = listOf(n(1, "x"), n(2, "x"), n(3, "y"))
    val once = mergeNotes(emptyList(), b)
    assertEquals(3, once.size)
    assertEquals(once, mergeNotes(once, b))
  }

  @Test fun mergeKeepsExistingAndGivesFreshIds() {
    val m = mergeNotes(listOf(n(1, "mine")), listOf(n(1, "x"), n(2, "x")))
    assertEquals(listOf("mine", "x", "x"), m.map { it.text })
    assertEquals(3, m.map { it.id }.toSet().size)
  }
}
