package ar.com.listadomestica.live

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** Para las versiones sin servicio. La pantalla no ofrece compartir, así que casi nada se llama. */
object NoLiveLists : LiveLists {
    private fun unavailable(): Nothing = throw LiveException(LiveProblem.NO_CONNECTION)

    override suspend fun create(key: ListKey, name: String, items: Map<String, LiveItem>): LiveRef = unavailable()
    override suspend fun invite(list: LiveRef): Invitation = unavailable()
    override suspend fun join(invitation: Invitation): LiveList = unavailable()
    // Una lista compartida desde otra versión de la app: acá solo queda la copia del teléfono.
    override suspend fun leave(list: LiveRef) = throw LiveException(LiveProblem.NO_ACCESS)
    override fun observe(list: LiveRef): Flow<LiveUpdate> = flow { throw LiveException(LiveProblem.NO_ACCESS) }
    override fun rename(list: LiveRef, name: String) = Unit
    override fun put(list: LiveRef, itemId: String, item: LiveItem) = Unit
    override fun change(list: LiveRef, itemId: String, name: String?, note: String?, needed: Boolean?) = Unit
    override fun remove(list: LiveRef, itemId: String) = Unit
}
