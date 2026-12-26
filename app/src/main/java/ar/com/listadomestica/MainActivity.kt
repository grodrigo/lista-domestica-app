package ar.com.listadomestica

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import ar.com.listadomestica.data.Backup
import ar.com.listadomestica.data.ShoppingItemEntity
import ar.com.listadomestica.data.ShoppingListEntity
import ar.com.listadomestica.live.Invitation
import java.time.LocalDate
import kotlinx.coroutines.flow.collectLatest

class MainActivity : ComponentActivity() {
    private val vm: ShoppingViewModel by viewModels()

    /** Se llegó desde el «+» del widget: hay que dejar el teclado listo para anotar. */
    private var startAdding by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) startAdding = intent.action == ADD
        enableEdgeToEdge()
        setContent { AppTheme { ShoppingScreen(vm, ::share, startAdding, { startAdding = false }) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        startAdding = intent.action == ADD
    }

    private fun share(text: String) {
        val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        startActivity(Intent.createChooser(intent, "Compartir lista"))
    }

    companion object { const val ADD = "ar.com.listadomestica.AGREGAR" }
}

@Composable
private fun AppTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val colors = when {
        Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialTheme(colorScheme = colors, content = content)
}

private enum class ListAction { NEW, RENAME, DELETE, NEED_ALL, PASTE, FORGET_ORDER, SHARE_LIVE, LEAVE_LIVE, JOIN_LIVE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShoppingScreen(
    vm: ShoppingViewModel, onShare: (String) -> Unit, startAdding: Boolean, onAddingStarted: () -> Unit
) {
    val context = LocalContext.current
    val lists by vm.lists.collectAsStateWithLifecycle()
    val current by vm.currentList.collectAsStateWithLifecycle()
    val allItems by vm.items.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var menuOpen by remember { mutableStateOf(false) }
    var action by remember { mutableStateOf<ListAction?>(null) }
    var editing by remember { mutableStateOf<ShoppingItemEntity?>(null) }
    val lastPurchases by vm.lastPurchases.collectAsStateWithLifecycle()
    val restoreRequest by vm.restoreRequest.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val saveBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let(vm::exportBackup) }
    val openBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(vm::readBackup) }

    val connecting by vm.connecting.collectAsStateWithLifecycle()
    val invite by vm.invite.collectAsStateWithLifecycle()
    val people by vm.people.collectAsStateWithLifecycle()
    val isLive = current?.remoteId != null
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(vm, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) { vm.followLiveLists() }
    }
    LaunchedEffect(vm) {
        // collectLatest: un aviso nuevo reemplaza al anterior en vez de hacer cola.
        vm.notices.collectLatest { notice ->
            val result = snackbar.showSnackbar(
                notice.text,
                actionLabel = if (notice.undo != null) "Deshacer" else null,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) notice.undo?.invoke()
        }
    }

    val missing = inShoppingOrder(allItems.filter { it.needed })
    val key = nameKey(query)
    val visible = if (key.isEmpty()) allItems else allItems.filter { nameKey(it.name).contains(key) }
    // Lo que falta sigue el recorrido del súper; lo que ya hay, el alfabeto, para encontrarlo rápido.
    val visibleMissing = inShoppingOrder(visible.filter { it.needed })
    val visibleOwned = visible.filterNot { it.needed }
    val submit = { vm.addItem(query); query = "" }
    val inputFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(startAdding) {
        if (startAdding) {
            inputFocus.requestFocus()
            keyboard?.show()
            onAddingStarted()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(current?.name ?: "Lista Doméstica", fontWeight = FontWeight.SemiBold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (vm.canShareLive && current != null) {
                            Text(
                                sharingText(isLive, people[current?.remoteId] ?: 0),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isLive) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        enabled = missing.isNotEmpty(),
                        onClick = { onShare(shareText(current?.name ?: "Compras", missing.map { it.name to it.note })) }
                    ) { Icon(Icons.Default.Share, contentDescription = "Compartir lo que falta") }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Más opciones")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            val open = { chosen: ListAction -> menuOpen = false; action = chosen }
                            DropdownMenuItem(text = { Text("Nueva lista") }, onClick = { open(ListAction.NEW) })
                            DropdownMenuItem(text = { Text("Cambiar nombre") }, onClick = { open(ListAction.RENAME) })
                            DropdownMenuItem(text = { Text("Pegar una lista") }, onClick = { open(ListAction.PASTE) })
                            DropdownMenuItem(text = { Text("Falta todo") }, onClick = { open(ListAction.NEED_ALL) })
                            if (allItems.any { it.position != null }) {
                                DropdownMenuItem(text = { Text("Olvidar el orden") }, onClick = { open(ListAction.FORGET_ORDER) })
                            }
                            if (lists.size > 1) {
                                DropdownMenuItem(text = { Text("Borrar esta lista") }, onClick = { open(ListAction.DELETE) })
                            }
                            HorizontalDivider()
                            if (vm.canShareLive) {
                                if (isLive) {
                                    DropdownMenuItem(text = { Text("Invitar a alguien") }, onClick = {
                                        menuOpen = false
                                        current?.let(vm::inviteTo)
                                    })
                                    DropdownMenuItem(text = { Text("Dejar de compartir") }, onClick = { open(ListAction.LEAVE_LIVE) })
                                } else {
                                    DropdownMenuItem(text = { Text("Compartir en vivo") }, onClick = { open(ListAction.SHARE_LIVE) })
                                }
                                DropdownMenuItem(text = { Text("Unirme a una lista") }, onClick = { open(ListAction.JOIN_LIVE) })
                                HorizontalDivider()
                            }
                            if (canPinWidget(context)) {
                                DropdownMenuItem(text = { Text("Poner en la pantalla de inicio") }, onClick = {
                                    menuOpen = false
                                    pinWidget(context)
                                })
                            }
                            DropdownMenuItem(text = { Text("Guardar respaldo") }, onClick = {
                                menuOpen = false
                                saveBackup.launch("lista-domestica-${LocalDate.now()}.json")
                            })
                            DropdownMenuItem(text = { Text("Recuperar respaldo") }, onClick = {
                                menuOpen = false
                                // Drive y otros no siempre informan el tipo JSON; se valida al leer.
                                openBackup.launch(arrayOf("*/*"))
                            })
                            HorizontalDivider()
                            DropdownMenuItem(text = { Text("Versión ${appVersion(context)}") }, onClick = {}, enabled = false)
                        }
                    }
                }
            )
        },
        bottomBar = {
            Surface(tonalElevation = 2.dp) {
                Row(
                    // Deja el campo por encima del teclado y de la barra de navegación.
                    Modifier.fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.weight(1f).focusRequester(inputFocus),
                        placeholder = { Text("Buscar o agregar…") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done
                        ),
                        // No cierra el teclado, para anotar varios seguidos.
                        keyboardActions = KeyboardActions(onDone = { submit() })
                    )
                    Spacer(Modifier.width(8.dp))
                    FilledIconButton(onClick = { submit() }, enabled = query.isNotBlank()) {
                        Icon(Icons.Default.Add, contentDescription = "Agregar")
                    }
                }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (lists.size > 1) {
                ScrollableTabRow(
                    selectedTabIndex = lists.indexOfFirst { it.id == current?.id }.coerceAtLeast(0),
                    edgePadding = 12.dp
                ) {
                    lists.forEach { list ->
                        Tab(selected = list.id == current?.id, onClick = { vm.selectList(list.id) },
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (list.remoteId != null) {
                                        Icon(Icons.Default.Person, contentDescription = "Compartida",
                                            modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                    }
                                    Text(list.name)
                                }
                            })
                    }
                }
            }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
                item(key = "missing") { SectionTitle("Falta comprar", visibleMissing.size) }
                if (visibleMissing.isEmpty()) {
                    item(key = "none") {
                        Text(
                            if (key.isEmpty()) "No falta nada. Tocá abajo lo que se vaya terminando."
                            else "Nada anotado con ese nombre.",
                            Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                items(visibleMissing, key = { it.id }) { item ->
                    SkippableRow(item.name, onSkip = { vm.setNeeded(item, false, skip = true) }) {
                        ItemRow(item, item.note, onToggle = { vm.setNeeded(item, false) }, onEdit = { editing = item })
                    }
                }
                if (visibleOwned.isNotEmpty()) {
                    item(key = "owned") { SectionTitle("Ya tenemos", visibleOwned.size) }
                    items(visibleOwned, key = { it.id }) { item ->
                        ItemRow(
                            item,
                            listOfNotNull(item.note.ifEmpty { null }, lastPurchases[item.id]?.let { timeAgo(it) })
                                .joinToString(" · "),
                            onToggle = { vm.setNeeded(item, true); query = "" },
                            onEdit = { editing = item }
                        )
                    }
                }
            }
        }
    }

    editing?.let { item ->
        EditItemDialog(
            item = item,
            lastPurchase = lastPurchases[item.id],
            isTaken = { name -> allItems.any { it.id != item.id && nameKey(it.name) == nameKey(name) } },
            onDismiss = { editing = null },
            onSave = { name, note -> vm.editItem(item, name, note); editing = null },
            onSkip = { vm.setNeeded(item, false, skip = true); editing = null },
            onDelete = { vm.deleteItem(item); editing = null }
        )
    }
    action?.let { chosen ->
        when (chosen) {
            ListAction.PASTE -> PasteDialog(current?.name.orEmpty(), onAdd = vm::addItems, onDismiss = { action = null })
            ListAction.JOIN_LIVE -> JoinDialog(onJoin = vm::joinLive, onDismiss = { action = null })
            else -> ListActionDialog(chosen, current, vm, onDismiss = { action = null })
        }
    }
    if (connecting) ConnectingDialog()
    invite?.let {
        InviteDialog(it, onSend = { onShare(it.invitation.message(it.listName)) }, onDismiss = vm::closeInvite)
    }
    restoreRequest?.let { backup ->
        RestoreDialog(backup, vm.canShareLive, onRestore = { replace -> vm.restore(backup, replace) }, onDismiss = vm::cancelRestore)
    }
}

private fun appVersion(context: Context) =
    context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()

private fun canPinWidget(context: Context) =
    context.getSystemService(AppWidgetManager::class.java)?.isRequestPinAppWidgetSupported == true

private fun pinWidget(context: Context) {
    context.getSystemService(AppWidgetManager::class.java)
        .requestPinAppWidget(ComponentName(context, ShoppingWidget::class.java), null, null)
}

@Composable
private fun SectionTitle(title: String, count: Int) {
    Text(
        "$title · $count",
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 4.dp),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary
    )
}

/** Deslizar para cualquier lado saca el artículo de lo que falta, sin darlo por comprado. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SkippableRow(name: String, onSkip: () -> Unit, content: @Composable () -> Unit) {
    val currentOnSkip by rememberUpdatedState(onSkip)
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value != SwipeToDismissBoxValue.Settled) currentOnSkip()
            false // la fila se va sola cuando cambia la lista
        },
        positionalThreshold = { width -> width * 0.4f }
    )
    SwipeToDismissBox(
        state,
        backgroundContent = {
            if (state.dismissDirection != SwipeToDismissBoxValue.Settled) {
                Box(
                    Modifier.fillMaxSize().background(MaterialTheme.colorScheme.secondaryContainer)
                        .padding(horizontal = 20.dp),
                    contentAlignment =
                        if (state.dismissDirection == SwipeToDismissBoxValue.StartToEnd) Alignment.CenterStart
                        else Alignment.CenterEnd
                ) { Text("Esta vez no", color = MaterialTheme.colorScheme.onSecondaryContainer) }
            }
        },
        // Para quien usa la app con un lector de pantalla y no puede deslizar la fila.
        modifier = Modifier.semantics {
            customActions = listOf(CustomAccessibilityAction("$name: esta vez no") { currentOnSkip(); true })
        }
    ) {
        Box(Modifier.background(MaterialTheme.colorScheme.background)) { content() }
    }
}

@Composable
private fun ItemRow(item: ShoppingItemEntity, detail: String, onToggle: () -> Unit, onEdit: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = !item.needed, onCheckedChange = { onToggle() })
        Column(Modifier.weight(1f).padding(start = 4.dp)) {
            Text(
                item.name,
                style = MaterialTheme.typography.bodyLarge,
                color = if (item.needed) MaterialTheme.colorScheme.onSurface else muted
            )
            if (detail.isNotEmpty()) Text(detail, style = MaterialTheme.typography.bodySmall, color = muted)
        }
        IconButton(onClick = onEdit) {
            Icon(Icons.Default.Edit, contentDescription = "Editar ${item.name}", tint = muted)
        }
    }
}

@Composable
private fun EditItemDialog(
    item: ShoppingItemEntity,
    lastPurchase: Long?,
    isTaken: (String) -> Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
    onSkip: () -> Unit,
    onDelete: () -> Unit
) {
    var name by remember(item.id) { mutableStateOf(item.name) }
    var note by remember(item.id) { mutableStateOf(item.note) }
    val taken = isTaken(name)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar artículo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    name, { name = it }, label = { Text("Nombre") }, singleLine = true, isError = taken,
                    supportingText = if (taken) { { Text("Ya hay un artículo con ese nombre") } } else null
                )
                OutlinedTextField(note, { note = it }, label = { Text("Cantidad o nota (ej. x2, sin sal)") }, singleLine = true)
                if (lastPurchase != null) {
                    Text("Última compra: ${timeAgo(lastPurchase)}", style = MaterialTheme.typography.bodyMedium)
                }
                if (item.needed) TextButton(onClick = onSkip) { Text("Esta vez no") }
                TextButton(onClick = onDelete) { Text("Borrar artículo", color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name, note) }, enabled = name.isNotBlank() && !taken) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
private fun ListActionDialog(
    action: ListAction,
    list: ShoppingListEntity?,
    vm: ShoppingViewModel,
    onDismiss: () -> Unit
) {
    val asksName = action == ListAction.NEW || action == ListAction.RENAME
    var name by remember(action) { mutableStateOf(if (action == ListAction.RENAME) list?.name.orEmpty() else "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when (action) {
                    ListAction.NEW -> "Nueva lista"
                    ListAction.RENAME -> "Cambiar nombre"
                    ListAction.DELETE -> "¿Borrar «${list?.name.orEmpty()}»?"
                    ListAction.NEED_ALL -> "¿Marcar que falta todo?"
                    ListAction.FORGET_ORDER -> "¿Olvidar el orden aprendido?"
                    ListAction.SHARE_LIVE -> "Compartir «${list?.name.orEmpty()}» en vivo"
                    ListAction.LEAVE_LIVE -> "¿Dejar de compartir?"
                    ListAction.PASTE, ListAction.JOIN_LIVE -> "" // tienen su propio diálogo
                }
            )
        },
        text = {
            if (asksName) {
                OutlinedTextField(name, { name = it }, label = { Text("Nombre (ej. Ferretería)") }, singleLine = true)
            } else {
                Text(
                    when (action) {
                        ListAction.DELETE ->
                            if (list?.remoteId == null) "Se borran también sus artículos. No se puede deshacer."
                            else "Se borra de tu teléfono y dejás de compartirla. Los demás la conservan."
                        ListAction.SHARE_LIVE ->
                            "Vas a poder invitar a quien quieras con un mensaje. Los que entren ven la lista y " +
                                "pueden cambiarla.\n\nPara eso la lista se guarda cifrada en Internet: solo la leen " +
                                "quienes tienen la invitación. Las demás listas siguen solo en tu teléfono.\n\n" +
                                "Es un servicio gratuito y limitado, solo para listas como estas. Lo que se comparte " +
                                "es responsabilidad de quienes participan."
                        ListAction.LEAVE_LIVE ->
                            "Te queda una copia en el teléfono, pero ya no vas a ver los cambios de los demás ni ellos los tuyos."
                        ListAction.FORGET_ORDER ->
                            "Esta lista vuelve al orden alfabético y aprende de nuevo a medida que tildes."
                        else -> "Todos los artículos de esta lista pasan a «Falta comprar»."
                    }
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = !asksName || name.isNotBlank(),
                onClick = {
                    when (action) {
                        ListAction.NEW -> vm.createList(name)
                        ListAction.RENAME -> list?.let { vm.renameList(it.id, name) }
                        ListAction.DELETE -> list?.let(vm::deleteList)
                        ListAction.SHARE_LIVE -> list?.let(vm::shareLive)
                        ListAction.LEAVE_LIVE -> list?.let(vm::leaveLive)
                        ListAction.NEED_ALL -> list?.let { vm.needAll(it.id) }
                        ListAction.FORGET_ORDER -> list?.let { vm.forgetOrder(it.id) }
                        ListAction.PASTE, ListAction.JOIN_LIVE -> Unit
                    }
                    onDismiss()
                }
            ) {
                Text(
                    when (action) {
                        ListAction.DELETE -> "Borrar"
                        ListAction.SHARE_LIVE -> "Compartir"
                        else -> "Aceptar"
                    }
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
private fun PasteDialog(listName: String, onAdd: (List<Pair<String, String>>) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val found = parseItems(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pegar en «$listName»") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Copiá el mensaje que te mandaron y pegalo acá: un artículo por renglón.")
                OutlinedTextField(
                    text, { text = it }, label = { Text("Lista") },
                    modifier = Modifier.fillMaxWidth(), minLines = 4, maxLines = 8
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onAdd(found); onDismiss() }, enabled = found.isNotEmpty()) {
                Text(if (found.isEmpty()) "Anotar" else "Anotar ${found.size}")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
private fun RestoreDialog(
    backup: Backup,
    canShareLive: Boolean,
    onRestore: (replace: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Recuperar respaldo") },
        text = {
            Text(
                "Listas: ${backup.lists.size}. Artículos: ${backup.lists.sumOf { it.items.size }}.\n\n" +
                    "Sumar no borra nada; los artículos repetidos quedan como en el respaldo.\n\n" +
                    "Reemplazar borra todo lo que hay ahora en la app. No se puede deshacer." +
                    if (canShareLive) "\n\nLas listas compartidas en vivo no se tocan." else ""
            )
        },
        confirmButton = { TextButton(onClick = { onRestore(false) }) { Text("Sumar") } },
        dismissButton = {
            Row {
                TextButton(onClick = onDismiss) { Text("Cancelar") }
                TextButton(onClick = { onRestore(true) }) {
                    Text("Reemplazar", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    )
}

@Composable
private fun JoinDialog(onJoin: (String) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Unirme a una lista") },
        text = {
            OutlinedTextField(
                text, { text = it }, label = { Text("Las tres palabras") },
                placeholder = { Text("luna naranja tortuga") },
                supportingText = { Text("Están en el mensaje de invitación.") },
                modifier = Modifier.fillMaxWidth(), maxLines = 6
            )
        },
        confirmButton = {
            TextButton(onClick = { onJoin(text); onDismiss() }, enabled = Invitation.parse(text) != null) { Text("Unirme") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
private fun InviteDialog(invite: Invite, onSend: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Invitar a «${invite.listName}»") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(invite.invitation.spoken, style = MaterialTheme.typography.titleLarge)
                Text("Con estas palabras se entra a la lista durante 24 horas. Podés dictarlas o enviarlas.")
            }
        },
        confirmButton = { TextButton(onClick = onSend) { Text("Enviar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Listo") } }
    )
}

@Composable
private fun ConnectingDialog() {
    AlertDialog(
        onDismissRequest = {},
        confirmButton = {},
        text = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(24.dp))
                Spacer(Modifier.width(16.dp))
                Text("Conectando…")
            }
        }
    )
}
