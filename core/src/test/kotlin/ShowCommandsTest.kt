package io.github.abdelrahmanzaher74.showrun.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShowCommandsTest {

    @Test
    fun `reads show version of two IOS versions`() {
        assertEquals(RouterVersion("3725", "12.4(15)T14", "4 minutes"), parseShowVersion(resource("show/hq-version.txt")))
        assertEquals(RouterVersion("7206VXR", "15.3(3)XB12", "1 minute"), parseShowVersion(resource("show/r1-version.txt")))
    }

    @Test
    fun `unknown output gives empty fields, not a crash`() {
        assertEquals(RouterVersion(null, null, null), parseShowVersion("something else"))
    }

    @Test
    fun `reads the ports with their descriptions`() {
        val config = IosConfig.parse(resource("configs/hq.cfg"))
        val ports = parseInterfaces(resource("show/hq-interfaces.txt"), config.descriptions())
        assertEquals(listOf(PortState.UP, PortState.SHUT, PortState.UP, PortState.UP, PortState.UP), ports.map { it.state })
        assertEquals(RouterInterface("FastEthernet0/1", "10.0.12.1", PortState.SHUT, "Main link to BR1"), ports[1])
        assertEquals(listOf("0/0", "0/1", "1/0"), ports.filter { it.isPort }.map { it.number })
        assertEquals("Fa0/1", ports[1].shortName)
    }

    @Test
    fun `a port can be down without being shut`() {
        val line = "GigabitEthernet0/2     unassigned      YES unset  down                  down"
        assertEquals(RouterInterface("GigabitEthernet0/2", null, PortState.DOWN), parseInterfaces(line).single())
        assertEquals(PortState.DOWN, parseInterfaces("Serial0/0/0  10.0.0.1  YES manual up   down").single().state)
    }

    @Test
    fun `subinterfaces and loopbacks have no socket`() {
        fun port(name: String) = RouterInterface(name, null, PortState.UP).isPort
        assertTrue(port("GigabitEthernet0/0/1"))
        assertTrue(port("Serial0/0/0"))
        assertFalse(port("FastEthernet0/0.10"))
        assertFalse(port("Loopback0"))
        assertFalse(port("Vlan99"))
    }
}
