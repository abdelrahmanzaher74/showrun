package io.github.abdelrahmanzaher74.showrun

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.abdelrahmanzaher74.showrun.core.HostKey
import io.github.abdelrahmanzaher74.showrun.core.PortState
import io.github.abdelrahmanzaher74.showrun.core.Tally
import io.github.abdelrahmanzaher74.showrun.core.parseInterfaces
import io.github.abdelrahmanzaher74.showrun.core.parseShowVersion
import io.github.abdelrahmanzaher74.showrun.data.Login
import io.github.abdelrahmanzaher74.showrun.data.Problem
import io.github.abdelrahmanzaher74.showrun.data.ReadFailed
import io.github.abdelrahmanzaher74.showrun.data.RouterRepository
import io.github.abdelrahmanzaher74.showrun.data.ShowRunDatabase
import io.github.abdelrahmanzaher74.showrun.data.Vault
import io.github.abdelrahmanzaher74.showrun.ssh.DemoRouter
import io.github.abdelrahmanzaher74.showrun.ssh.Reading
import io.github.abdelrahmanzaher74.showrun.ssh.RouterReader
import io.github.abdelrahmanzaher74.showrun.ssh.Target
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class)
class RouterRepositoryTest {
    private val context = ApplicationProvider.getApplicationContext<android.app.Application>()
    private val database = Room.inMemoryDatabaseBuilder(context, ShowRunDatabase::class.java).allowMainThreadQueries().build()
    private val reader = FakeReader()
    private val repository = RouterRepository(database.routers(), FlippingVault, reader, DemoRouter(context), Clock.systemUTC())

    private val key = HostKey(byteArrayOf(0, 0, 0, 7) + "ssh-rsa".toByteArray() + byteArrayOf(1, 2, 3))
    private val otherKey = HostKey(key.blob + 9)
    private val login = Login("HQ", "10.0.0.1", 22, "admin", "lab-password", null, oldEncryption = true)

    @After fun close() = database.close()

    @Test
    fun `the demo router shows a problem, then a change, then nothing new`() = runTest {
        val id = repository.addDemo()
        val first = checkNotNull(repository.refresh(id))
        assertTrue(first.isFirst)
        assertEquals(Tally(2, 5, 4), first.tally)

        val second = checkNotNull(repository.refresh(id))
        assertEquals(Tally(0, 0, 3), second.tally)
        assertEquals(9 to 4, second.added to second.removed)
        assertEquals(9, repository.changes(second.id)?.added)
        assertNull(repository.changes(first.id))

        assertNull(repository.refresh(id))
        val router = checkNotNull(repository.router(id).first())
        assertEquals(2, router.backups.size)
        assertEquals("7206VXR", router.model)
        assertEquals(listOf(PortState.UP, PortState.UP, PortState.SHUT), router.ports.map { it.state })
        assertEquals("Link to HQ", router.ports[1].description)
        assertEquals(id, repository.addDemo())
    }

    @Test
    fun `passwords and configs are not readable in the database`() = runTest {
        val id = repository.save(login, key, reader.answer)
        val row = checkNotNull(database.routers().login(id))
        assertFalse("lab-password" in String(row.password))
        assertFalse("hostname" in String(checkNotNull(database.routers().latestBackup(id)).config))
        repository.refresh(id)
        assertEquals("lab-password", reader.last?.password)
    }

    @Test
    fun `an empty password on edit keeps the old one`() = runTest {
        val id = repository.save(login, key, reader.answer)
        repository.save(login.copy(name = "HQ-2", password = null), key, reader.answer, id)
        repository.refresh(id)
        assertEquals("lab-password", reader.last?.password)
        assertEquals("HQ-2", repository.router(id).first()?.name)
        assertEquals("the backups stay", 1, repository.router(id).first()?.backups?.size)
    }

    @Test
    fun `a failure keeps the last good answer and is shown with the router`() = runTest {
        val id = repository.save(login, key, reader.answer)
        reader.failure = ReadFailed(Problem.KEY_CHANGED, offeredKey = otherKey)
        expectFailure(Problem.KEY_CHANGED) { repository.refresh(id) }

        val router = checkNotNull(repository.router(id).first())
        assertEquals(Problem.KEY_CHANGED, router.problem)
        assertEquals(otherKey, router.offeredKey)
        assertEquals("7206VXR", router.model)
        assertTrue(repository.reading.value.isEmpty())

        reader.failure = null
        repository.trust(id, otherKey)
        repository.refresh(id)
        assertEquals(otherKey, reader.last?.trustedKey)
        assertNull(repository.router(id).first()?.problem)
    }

    @Test
    fun `one router that does not answer does not stop the others`() = runTest {
        val silent = repository.save(login.copy(name = "BR2", host = "silent"), key, reader.answer)
        val fine = repository.save(login, key, reader.answer)
        reader.silentHost = "silent"
        repository.refreshAll()
        assertEquals(Problem.NO_ANSWER, repository.router(silent).first()?.problem)
        assertNull(repository.router(fine).first()?.problem)
    }

    @Test
    fun `deleting a router deletes its backups`() = runTest {
        val id = repository.save(login, key, reader.answer)
        assertNotNull(repository.securityCheck(id))
        repository.delete(id)
        assertNull(repository.router(id).first())
        assertNull(repository.securityCheck(id))
    }

    private suspend fun expectFailure(problem: Problem, block: suspend () -> Unit) {
        try {
            block()
        } catch (e: ReadFailed) {
            assertEquals(problem, e.problem)
            return
        }
        fail("no failure")
    }

    private inner class FakeReader : RouterReader {
        private fun asset(name: String) = context.assets.open("demo/$name").bufferedReader().readText()
        val answer = Reading(parseShowVersion(asset("version.txt")), parseInterfaces(asset("interfaces.txt")), asset("before.cfg"))
        var failure: ReadFailed? = null
        var silentHost: String? = null
        var last: Target? = null

        override suspend fun read(target: Target): Reading {
            last = target
            failure?.let { throw it }
            if (target.host == silentHost) throw ReadFailed(Problem.NO_ANSWER)
            return answer
        }
    }
}

/** Android Keystore does not exist on the computer. The real vault is tested on a phone, in VaultTest. */
object FlippingVault : Vault {
    override fun seal(plain: ByteArray) = plain.map { (it.toInt() xor 0x5A).toByte() }.toByteArray()
    override fun open(sealed: ByteArray) = seal(sealed)
}
