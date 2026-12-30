package io.github.abdelrahmanzaher74.showrun.core

import java.math.BigInteger
import java.nio.ByteBuffer
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.spec.RSAPublicKeySpec
import java.util.Base64

/** The public key that proves a router is the same one as last time. [blob] is the key as SSH sends it. */
class HostKey(val blob: ByteArray) {
    val type: String get() = String(readField(ByteBuffer.wrap(blob)), Charsets.US_ASCII)

    /** The same form that `ssh` shows on a computer. */
    val fingerprint: String
        get() = "SHA256:" + Base64.getEncoder().withoutPadding().encodeToString(MessageDigest.getInstance("SHA-256").digest(blob))

    /**
     * The key exactly as `show crypto key mypubkey rsa` prints it, or null if it is not an RSA key.
     * Old IOS cannot show a fingerprint, so this is what lets someone compare the two.
     */
    fun asRouterPrintsIt(): List<String>? {
        if (type != "ssh-rsa") return null
        val buffer = ByteBuffer.wrap(blob)
        readField(buffer)
        val exponent = BigInteger(readField(buffer))
        val modulus = BigInteger(readField(buffer))
        val encoded = KeyFactory.getInstance("RSA").generatePublic(RSAPublicKeySpec(modulus, exponent)).encoded
        return encoded.toList().chunked(4).map { word -> word.joinToString("") { "%02X".format(it) } }
    }

    override fun equals(other: Any?) = other is HostKey && blob.contentEquals(other.blob)
    override fun hashCode() = blob.contentHashCode()

    private fun readField(buffer: ByteBuffer) = ByteArray(buffer.int).also { buffer.get(it) }
}
