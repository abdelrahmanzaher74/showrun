package io.github.abdelrahmanzaher74.showrun.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream

class IosShellTest {

    /** A pretend IOS command line: it repeats each line and sends the answer in small pieces, like a slow router. */
    private class FakeRouter(greeting: String, private val answers: Map<String, String>, private val silent: Boolean = false) {
        private val pending = ArrayDeque<Byte>()
        val received = mutableListOf<String>()

        init { say(greeting) }

        private fun say(text: String) { text.replace("\n", "\r\n").toByteArray().forEach { pending.addLast(it) } }

        val input = object : InputStream() {
            override fun available() = minOf(pending.size, 7)
            override fun read(): Int = pending.removeFirst().toInt() and 0xff
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                val count = minOf(len, available())
                repeat(count) { b[off + it] = pending.removeFirst() }
                return count
            }
        }
        val output: OutputStream = object : ByteArrayOutputStream() {
            override fun flush() {
                val line = toString().trim()
                reset()
                received += line
                if (!silent) say(answers[line] ?: "$line\nR1#")
            }
        }

        fun shell() = IosShell(input, output, timeoutMillis = 600)
    }

    @Test
    fun `returns the answer without the command and the prompt`() {
        val router = FakeRouter("\nR1#", mapOf("show version" to "show version\nCisco IOS\nR1 uptime is 1 minute\n\nR1#"))
        val shell = router.shell().apply { open(null) }
        assertEquals("Cisco IOS\nR1 uptime is 1 minute\n\n", shell.run(ReadCommand.VERSION))
        assertEquals(listOf("terminal length 0", "show version"), router.received)
    }

    @Test
    fun `a banner that looks like a prompt does not confuse it`() {
        val router = FakeRouter("Welcome#\nKeep out\nR1#", mapOf("show version" to "show version\nCisco IOS\nR1#"))
        assertEquals("Cisco IOS\n", router.shell().apply { open(null) }.run(ReadCommand.VERSION))
    }

    @Test
    fun `asks for more rights when the user starts without them`() {
        val router = FakeRouter("\nR1>", mapOf("enable" to "enable\nPassword: ", "lab-secret" to "\nR1#"))
        router.shell().open("lab-secret")
        assertEquals(listOf("enable", "lab-secret", "terminal length 0"), router.received)
    }

    @Test
    fun `says when an enable password is needed or wrong`() {
        val answers = mapOf("enable" to "enable\nPassword: ", "wrong" to "\nPassword: ")
        assertThrows(NeedsEnablePassword::class.java) { FakeRouter("\nR1>", answers).shell().open(null) }
        assertThrows(WrongEnablePassword::class.java) { FakeRouter("\nR1>", answers).shell().open("wrong") }
        val refused = mapOf("enable" to "enable\n% Error in authentication.\n\nR1>")
        assertThrows(NeedsEnablePassword::class.java) { FakeRouter("\nR1>", refused).shell().open(null) }
    }

    @Test
    fun `reports a refused command`() {
        val router = FakeRouter("\nR1#", mapOf("show running-config" to "show running-config\n                ^\n% Invalid input detected at '^' marker.\n\nR1#"))
        val error = assertThrows(CommandRefused::class.java) { router.shell().apply { open(null) }.run(ReadCommand.CONFIG) }
        assertEquals("Invalid input detected at '^' marker.", error.answer)
    }

    @Test
    fun `gives up on a router that stops answering`() {
        assertThrows(RouterSilent::class.java) { FakeRouter("\nR1#", emptyMap(), silent = true).shell().open(null) }
    }
}
