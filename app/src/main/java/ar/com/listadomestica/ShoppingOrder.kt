package ar.com.listadomestica

import ar.com.listadomestica.data.ShoppingItemEntity

/** Entre dos compras seguidas pasa menos que esto; si pasa más, no se sabe si fue el mismo recorrido. */
const val SAME_TRIP_MILLIS = 20 * 60 * 1000L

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
