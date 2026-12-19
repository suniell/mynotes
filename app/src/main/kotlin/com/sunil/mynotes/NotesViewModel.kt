package com.sunil.mynotes

import android.app.Application
import android.net.Uri
import android.util.AtomicFile
import androidx.compose.runtime.mutableStateListOf
import androidx.lifecycle.AndroidViewModel
import java.io.File

class NotesViewModel(app: Application) : AndroidViewModel(app) {
  private val path = File(app.filesDir, "notes.json")
  private val file = AtomicFile(path)
  private var dirty = false
  val notes = mutableStateListOf<Note>()

  init {
    val raw = runCatching { file.readFully().decodeToString() }.getOrNull()
    if (raw != null) {
      runCatching { decodeNotes(raw) }
        .onSuccess { notes.addAll(it) }
        // Keep an unreadable file aside rather than letting the next save replace it.
        .onFailure { path.copyTo(File(app.filesDir, "notes-damaged-${System.currentTimeMillis()}.json")) }
    }
  }

  fun create(): Long {
    val id = (notes.maxOfOrNull { it.id } ?: 0L) + 1
    notes.add(0, Note(id, "", false, System.currentTimeMillis()))
    return id
  }

  fun edit(id: Long, text: String) {
    val i = notes.indexOfFirst { it.id == id }
    if (i < 0 || notes[i].text == text) return
    notes[i] = notes[i].copy(text = text, updated = System.currentTimeMillis())
    dirty = true
  }

  fun delete(id: Long) {
    if (notes.removeAll { it.id == id }) dirty = true
    save()
  }

  fun save() {
    if (!dirty) return
    val out = file.startWrite()
    try {
      out.write(encodeNotes(notes.filter { it.text.isNotBlank() }).encodeToByteArray())
      file.finishWrite(out)
      dirty = false
    } catch (e: Exception) {
      file.failWrite(out)
      throw e
    }
  }

  fun backup(uri: Uri): Int {
    val all = notes.filter { it.text.isNotBlank() }
    getApplication<Application>().contentResolver.openOutputStream(uri, "wt")!!.use {
      it.write(encodeNotes(all).encodeToByteArray())
    }
    return all.size
  }

  fun restore(uri: Uri): Int {
    val json = getApplication<Application>().contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
    val merged = mergeNotes(notes, decodeNotes(json))
    val added = merged.size - notes.size
    notes.addAll(merged.drop(notes.size))
    if (added > 0) dirty = true
    save()
    return added
  }

  fun allAsText(): String = notes.filter { it.text.isNotBlank() }.joinToString("\n\n---\n\n") { it.text }
}
