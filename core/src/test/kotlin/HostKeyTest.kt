package io.github.abdelrahmanzaher74.showrun.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.security.KeyFactory
import java.security.interfaces.RSAPublicKey
import java.security.spec.X509EncodedKeySpec

class HostKeyTest {
    /** The words that `show crypto key mypubkey rsa` printed on the lab router HQ. */
    private val printed = resource("show/hq-key-data.txt").split(Regex("\\s+")).filter { it.isNotEmpty() }

    private val key = run {
        val bytes = printed.joinToString("").chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        val rsa = KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(bytes)) as RSAPublicKey
        val out = ByteArrayOutputStream()
        DataOutputStream(out).run {
            for (field in listOf("ssh-rsa".toByteArray(), rsa.publicExponent.toByteArray(), rsa.modulus.toByteArray())) {
                writeInt(field.size)
                write(field)
            }
        }
        HostKey(out.toByteArray())
    }

    /** The fingerprint is the one an SSH client showed for the same router. */
    @Test
    fun `the printed key and the fingerprint belong to the same router`() {
        assertEquals("ssh-rsa", key.type)
        assertEquals("SHA256:/TibyCQGLOtebEzuEXTEwODH0Rp3O+oMXXifNTOWHhs", key.fingerprint)
        assertEquals(printed, key.asRouterPrintsIt())
    }

    @Test
    fun `another key is not equal`() {
        assertNotEquals(key, HostKey(key.blob.copyOf().also { it[40] = (it[40] + 1).toByte() }))
        assertEquals(key, HostKey(key.blob.copyOf()))
    }
}
