package ar.com.listadomestica

import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.text.Normalizer
import java.util.Locale

private val marks = Regex("\\p{Mn}+")
private val spaces = Regex("\\s+")
private val bullet = Regex("^(?:[•*☐☑✓✔–-]|\\[[ xX]?]|\\d+[.)](?=\\s))\\s*")

/** Con este límite, una lista en vivo completa siempre entra en el tope del servidor. */
fun cleanName(text: String): String = text.trim().replace(spaces, " ").take(120).trimEnd()

/** Clave de comparación: "  AZUCAR " y "Azúcar" son el mismo artículo. */
fun nameKey(text: String): String = withoutAccents(cleanName(text))

/** En minúsculas y sin acentos. */
fun withoutAccents(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD).replace(marks, "").lowercase(Locale.ROOT)

/** Texto para WhatsApp. Cada artículo es un par nombre/nota. */
fun shareText(listName: String, items: List<Pair<String, String>>): String = buildString {
    append("*").append(listName).append("*")
    items.forEach { (name, note) ->
        append("\n• ").append(name)
        if (note.isNotBlank()) append(" (").append(note).append(")")
    }
}

/**
 * Inversa de [shareText], pero también acepta texto escrito a mano: un artículo por renglón,
 * o todos en un renglón separados por coma y espacio.
 */
fun parseItems(text: String): List<Pair<String, String>> {
    val lines = text.lines().map(::cleanName).filter { it.isNotEmpty() }
    val single = lines.singleOrNull()
    val entries = if (single != null && "(" !in single) single.split(", ") else lines
    return entries
        .filterNot { it.length > 2 && it.startsWith("*") && it.endsWith("*") } // título en negrita
        .map { splitNote(cleanName(it.replace(bullet, ""))) }
        .filter { (name, _) -> name.isNotEmpty() }
        .distinctBy { (name, _) -> nameKey(name) }
}

/** "Huevos (x12)" -> "Huevos" y "x12". Toma el último paréntesis completo. */
private fun splitNote(entry: String): Pair<String, String> {
    if (!entry.endsWith(")")) return entry to ""
    var depth = 0
    for (i in entry.indices.reversed()) {
        when (entry[i]) {
            ')' -> depth++
            '(' -> if (--depth == 0) {
                val name = entry.take(i).trim()
                return if (name.isEmpty()) entry to "" else name to entry.substring(i + 1, entry.length - 1).trim()
            }
        }
    }
    return entry to ""
}

/** Hace cuánto fue [at], por días de calendario: lo de anoche es «ayer». */
fun timeAgo(at: Long, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): String {
    fun day(time: Long) = Instant.ofEpochMilli(time).atZone(zone).toLocalDate()
    val days = ChronoUnit.DAYS.between(day(at), day(now))
    return when {
        days <= 0 -> "hoy"
        days == 1L -> "ayer"
        days < 14 -> "hace $days días"
        days < 60 -> "hace ${days / 7} semanas"
        days < 365 -> "hace ${days / 30} meses"
        else -> "hace más de un año"
    }
}
