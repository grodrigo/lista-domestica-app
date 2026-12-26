package ar.com.listadomestica.live

import ar.com.listadomestica.withoutAccents
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

private const val HOURS = 24
private const val ROUNDS = 300_000
private const val ID_BYTES = 16
private const val KEY_BYTES = 32

private val dictionary by lazy { WORDS.toSet() }
private val joined = Regex("(?<![\\p{L}-])\\p{L}+-\\p{L}+-\\p{L}+(?![\\p{L}-])")
private val separators = Regex("[\\s,.*-]+")

/**
 * Tres palabras que permiten entrar a una lista, como «pesca-lapiz-tortuga». Son más de mil millones
 * de combinaciones: no se pueden probar todas contra el servidor en el día que duran.
 *
 * De las palabras salen dos cosas, a propósito lentas de calcular: [id], el lugar del servidor donde
 * está la invitación, y [wrapping], que descifra la clave de la lista guardada ahí. Las palabras no
 * se suben. Tardan en calcularse, así que no hay que pedirlos desde la pantalla.
 */
data class Invitation(val words: String) {
    private val derived by lazy {
        val spec = PBEKeySpec(words.toCharArray(), "lista-domestica/invitacion".toByteArray(), ROUNDS, (ID_BYTES + KEY_BYTES) * 8)
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            .joinToString("") { "%02x".format(it) }
    }
    val id: String get() = derived.take(ID_BYTES * 2)
    val wrapping: ListKey get() = ListKey(derived.drop(ID_BYTES * 2))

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
