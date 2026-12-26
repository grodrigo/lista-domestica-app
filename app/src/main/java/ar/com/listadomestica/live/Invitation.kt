package ar.com.listadomestica.live

import ar.com.listadomestica.withoutAccents
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

private const val HOURS = 24
// Con 300.000 tardaba 22 segundos en un emulador; así, menos de uno.
private const val ROUNDS = 20_000
private const val KEY_BITS = 256

private val dictionary by lazy { WORDS.toSet() }
private val joined = Regex("(?<![\\p{L}-])\\p{L}+-\\p{L}+-\\p{L}+(?![\\p{L}-])")
private val separators = Regex("[\\s,.*-]+")

/**
 * Tres palabras que permiten entrar a una lista, como «pesca-lapiz-tortuga». Son más de mil millones
 * de combinaciones: no se pueden probar todas contra el servidor en el día que duran.
 *
 * De las palabras sale una clave, que da dos cosas: [id], el lugar del servidor donde está la
 * invitación, y el cifrado de la clave de la lista guardada ahí. Las palabras no se suben.
 */
data class Invitation(val words: String) {
    /** Es lenta de calcular a propósito, para encarecer las pruebas. No pedirla desde la pantalla. */
    val key: ListKey by lazy {
        val spec = PBEKeySpec(words.toCharArray(), "lista-domestica/invitacion".toByteArray(), ROUNDS, KEY_BITS)
        val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        ListKey(bytes.joinToString("") { "%02x".format(it) })
    }
    val id: String get() = key.itemId("invitacion")

    fun message(listName: String): String =
        "Te invito a mi lista «$listName» en Lista Doméstica.\n\n" +
            "En la app, tocá ⋮ y «Unirme a una lista», y escribí estas tres palabras:\n\n" +
            "*$words*\n\nSirven por $HOURS horas."

    override fun toString() = "Invitation(oculta)"

    companion object {
        const val SECONDS = HOURS * 3600L

        fun create(random: SecureRandom = SecureRandom()) =
            Invitation(List(3) { WORDS[random.nextInt(WORDS.size)] }.joinToString("-"))

        /**
         * Acepta las tres palabras escritas de cualquier manera, o el mensaje entero pegado.
         * Null si falta alguna o no está en el diccionario, por ejemplo por un error de tipeo.
         */
        fun parse(text: String): Invitation? {
            val plain = withoutAccents(text)
            val candidates = joined.findAll(plain).map { it.value.split("-") } +
                sequenceOf(plain.split(separators).filter { it.isNotEmpty() })
            return candidates.firstOrNull { words -> words.size == 3 && words.all { it in dictionary } }
                ?.let { Invitation(it.joinToString("-")) }
        }
    }
}
