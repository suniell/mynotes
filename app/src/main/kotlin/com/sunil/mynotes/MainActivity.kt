package com.sunil.mynotes

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import kotlinx.coroutines.delay

private val Amber = Color(0xFFE5A100)
private val Colors = darkColorScheme(
  primary = Amber, onPrimary = Color.Black, background = Color.Black, surface = Color.Black,
  surfaceContainer = Color(0xFF1C1C1C), surfaceContainerHigh = Color(0xFF242424),
  onSurface = Color(0xFFECECEC), onBackground = Color(0xFFECECEC), onSurfaceVariant = Color(0xFFA0A0A0),
)

class MainActivity : ComponentActivity() {
  private val vm: NotesViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
    enableEdgeToEdge(bars, bars)
    setContent { MaterialTheme(colorScheme = Colors) { App(vm) } }
  }

  override fun onStop() {
    super.onStop()
    vm.save()
  }
}

private fun Context.toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

private fun Context.share(text: String) = startActivity(
  Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null)
)

@Composable
private fun App(vm: NotesViewModel) {
  var openId by rememberSaveable { mutableStateOf<Long?>(null) }
  var query by rememberSaveable { mutableStateOf("") }
  val listState = rememberLazyListState()
  val note = vm.notes.firstOrNull { it.id == openId }
  if (note != null) {
    Editor(vm, note) { openId = null }
  } else {
    NoteList(vm, query, { query = it }, listState) { openId = it }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoteList(
  vm: NotesViewModel,
  query: String,
  onQuery: (String) -> Unit,
  listState: androidx.compose.foundation.lazy.LazyListState,
  open: (Long) -> Unit,
) {
  val context = LocalContext.current
  var menu by remember { mutableStateOf(false) }
  val backup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
    if (uri != null) runCatching { vm.backup(uri) }
      .onSuccess { context.toast("$it notes backed up") }
      .onFailure { context.toast("Backup failed: ${it.message}") }
  }
  val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
    if (uri != null) runCatching { vm.restore(uri) }
      .onSuccess { context.toast("$it notes added") }
      .onFailure { context.toast("That file isn't a My Notes backup") }
  }
  val shown = vm.notes.filter { it.text.contains(query.trim(), ignoreCase = true) }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text("Notes")
            Text("${shown.size} notes", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        },
        actions = {
          IconButton({ menu = true }) { Icon(painterResource(R.drawable.ic_more), "More options") }
          DropdownMenu(menu, { menu = false }) {
            DropdownMenuItem({ Text("Share all notes") }, { menu = false; context.share(vm.allAsText()) })
            DropdownMenuItem({ Text("Back up to file") }, { menu = false; backup.launch("my-notes-${LocalDate.now()}.json") })
            DropdownMenuItem({ Text("Restore from file") }, { menu = false; restore.launch(arrayOf("*/*")) })
          }
        },
      )
    },
    floatingActionButton = {
      FloatingActionButton({ onQuery(""); open(vm.create()) }, containerColor = Amber, contentColor = Color.Black) {
        Icon(painterResource(R.drawable.ic_add), "New note")
      }
    },
  ) { pad ->
    Column(Modifier.padding(pad).imePadding()) {
      OutlinedTextField(
        query, onQuery,
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        placeholder = { Text("Search notes") }, singleLine = true, shape = RoundedCornerShape(24.dp),
      )
      if (shown.isEmpty()) {
        Text(
          if (query.isBlank()) "No notes yet. Tap + to write one." else "No notes match your search.",
          Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      LazyColumn(
        state = listState,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        items(shown, key = { it.id }) { n ->
          Surface(
            Modifier.fillMaxWidth().clickable { open(n.id) },
            color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(16.dp),
          ) {
            Column(Modifier.padding(18.dp)) {
              Text(n.text, maxLines = 6, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
              if (n.completed) {
                Text("Completed", Modifier.padding(top = 6.dp), color = Amber, style = MaterialTheme.typography.labelMedium)
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Editor(vm: NotesViewModel, note: Note, close: () -> Unit) {
  val context = LocalContext.current
  var confirm by remember { mutableStateOf(false) }
  val focus = remember { FocusRequester() }
  val leave = {
    if (note.text.isBlank()) vm.delete(note.id) else vm.save()
    close()
  }
  BackHandler(onBack = leave)
  LaunchedEffect(note.id) { if (note.text.isEmpty()) focus.requestFocus() }
  LaunchedEffect(note.text) { delay(400); vm.save() }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {},
        navigationIcon = { IconButton(leave) { Icon(painterResource(R.drawable.ic_back), "Back") } },
        actions = {
          IconButton({ context.share(note.text) }, enabled = note.text.isNotBlank()) { Icon(painterResource(R.drawable.ic_share), "Share") }
          IconButton({ confirm = true }) { Icon(painterResource(R.drawable.ic_delete), "Delete") }
        },
      )
    },
  ) { pad ->
    TextField(
      note.text, { vm.edit(note.id, it) },
      Modifier.padding(pad).consumeWindowInsets(pad).imePadding().fillMaxSize().focusRequester(focus),
      placeholder = { Text("Write a note") },
      textStyle = MaterialTheme.typography.bodyLarge,
      colors = TextFieldDefaults.colors(
        focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
      ),
    )
  }
  if (confirm) AlertDialog(
    onDismissRequest = { confirm = false },
    title = { Text("Delete this note?") },
    text = { Text("This can't be undone.") },
    confirmButton = { TextButton({ confirm = false; vm.delete(note.id); close() }) { Text("Delete") } },
    dismissButton = { TextButton({ confirm = false }) { Text("Cancel") } },
  )
}
