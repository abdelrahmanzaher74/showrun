package io.github.abdelrahmanzaher74.showrun.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AuditTest {

    /** The files in `expected` were written by audit.py, so this proves that both tools say the same. */
    @Test
    fun `gives the same findings as the Python tool`() {
        for (name in listOf("weak", "hardened", "r1-before", "r1-after", "hq", "edge")) {
            val found = Audit.run(resource("configs/$name.cfg")).map { listOf(it.level.name, it.where, it.problem, it.fix).joinToString("\t") }
            assertEquals(name, resource("expected/$name.tsv").lines().filter { it.isNotEmpty() }, found)
        }
    }

    @Test
    fun `counts the levels of the real router before and after the fixes`() {
        assertEquals(Tally(2, 5, 4), Audit.run(resource("configs/r1-before.cfg")).tally())
        assertEquals(Tally(0, 0, 3), Audit.run(resource("configs/r1-after.cfg")).tally())
    }

    @Test
    fun `text inside a banner is not config`() {
        val config = IosConfig.parse("hostname A\nbanner motd ^C\nip http server\n^C\nip ssh version 2")
        assertEquals("A", config.hostname)
        assertTrue(config.lines(Regex("ip http server")).isEmpty())
        assertTrue(config.has(Regex("ip ssh version 2")))
    }

    @Test
    fun `a one-line banner does not swallow the lines after it`() {
        assertTrue(IosConfig.parse("banner motd #hello#\nip http server").has(Regex("ip http server")))
    }

    @Test
    fun `the fix can be pasted under the right line`() {
        val telnet = Audit.run(resource("configs/r1-before.cfg")).first { it.rule == Rule.TELNET }
        assertEquals(listOf("line vty 0 4", " transport input telnet ssh"), telnet.evidence)
        assertEquals(listOf("line vty 0 4", " transport input ssh"), telnet.commands)
    }

    @Test
    fun `every finding has something to paste`() {
        for (name in listOf("weak", "r1-before", "hq", "edge")) {
            for (finding in Audit.run(resource("configs/$name.cfg"))) assertTrue(finding.toString(), finding.commands.isNotEmpty())
        }
    }

    @Test
    fun `line without transport input is reported as Telnet`() {
        val found = Audit.run("line vty 0 4\n login local")
        assertEquals("transport input ssh", found.first { it.rule == Rule.TELNET }.fix)
    }

    @Test
    fun `lines closed to the network are left alone`() {
        assertTrue(Audit.run("line vty 0 4\n transport input none").none { it.where.startsWith("line") })
    }

    @Test
    fun `an empty config does not crash`() {
        assertEquals(0, Audit.run("").count { it.level == Level.HIGH })
    }
}

internal fun resource(path: String): String =
    checkNotNull(AuditTest::class.java.classLoader.getResource(path)) { path }.readText()
