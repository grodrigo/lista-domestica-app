package ar.com.listadomestica.live

import java.security.SecureRandom

// Sin 0/O ni 1/I/L, que se confunden al leer.
private const val ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"
private const val LENGTH = 10
private val inMessage = Regex("(?<![A-Za-z0-9])([A-Za-z0-9]{20})-([$ALPHABET]{$LENGTH})-([0-9a-f]{64})(?![A-Za-z0-9])")

fun newInviteCode(random: SecureRandom = SecureRandom()): String =
    String(CharArray(LENGTH) { ALPHABET[random.nextInt(ALPHABET.length)] })

/**
 * Lo que se le manda a quien se invita. [listId] dice qué lista es (y permite identificarla si alguien
 * la denuncia); [code] se presenta al servidor para poder entrar;
 * [key] descifra la lista y no sale de los teléfonos.
 */
data class Invitation(val listId: String, val code: String, val key: ListKey) {
    val token get() = "$listId-$code-${key.hex}"

    fun message(listName: String): String =
        "Te invito a mi lista «$listName» en Lista Doméstica.\n" +
            "Copiá este mensaje entero, abrí la app, tocá ⋮, «Unirme a una lista» y pegalo.\n\n" +
            "$token\n\nVale por 48 horas. No lo reenvíes: quien lo tenga puede ver la lista."

    override fun toString() = "Invitation(oculta)"

    companion object {
        /** Encuentra la invitación dentro del mensaje. Null si no hay ninguna completa. */
        fun parse(text: String): Invitation? = inMessage.find(text)?.let { match ->
            Invitation(match.groupValues[1], match.groupValues[2], ListKey(match.groupValues[3]))
        }
    }
}
