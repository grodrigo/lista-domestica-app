package ar.com.listadomestica.live

import kotlinx.coroutines.flow.Flow

/** [skipped]: dejó de faltar sin comprarse. Solo vale si [needed] es false. */
data class LiveItem(val name: String, val note: String, val needed: Boolean, val skipped: Boolean = false)

/** Cambio de un artículo: solo lo que no es null. [skipped] acompaña a [needed]. */
data class LiveEdit(
    val name: String? = null, val note: String? = null, val needed: Boolean? = null, val skipped: Boolean = false
)

/** Los hace cumplir el servidor (firebase/firestore.rules); acá están para avisar antes. */
object LiveLimits {
    const val ITEMS = 200
    const val LISTS = 10
    const val PEOPLE = 10
}

/** Una lista en vivo: dónde está en el servidor y con qué clave se lee. */
data class LiveRef(val id: String, val key: ListKey)
class LiveList(val ref: LiveRef, val name: String, val items: Map<String, LiveItem>)

/**
 * Novedad del servidor. [name] es null si no se pudo descifrar. [confirmed] es false mientras lo que
 * llega puede estar incompleto: sale de la copia del teléfono o hubo algo que no se pudo descifrar.
 * [people] cuenta también a este teléfono; 0 si no se sabe.
 */
class LiveUpdate(val name: String?, val items: Map<String, LiveItem>, val confirmed: Boolean, val people: Int = 0)

enum class LiveProblem { BAD_CODE, NO_ACCESS, NO_CONNECTION, TOO_MANY_LISTS, TOO_MANY_ITEMS }
class LiveException(val problem: LiveProblem, cause: Throwable? = null) : Exception(problem.name, cause)

/**
 * Lo que la app necesita de un servicio de listas compartidas. Es lo único que conoce: para
 * reemplazar Firebase alcanza con escribir otra implementación y devolverla en createLiveLists().
 *
 * El servicio no es de confianza: nombres, notas y estados se le entregan cifrados con la clave
 * de la lista, y la clave nunca.
 *
 * Las funciones suspend necesitan conexión y lanzan [LiveException]. Las demás no esperan:
 * sin conexión, el cambio queda guardado y se envía después.
 */
interface LiveLists {
    /** Sube una lista cifrada con [key]. */
    suspend fun create(key: ListKey, name: String, items: Map<String, LiveItem>): LiveRef
    suspend fun invite(list: LiveRef): Invitation
    suspend fun join(invitation: Invitation): LiveList
    /** Sale de la lista. Si no queda nadie más, la borra del servidor. */
    suspend fun leave(list: LiveRef)
    /** Sigue la lista mientras se la escuche. Falla con NO_ACCESS si ya no se puede ver. */
    fun observe(list: LiveRef): Flow<LiveUpdate>

    fun rename(list: LiveRef, name: String)
    /** Aplica varios cambios juntos. Un artículo con null se borra; uno nuevo lleva todos sus datos. */
    fun edit(list: LiveRef, edits: Map<String, LiveEdit?>)
    /** Espera a que el servidor reciba todos los cambios. */
    suspend fun flush()
}
