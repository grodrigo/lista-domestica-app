package ar.com.listadomestica.live

import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

private const val KEY_BYTES = 32
private const val NONCE_BYTES = 12
private const val TAG_BITS = 128
private const val BLOCK = 32

/**
 * Clave de una lista en vivo. La crea quien comparte, viaja dentro de la invitación y nunca se
 * sube al servidor, que solo guarda lo que sale de [seal] y de [itemId].
 *
 * Usa AES-256-GCM y HMAC-SHA256 de la plataforma. De la clave se derivan dos, una por uso.
 */
data class ListKey(val hex: String) {
    init { require(isValid(hex)) }

    private val encryption by lazy { SecretKeySpec(derive("cifrado"), "AES") }
    private val identifiers by lazy { derive("identificadores") }

    /**
     * Cifra [text]. [context] dice de qué dato se trata y se verifica al abrir: así el servidor
     * no puede hacer pasar un dato por otro. El relleno disimula el largo.
     */
    fun seal(context: String, text: String): ByteArray {
        val nonce = ByteArray(NONCE_BYTES).also(random::nextBytes)
        val cipher = cipher(Cipher.ENCRYPT_MODE, nonce, context)
        return nonce + cipher.doFinal(pad(text.toByteArray()))
    }

    /** Null si no se cifró con esta clave, para este [context], o si fue alterado. */
    fun open(context: String, sealed: ByteArray): String? {
        if (sealed.size <= NONCE_BYTES) return null
        return try {
            val cipher = cipher(Cipher.DECRYPT_MODE, sealed.copyOf(NONCE_BYTES), context)
            unpad(cipher.doFinal(sealed, NONCE_BYTES, sealed.size - NONCE_BYTES))
        } catch (e: GeneralSecurityException) {
            null
        }
    }

    /**
     * Identificador de un artículo según su nombre: igual en todos los teléfonos de la lista, para
     * que dos altas de «Pan» sean la misma. Sin la clave no se puede probar nombres hasta acertar.
     */
    fun itemId(nameKey: String): String = hmac(identifiers, nameKey).copyOf(16).toHex()

    private fun derive(use: String) = hmac(hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray(), use)

    private fun cipher(mode: Int, nonce: ByteArray, context: String) =
        Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, encryption, GCMParameterSpec(TAG_BITS, nonce))
            updateAAD(context.toByteArray())
        }

    /** Que no aparezca en registros ni en mensajes de error. */
    override fun toString() = "ListKey(oculta)"

    companion object {
        private val random = SecureRandom()
        private val format = Regex("[0-9a-f]{${KEY_BYTES * 2}}")

        fun isValid(hex: String) = format.matches(hex)
        fun create() = ListKey(ByteArray(KEY_BYTES).also(random::nextBytes).toHex())

        private fun hmac(key: ByteArray, text: String): ByteArray =
            Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(key, "HmacSHA256")) }.doFinal(text.toByteArray())

        private fun ByteArray.toHex() = joinToString("") { "%02x".format(it) }

        /** Largo real en cuatro bytes, el texto y ceros hasta completar un bloque. */
        private fun pad(text: ByteArray): ByteArray {
            val size = (Int.SIZE_BYTES + text.size + BLOCK - 1) / BLOCK * BLOCK
            return ByteBuffer.allocate(size).putInt(text.size).put(text).array()
        }

        private fun unpad(padded: ByteArray): String? {
            if (padded.size < Int.SIZE_BYTES) return null
            val size = ByteBuffer.wrap(padded).int
            if (size !in 0..padded.size - Int.SIZE_BYTES) return null
            return String(padded, Int.SIZE_BYTES, size)
        }
    }
}
