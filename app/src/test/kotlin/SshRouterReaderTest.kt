package io.github.abdelrahmanzaher74.showrun

import io.github.abdelrahmanzaher74.showrun.core.Audit
import io.github.abdelrahmanzaher74.showrun.core.HostKey
import io.github.abdelrahmanzaher74.showrun.core.PortState
import io.github.abdelrahmanzaher74.showrun.core.ReadCommand
import io.github.abdelrahmanzaher74.showrun.core.tally
import io.github.abdelrahmanzaher74.showrun.data.Problem
import io.github.abdelrahmanzaher74.showrun.data.ReadFailed
import io.github.abdelrahmanzaher74.showrun.fakerouter.FakeRouter
import io.github.abdelrahmanzaher74.showrun.ssh.SshRouterReader
import io.github.abdelrahmanzaher74.showrun.ssh.Target
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.net.ServerSocket

/** The real SSH code against a server that offers only what old IOS offers. */
class SshRouterReaderTest {
    private var router: FakeRouter? = null
    private val reader = SshRouterReader()

    @After fun stop() { router?.close() }

    private fun start(enable: String? = null, modern: Boolean = false) = FakeRouter(password = PASSWORD, enablePassword = enable, modern = modern).start().also { router = it }

    private fun target(port: Int, key: HostKey? = null, old: Boolean = true, password: String = PASSWORD, enable: String? = null) =
        Target("127.0.0.1", port, "admin", password, enable, old, key)

    private fun failure(target: Target): ReadFailed = runBlocking {
        try {
            reader.read(target)
            error("it should have failed")
        } catch (e: ReadFailed) {
            e
        }
    }

    private fun keyOf(router: FakeRouter) = checkNotNull(failure(target(router.port)).offeredKey)

    @Test
    fun `old encryption is refused until the user allows it`() {
        val failure = failure(target(start().port, old = false))
        assertEquals(Problem.OLD_ENCRYPTION, failure.problem)
        assertEquals("diffie-hellman-group1-sha1", failure.detail)
    }

    @Test
    fun `the password is not sent before the key is trusted`() {
        val router = start()
        val failure = failure(target(router.port, password = "wrong too"))
        assertEquals(Problem.KEY_UNKNOWN, failure.problem)
        assertEquals("ssh-rsa", failure.offeredKey?.type)
        assertTrue(router.received.isEmpty())
    }

    @Test
    fun `reads everything, and sends only the four read commands`() = runBlocking {
        val router = start()
        val reading = reader.read(target(router.port, keyOf(router)))
        assertEquals("7206VXR", reading.version.model)
        assertEquals(listOf(PortState.UP, PortState.UP, PortState.SHUT), reading.interfaces.map { it.state })
        assertEquals("Management", reading.interfaces.first().description)
        assertEquals(2, Audit.run(reading.config).tally().high)
        assertEquals(ReadCommand.entries.map { it.text }, router.received.toList())
    }

    @Test
    fun `a changed key stops the login`() {
        val router = start()
        val trusted = keyOf(router)
        router.restartWithNewKey()
        val failure = failure(target(router.port, trusted))
        assertEquals(Problem.KEY_CHANGED, failure.problem)
        assertNotEquals(trusted, failure.offeredKey)
        assertTrue(router.received.isEmpty())
    }

    @Test
    fun `says when the password is wrong`() {
        val router = start()
        assertEquals(Problem.WRONG_LOGIN, failure(target(router.port, keyOf(router), password = "wrong")).problem)
    }

    @Test
    fun `uses the enable password when the user needs it`() = runBlocking {
        val router = start(enable = "lab-enable")
        val key = keyOf(router)
        assertEquals(Problem.NEEDS_ENABLE, failure(target(router.port, key)).problem)
        assertEquals(Problem.WRONG_ENABLE, failure(target(router.port, key, enable = "wrong")).problem)
        assertTrue("hostname R1" in reader.read(target(router.port, key, enable = "lab-enable")).config)
    }

    @Test
    fun `modern routers need no old encryption`() = runBlocking {
        val router = start(modern = true)
        val key = checkNotNull(failure(target(router.port, old = false)).offeredKey)
        assertEquals("15.3(3)XB12", reader.read(target(router.port, key, old = false)).version.ios)
    }

    @Test
    fun `says when nothing answers`() {
        val freePort = ServerSocket(0).use { it.localPort }
        assertEquals(Problem.NO_ANSWER, failure(target(freePort)).problem)
    }

    /** Runs only next to a real router: SHOWRUN_LIVE=host:port:user:file-with-password */
    @Test
    fun `reads a real router`() = runBlocking {
        val live = System.getenv("SHOWRUN_LIVE")
        assumeTrue(live != null)
        val (host, port, user, file) = live.orEmpty().split(":", limit = 4)
        fun live(key: HostKey?, old: Boolean) = Target(host, port.toInt(), user, File(file).readText().trim(), null, old, key)
        assertEquals(Problem.OLD_ENCRYPTION, failure(live(null, old = false)).problem)
        val key = failure(live(null, old = true)).offeredKey
        val reading = reader.read(live(key, old = true))
        println("LIVE ${reading.version} ${reading.interfaces} ${Audit.run(reading.config).tally()} ${key?.fingerprint}")
        assertTrue(reading.interfaces.isNotEmpty())
        assertTrue(reading.config.trimEnd().endsWith("end"))
    }

    private companion object {
        const val PASSWORD = "lab-password"
    }
}
