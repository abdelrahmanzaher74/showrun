package io.github.abdelrahmanzaher74.showrun

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.abdelrahmanzaher74.showrun.data.KeystoreVault
import io.github.abdelrahmanzaher74.showrun.data.openText
import io.github.abdelrahmanzaher74.showrun.data.seal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith

/** Android Keystore exists only on a device, so this runs there. */
@RunWith(AndroidJUnit4::class)
class VaultTest {
    private val vault = KeystoreVault()

    @Test
    fun opensWhatItSealed() {
        val sealed = vault.seal("lab-password")
        assertEquals("lab-password", vault.openText(sealed))
        assertFalse("lab-password" in String(sealed))
        assertEquals("", vault.openText(vault.seal("")))
    }

    @Test
    fun theSameTextNeverLooksTheSame() = assertFalse(vault.seal("a").contentEquals(vault.seal("a")))

    @Test
    fun refusesTextThatWasTouched() {
        val sealed = vault.seal("lab-password").also { it[it.size - 1] = (it.last() + 1).toByte() }
        assertThrows(Exception::class.java) { vault.open(sealed) }
    }
}
