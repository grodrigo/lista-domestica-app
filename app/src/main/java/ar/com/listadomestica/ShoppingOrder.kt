package ar.com.listadomestica

import ar.com.listadomestica.data.ShoppingItemEntity

private const val MINUTE = 60_000L

/**
 * Decide qué tildes enseñan el orden del súper. Es inmutable: para deshacer alcanza con volver al anterior.
 *
 * - Dos tildes seguidos en la misma lista enseñan si pasaron menos de 20 minutos entre uno y otro.
 * - Después de «Falta todo» se supone que se está repasando la casa: lo que se tilda es lo que ya hay,
 *   en el orden de la alacena. No enseña hasta que haya una pausa de 5 minutos, que es salir a comprar.
 */
data class Trip(
    private val listId: Long = 0,
    private val itemId: Long = 0,
    private val boughtAt: Long? = null,
    private val planningAt: Long? = null
) {
    fun planning(now: Long) = Trip(planningAt = now)

    /** Se está repasando la casa: lo que se tilda ya estaba, no se compró. */
    fun isPlanning(now: Long) = planningAt != null && now - planningAt < 5 * MINUTE

    fun bought(listId: Long, itemId: Long, now: Long) =
        if (isPlanning(now)) planning(now) else Trip(listId, itemId, now)

    /** El artículo que se compró justo antes, o null si este tilde no enseña nada. */
    fun previous(listId: Long, now: Long): Long? =
        itemId.takeIf { !isPlanning(now) && boughtAt != null && this.listId == listId && now - boughtAt < 20 * MINUTE }

    /** Volver a marcar que falta lo último que se tildó: fue un error, no parte del recorrido. */
    fun returned(itemId: Long) = if (boughtAt != null && this.itemId == itemId) Trip() else this
}

/** Primero lo que tiene orden aprendido; el resto queda al final, como venía (alfabético). */
fun inShoppingOrder(items: List<ShoppingItemEntity>): List<ShoppingItemEntity> =
    items.sortedWith(compareBy(nullsLast()) { it.position })

/**
 * Aprende que [current] se compró después de [previous]. Si el orden ya lo decía, no cambia nada;
 * si no, mueve solo [current]. Repetido en cada tilde, lo comprado queda en el orden del recorrido.
 */
fun learnOrder(order: List<Long>, previous: Long, current: Long): List<Long> {
    if (previous == current) return order
    val result = order.toMutableList()
    if (previous !in result) {
        val before = result.indexOf(current)
        result.add(if (before >= 0) before else result.size, previous)
    }
    if (result.indexOf(current) < result.indexOf(previous)) {
        result.remove(current)
        result.add(result.indexOf(previous) + 1, current)
    }
    return result
}
