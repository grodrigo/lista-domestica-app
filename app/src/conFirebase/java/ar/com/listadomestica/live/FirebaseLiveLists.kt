package ar.com.listadomestica.live

import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.Blob
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreException.Code
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Source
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
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Listas en vivo sobre Firestore. Quién puede ver qué lo deciden las reglas del servidor
 * (firebase/firestore.rules), no este código. Quién puede leerlo lo decide la clave de la lista:
 * nombres, notas y estados se guardan cifrados, campo por campo para poder cambiar uno solo.
 *
 *     lists/{lista}                 nombre (cifrado)
 *     lists/{lista}/members/{uid}   quiénes participan
 *     lists/{lista}/items/{id}      artículos (cifrados)
 *     invites/{código}              a qué lista invita y desde cuándo
 */
class FirebaseLiveLists(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) : LiveLists {
    /** Descifra fuera de la pantalla, y de a uno para no desordenar las novedades. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val background = Dispatchers.Default.limitedParallelism(1).asExecutor()

    private fun list(id: String) = db.collection("lists").document(id)
    private fun items(listId: String) = list(listId).collection("items")
    private fun members(listId: String) = list(listId).collection("members")

    private suspend fun signIn(): String =
        (auth.currentUser ?: auth.signInAnonymously().await().user!!).uid

    override suspend fun create(key: ListKey, name: String, items: Map<String, LiveItem>): LiveRef = online {
        val uid = signIn()
        val list = db.collection("lists").document()
        val ref = LiveRef(list.id, key)
        // Primero la lista con su integrante: las reglas exigen ser parte para subir artículos.
        db.batch().set(list, mapOf("name" to ref.sealName(name))).set(members(list.id).document(uid), emptyMap<String, Any>())
            .commit().await()
        items.entries.chunked(BATCH).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { (id, item) -> batch.set(items(list.id).document(id), ref.seal(id, item)) }
            batch.commit().await()
        }
        ref
    }

    override suspend fun invite(list: LiveRef): Invitation = online {
        signIn()
        val code = newInviteCode()
        db.collection("invites").document(code)
            .set(mapOf("listId" to list.id, "createdAt" to FieldValue.serverTimestamp())).await()
        Invitation(code, list.key)
    }

    override suspend fun join(invitation: Invitation): LiveList = online {
        val uid = signIn()
        val code = invitation.code
        val listId = try {
            val invite = db.collection("invites").document(code).get(Source.SERVER).await()
            val id = invite.getString("listId") ?: throw LiveException(LiveProblem.BAD_CODE)
            members(id).document(uid).set(mapOf("code" to code)).await()
            id
        } catch (e: FirebaseFirestoreException) {
            // Las reglas rechazan igual un código inexistente, vencido o de una lista ya borrada.
            throw if (e.code == Code.PERMISSION_DENIED) LiveException(LiveProblem.BAD_CODE, e) else e
        }
        val ref = LiveRef(listId, invitation.key)
        val name = ref.openName(list(listId).get(Source.SERVER).await())
        if (name == null) {
            // La clave no abre esta lista: el mensaje llegó alterado o mezclado.
            members(listId).document(uid).delete().await()
            throw LiveException(LiveProblem.BAD_CODE)
        }
        LiveList(ref, name, ref.openItems(items(listId).get(Source.SERVER).await().documents))
    }

    override suspend fun leave(list: LiveRef) = online {
        val listId = list.id
        val uid = signIn()
        val batch = db.batch()
        if (members(listId).get(Source.SERVER).await().documents.all { it.id == uid }) {
            items(listId).get(Source.SERVER).await().documents.chunked(BATCH).forEach { chunk ->
                val removal = db.batch()
                chunk.forEach { removal.delete(it.reference) }
                removal.commit().await()
            }
            batch.delete(list(listId))
        }
        batch.delete(members(listId).document(uid)).commit().await()
        Unit
    }

    override fun observe(list: LiveRef): Flow<LiveUpdate> = flow {
        translating { signIn() }
        emitAll(callbackFlow {
            val nameListener = list(list.id).addSnapshotListener(background) { doc, error ->
                when {
                    error != null -> close(error.toLive())
                    doc != null && doc.exists() -> trySend(LiveUpdate(name = list.openName(doc)))
                    doc != null && !doc.metadata.isFromCache -> close(LiveException(LiveProblem.NO_ACCESS))
                }
            }
            // INCLUDE avisa también cuando el servidor confirma lo que ya se mostraba.
            val itemsListener = items(list.id).addSnapshotListener(background, MetadataChanges.INCLUDE) { docs, error ->
                if (error != null) close(error.toLive())
                else if (docs != null) {
                    val items = list.openItems(docs.documents)
                    val complete = !docs.metadata.isFromCache && items.size == docs.size()
                    trySend(LiveUpdate(items = items, confirmed = complete))
                }
            }
            awaitClose { nameListener.remove(); itemsListener.remove() }
        }.buffer(Channel.UNLIMITED))
    }

    // Si el servidor rechaza uno de estos cambios, Firestore lo revierte y observe() lo informa.
    override fun rename(list: LiveRef, name: String) { list(list.id).update("name", list.sealName(name)) }

    override fun put(list: LiveRef, itemId: String, item: LiveItem) {
        items(list.id).document(itemId).set(list.seal(itemId, item))
    }

    override fun change(list: LiveRef, itemId: String, name: String?, note: String?, needed: Boolean?) {
        // Solo los campos tocados, para no pisar lo que otra persona cambió en los demás.
        val fields = buildMap<String, Any> {
            name?.let { put("name", list.seal(itemId, "name", it)) }
            note?.let { put("note", list.seal(itemId, "note", it)) }
            needed?.let { put("needed", list.seal(itemId, "needed", it.toString())) }
        }
        items(list.id).document(itemId).update(fields)
    }

    override fun remove(list: LiveRef, itemId: String) { items(list.id).document(itemId).delete() }

    private fun LiveRef.sealName(name: String) = Blob.fromBytes(key.seal("$id/name", name))
    private fun LiveRef.openName(doc: DocumentSnapshot) =
        doc.getBlob("name")?.let { key.open("$id/name", it.toBytes()) }

    private fun LiveRef.seal(itemId: String, field: String, value: String) =
        Blob.fromBytes(key.seal("$id/$itemId/$field", value))

    private fun LiveRef.seal(itemId: String, item: LiveItem) = mapOf(
        "name" to seal(itemId, "name", item.name),
        "note" to seal(itemId, "note", item.note),
        "needed" to seal(itemId, "needed", item.needed.toString())
    )

    private fun LiveRef.openItems(docs: List<DocumentSnapshot>): Map<String, LiveItem> = docs.mapNotNull { doc ->
        fun open(field: String) = doc.getBlob(field)?.let { key.open("$id/${doc.id}/$field", it.toBytes()) }
        val name = open("name") ?: return@mapNotNull null
        val note = open("note") ?: return@mapNotNull null
        val needed = open("needed")?.toBooleanStrictOrNull() ?: return@mapNotNull null
        doc.id to LiveItem(name, note, needed)
    }.toMap()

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

    private companion object { const val BATCH = 400 }
}
