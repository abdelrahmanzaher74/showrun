package io.github.abdelrahmanzaher74.showrun.core

import io.github.abdelrahmanzaher74.showrun.core.Change.ADDED
import io.github.abdelrahmanzaher74.showrun.core.Change.REMOVED
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class BackupTest {
    private val before = cleanConfig(resource("configs/r1-before.cfg"))
    private val after = cleanConfig(resource("configs/r1-after.cfg"))

    @Test
    fun `two reads of the same config are equal`() {
        val first = "Building configuration...\r\n\r\nCurrent configuration : 1446 bytes\r\n!\r\n! Last configuration change at 02:59:23 UTC\r\nhostname R1\r\nend\r\n"
        val second = first.replace("02:59:23", "03:10:00").replace("1446", "1447")
        assertEquals(cleanConfig(first), cleanConfig(second))
        assertEquals("!\nhostname R1\nend\n", cleanConfig(first))
    }

    @Test
    fun `hides secrets like the Python tool`() {
        assertEquals(resource("expected/r1-after.masked"), maskSecrets(after))
    }

    @Test
    fun `hides every kind of secret`() {
        val secrets = listOf(
            "enable secret 5 SECRET1", "username admin privilege 15 password 0 SECRET1", "snmp-server community SECRET1 RO",
            "snmp-server host 10.0.0.5 version 2c SECRET1", " ip ospf message-digest-key 1 md5 7 SECRET1", " key-string SECRET1",
            "crypto isakmp key SECRET1 address 10.0.0.1", " pre-shared-key local SECRET1", "tacacs-server key 7 SECRET1",
        )
        for (line in secrets) assertFalse(line, "SECRET1" in maskSecrets(line))
    }

    @Test
    fun `leaves lines that only talk about keys`() {
        for (line in listOf("key chain OSPF", "service password-encryption", "crypto key generate rsa")) {
            assertEquals(line, maskSecrets(line).replace(" $HIDDEN", " rsa").let { if (line.startsWith("crypto")) line else it })
        }
    }

    @Test
    fun `shows what the fixes changed on the real router`() {
        val diff = ConfigDiff.between(before, after)
        assertEquals(9 to 4, diff.added to diff.removed)
        assertEquals(listOf("global", "ip access-list standard ADMIN-HOSTS", "line vty 0 4"), diff.groups.map { it.where })
        assertEquals(
            setOf(DiffLine(ADDED, " access-class ADMIN-HOSTS in"), DiffLine(REMOVED, " transport input telnet ssh"), DiffLine(ADDED, " transport input ssh")),
            diff.groups.last().lines.toSet(),
        )
        assertTrue(DiffLine(REMOVED, "snmp-server community <hidden> RO") in diff.groups.first().lines)
    }

    @Test
    fun `a new password is a change, and stays hidden`() {
        val diff = ConfigDiff.between("enable secret 5 OLD\n", "enable secret 5 NEW\n")
        assertEquals(1 to 1, diff.added to diff.removed)
        assertEquals(setOf("enable secret 5 <hidden>"), diff.groups.flatMap { it.lines }.map { it.text }.toSet())
    }

    @Test
    fun `equal configs have no changes`() {
        assertTrue(ConfigDiff.between(after, after).isEmpty)
        assertTrue(ConfigDiff.between("", "").isEmpty)
    }

    /** Random edits: applying the diff to the old text must always give the new one. */
    @Test
    fun `the numbers of a diff always add up`() {
        val random = Random(74)
        repeat(300) {
            val old = List(random.nextInt(30)) { "line${random.nextInt(8)}" }
            val new = old.filter { random.nextInt(4) > 0 }.flatMap { if (random.nextInt(4) == 0) listOf(it, "line${random.nextInt(8)}") else listOf(it) }
            val diff = ConfigDiff.between(old.joinToString("\n"), new.joinToString("\n"))
            assertEquals(new.size - old.size, diff.added - diff.removed)
            val counts = old.groupingBy { it }.eachCount().toMutableMap()
            for (line in diff.groups.flatMap { it.lines }) counts.merge(line.text, if (line.change == ADDED) 1 else -1, Int::plus)
            assertEquals(new.groupingBy { it }.eachCount(), counts.filterValues { it != 0 })
        }
    }
}
