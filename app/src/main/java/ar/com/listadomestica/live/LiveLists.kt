package ar.com.listadomestica.live

import kotlinx.coroutines.flow.Flow

data class LiveItem(val name: String, val note: String, val needed: Boolean)

/** Una lista en vivo: dónde está en el servidor y con qué clave se lee. */
data class LiveRef(val id: String, val key: ListKey)
class LiveList(val ref: LiveRef, val name: String, val items: Map<String, LiveItem>)

/**
 * Novedad del servidor: el nombre, los artículos, o ambos. [confirmed] es false mientras lo que
 * llega puede estar incompleto: sale de la copia del teléfono o hubo algo que no se pudo descifrar.
 */
class LiveUpdate(val name: String? = null, val items: Map<String, LiveItem>? = null, val confirmed: Boolean = false)

enum class LiveProblem { BAD_CODE, NO_ACCESS, NO_CONNECTION }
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
    fun put(list: LiveRef, itemId: String, item: LiveItem)
    fun change(list: LiveRef, itemId: String, name: String? = null, note: String? = null, needed: Boolean? = null)
    fun remove(list: LiveRef, itemId: String)
}
