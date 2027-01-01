package app.leen.data

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlinx.serialization.Serializable

const val PIN_LENGTH = 4

/** The parent PIN is stored only as a salted hash. */
@Serializable
data class PinHash(val salt: String, val hash: String) {

    fun matches(pin: String): Boolean =
        MessageDigest.isEqual(derive(pin, Base64.getDecoder().decode(salt)), Base64.getDecoder().decode(hash))

    companion object {
        fun of(pin: String): PinHash {
            val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
            val encoder = Base64.getEncoder()
            return PinHash(encoder.encodeToString(salt), encoder.encodeToString(derive(pin, salt)))
        }

        private fun derive(pin: String, salt: ByteArray): ByteArray =
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(PBEKeySpec(pin.toCharArray(), salt, 20_000, 256))
                .encoded
    }
}
