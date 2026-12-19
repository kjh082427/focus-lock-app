package app.focuslock.settings

import java.security.MessageDigest
import java.security.SecureRandom

object PinHasher {
    private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }

    fun hash(pin: String, salt: String): String =
        hex(MessageDigest.getInstance("SHA-256").digest((salt + pin).toByteArray(Charsets.UTF_8)))

    fun newSalt(): String = hex(ByteArray(16).also { SecureRandom().nextBytes(it) })
}
