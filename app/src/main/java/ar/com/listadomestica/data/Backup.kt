package ar.com.listadomestica.data

import org.json.JSONArray
import org.json.JSONObject

data class BackupItem(
    val name: String, val note: String, val needed: Boolean, val position: Int? = null,
    /** Cuándo se compró, en milisegundos. */
    val bought: List<Long> = emptyList()
)
data class BackupList(val name: String, val items: List<BackupItem>)
data class Backup(val lists: List<BackupList>)

private const val APP = "lista-domestica"
private const val FORMAT = 1

fun Backup.toJson(): String {
    val listsJson = JSONArray()
    lists.forEach { list ->
        val itemsJson = JSONArray()
        list.items.forEach {
            itemsJson.put(
                JSONObject().put("name", it.name).put("note", it.note).put("needed", it.needed)
                    .apply {
                        if (it.position != null) put("position", it.position)
                        if (it.bought.isNotEmpty()) put("bought", JSONArray(it.bought))
                    }
            )
        }
        listsJson.put(JSONObject().put("name", list.name).put("items", itemsJson))
    }
    return JSONObject().put("app", APP).put("format", FORMAT).put("lists", listsJson).toString(2)
}

/** Devuelve null si el texto no es un respaldo de esta app o viene de una versión más nueva. */
fun parseBackup(text: String): Backup? = runCatching {
    val root = JSONObject(text)
    require(root.getString("app") == APP && root.getInt("format") == FORMAT)
    val lists = root.getJSONArray("lists").objects().map { list ->
        BackupList(
            name = list.getString("name"),
            items = list.getJSONArray("items").objects().map {
                BackupItem(
                    it.getString("name"), it.optString("note"), it.getBoolean("needed"),
                    if (it.has("position")) it.getInt("position") else null, // los de la 0.3 no lo traen
                    it.optJSONArray("bought")?.let { dates -> List(dates.length(), dates::getLong) }.orEmpty() // desde la 0.9
                )
            }
        )
    }
    require(lists.isNotEmpty() && lists.all { it.name.isNotBlank() })
    Backup(lists)
}.getOrNull()

private fun JSONArray.objects(): List<JSONObject> = List(length()) { getJSONObject(it) }
