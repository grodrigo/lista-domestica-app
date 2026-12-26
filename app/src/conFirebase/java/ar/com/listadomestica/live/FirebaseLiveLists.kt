package ar.com.listadomestica.live

import com.google.firebase.FirebaseException
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreException.Code
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import java.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Listas en vivo sobre Firestore. Quién puede ver qué, y cuánto, lo deciden las reglas del servidor
 * (firebase/firestore.rules, que también describen los datos). Quién puede leerlo lo decide la clave
 * de la lista: nombres, notas y estados se guardan cifrados, campo por campo para poder cambiar uno.
 *
 * Cada lista es un solo documento: abrirla o recibir un cambio cuesta una lectura, tenga lo que tenga.
 */
class FirebaseLiveLists(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) : LiveLists {
    /** Descifra fuera de la pantalla, y de a uno para no desordenar las novedades. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val background = Dispatchers.Default.limitedParallelism(1).asExecutor()

    private fun doc(list: LiveRef) = db.collection("lists").document(list.id)
    private fun invite(id: String) = db.collection("invites").document(id)
    private fun user(uid: String) = db.collection("users").document(uid)

    private suspend fun signIn(): String =
        (auth.currentUser ?: auth.signInAnonymously().await().user!!).uid

    override suspend fun create(key: ListKey, name: String, items: Map<String, LiveItem>): LiveRef = online {
        val uid = signIn()
        val ref = LiveRef(db.collection("lists").document().id, key)
        val data = mapOf(
            "name" to ref.sealName(name),
            "names" to items.mapValues { (id, item) -> ref.seal(id, "name", item.name) },
            "notes" to items.mapValues { (id, item) -> ref.seal(id, "note", item.note) },
            "needed" to items.mapValues { (id, item) -> ref.seal(id, "needed", state(item.needed, item.skipped)) },
            "members" to mapOf(uid to "")
        )
        db.batch().set(doc(ref), data).set(user(uid), takeSlot(ref), SetOptions.merge()).commit().await()
        ref
    }

    /** Mientras la invitación anterior siga vigente se repiten sus palabras, para no anular las ya enviadas. */
    override suspend fun invite(list: LiveRef): Invitation = online {
        signIn()
        val current = doc(list).get(Source.SERVER).await()
        val previous = current.getString("invite.id")
        val words = decode(current.get("invite.words"))?.let { list.key.open("${list.id}/invite", it) }
        val invitation = if (words != null && !current.inviteExpired()) Invitation(words) else Invitation.create()
        val id = withContext(Dispatchers.Default) { invitation.id }
        val batch = db.batch()
            .update(doc(list), "invite", mapOf(
                "id" to id,
                "words" to encode(list.key.seal("${list.id}/invite", invitation.words)),
                "createdAt" to FieldValue.serverTimestamp()
            ))
            .set(invite(id), mapOf(
                "listId" to list.id,
                "key" to encode(invitation.key.seal("$id/key", list.key.hex)),
                "createdAt" to FieldValue.serverTimestamp()
            ))
        if (previous != null && previous != id) batch.delete(invite(previous))
        batch.commit().await()
        invitation
    }

    override suspend fun join(invitation: Invitation): LiveList = online {
        val uid = signIn()
        val id = withContext(Dispatchers.Default) { invitation.id }
        val ref = try {
            val invite = invite(id).get(Source.SERVER).await()
            val key = decode(invite.get("key"))?.let { invitation.key.open("$id/key", it) }
            val listId = invite.getString("listId")
            if (key == null || !ListKey.isValid(key) || listId == null) throw LiveException(LiveProblem.BAD_CODE)
            val ref = LiveRef(listId, ListKey(key))
            db.batch().update(doc(ref), FieldPath.of("members", uid), id)
                .set(user(uid), takeSlot(ref), SetOptions.merge()).commit().await()
            ref
        } catch (e: FirebaseFirestoreException) {
            // Las reglas rechazan igual palabras equivocadas o vencidas y una lista completa o borrada.
            throw if (e.code == Code.PERMISSION_DENIED || e.code == Code.NOT_FOUND) LiveException(LiveProblem.BAD_CODE, e) else e
        }
        val joined = doc(ref).get(Source.SERVER).await()
        val name = ref.openName(joined) ?: throw LiveException(LiveProblem.BAD_CODE)
        LiveList(ref, name, ref.openItems(joined))
    }

    override suspend fun leave(list: LiveRef) = online {
        val uid = signIn()
        val current = doc(list).get(Source.SERVER).await()
        val batch = db.batch()
        if (current.map("members").keys == setOf(uid)) {
            batch.delete(doc(list))
            current.getString("invite.id")?.let { batch.delete(invite(it)) }
        } else {
            batch.update(doc(list), FieldPath.of("members", uid), FieldValue.delete())
        }
        batch.update(user(uid), "lists", FieldValue.arrayRemove(list.id)).commit().await()
        Unit
    }

    override fun observe(list: LiveRef): Flow<LiveUpdate> = flow {
        translating { signIn() }
        emitAll(callbackFlow {
            // INCLUDE avisa también cuando el servidor confirma lo que ya se mostraba.
            val listener = doc(list).addSnapshotListener(background, MetadataChanges.INCLUDE) { doc, error ->
                when {
                    error != null -> close(error.toLive())
                    doc != null && doc.exists() -> {
                        val items = list.openItems(doc)
                        val complete = !doc.metadata.isFromCache && items.size == doc.map("names").size
                        trySend(LiveUpdate(list.openName(doc), items, complete, people = doc.map("members").size))
                        if (complete && !doc.metadata.hasPendingWrites()) removeExpiredInvite(doc)
                    }
                    doc != null && !doc.metadata.isFromCache -> close(LiveException(LiveProblem.NO_ACCESS))
                }
            }
            awaitClose { listener.remove() }
        }.buffer(Channel.UNLIMITED))
    }

    // Si el servidor rechaza uno de estos cambios, Firestore lo revierte y observe() lo informa.
    override fun rename(list: LiveRef, name: String) { doc(list).update("name", list.sealName(name)) }

    override fun edit(list: LiveRef, edits: Map<String, LiveEdit?>) {
        // Solo los campos tocados, para no pisar lo que otra persona cambió en los demás.
        val changes = mutableListOf<Any>()
        fun set(map: String, id: String, value: Any) { changes += FieldPath.of(map, id); changes += value }
        edits.forEach { (id, edit) ->
            if (edit == null) FIELDS.values.forEach { set(it, id, FieldValue.delete()) }
            edit?.name?.let { set("names", id, list.seal(id, "name", it)) }
            edit?.note?.let { set("notes", id, list.seal(id, "note", it)) }
            edit?.needed?.let { set("needed", id, list.seal(id, "needed", state(it, edit.skipped))) }
        }
        if (changes.isEmpty()) return
        doc(list).update(changes[0] as FieldPath, changes[1], *changes.drop(2).toTypedArray())
    }

    override suspend fun flush() { db.waitForPendingWrites().await() }

    /** Una invitación vencida ya no sirve, pero mientras exista guarda la clave protegida por tres palabras. */
    private fun removeExpiredInvite(list: DocumentSnapshot) {
        val id = list.getString("invite.id") ?: return
        if (list.inviteExpired()) db.batch().update(list.reference, "invite", FieldValue.delete()).delete(invite(id)).commit()
    }

    private fun DocumentSnapshot.inviteExpired() =
        (getTimestamp("invite.createdAt")?.seconds ?: 0) + Invitation.SECONDS <= Timestamp.now().seconds

    private fun takeSlot(list: LiveRef) = mapOf("lists" to FieldValue.arrayUnion(list.id))

    private fun LiveRef.sealName(name: String) = encode(key.seal("$id/name", name))
    private fun LiveRef.openName(doc: DocumentSnapshot) = decode(doc.get("name"))?.let { key.open("$id/name", it) }
    private fun LiveRef.seal(itemId: String, field: String, value: String) = encode(key.seal("$id/$itemId/$field", value))

    private fun LiveRef.openItems(doc: DocumentSnapshot): Map<String, LiveItem> {
        val sealed = FIELDS.mapValues { (_, map) -> doc.map(map) }
        fun open(itemId: String, field: String) =
            decode(sealed.getValue(field)[itemId])?.let { key.open("$id/$itemId/$field", it) }
        return sealed.getValue("name").keys.mapNotNull { itemId ->
            val name = open(itemId, "name") ?: return@mapNotNull null
            val note = open(itemId, "note") ?: return@mapNotNull null
            val state = open(itemId, "needed")?.takeIf { it in listOf("true", "false", SKIPPED) } ?: return@mapNotNull null
            itemId to LiveItem(name, note, needed = state == "true", skipped = state == SKIPPED)
        }.toMap()
    }

    @Suppress("UNCHECKED_CAST")
    private fun DocumentSnapshot.map(field: String) = get(field) as? Map<String, Any?> ?: emptyMap()

    private fun encode(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)
    private fun decode(value: Any?): ByteArray? =
        try { (value as? String)?.let(Base64.getDecoder()::decode) } catch (e: IllegalArgumentException) { null }

    /** Sin conexión, Firestore espera para siempre; acá se corta y se avisa. */
    private suspend fun <T : Any> online(block: suspend () -> T): T = translating {
        withTimeoutOrNull(20_000) { block() } ?: throw LiveException(LiveProblem.NO_CONNECTION)
    }

    private suspend fun <T> translating(block: suspend () -> T): T =
        try { block() } catch (e: FirebaseException) { throw e.toLive() }

    private fun FirebaseException.toLive() = LiveException(
        if (this is FirebaseFirestoreException && code == Code.PERMISSION_DENIED) LiveProblem.NO_ACCESS
        else LiveProblem.NO_CONNECTION,
        this
    )

    private fun state(needed: Boolean, skipped: Boolean) = if (skipped && !needed) SKIPPED else needed.toString()

    private companion object {
        /** «Esta vez no». Desde la 0.10; las anteriores no lo entienden y dejan ese artículo como estaba. */
        const val SKIPPED = "skip"

        /** Campo de un artículo → mapa del documento donde se guarda. */
        val FIELDS = mapOf("name" to "names", "note" to "notes", "needed" to "needed")
    }
}
