package io.github.abdelrahmanzaher74.showrun.core

/** What the header of the router page shows. Any part may be missing, because IOS versions differ. */
data class RouterVersion(val model: String?, val ios: String?, val uptime: String?)

private val IOS_VERSION = Regex("\\bVersion ([^,\\s]+)")
private val UPTIME = Regex("^\\S+ uptime is (.+)$", RegexOption.MULTILINE)
private val MODEL = Regex("^cisco (\\S+) .*(?:processor|bytes of memory)", setOf(RegexOption.MULTILINE, RegexOption.IGNORE_CASE))

/** Reads the output of `show version`. */
fun parseShowVersion(output: String): RouterVersion {
    val text = output.replace("\r", "")
    return RouterVersion(
        model = MODEL.find(text)?.groupValues?.get(1),
        ios = IOS_VERSION.find(text)?.groupValues?.get(1),
        uptime = UPTIME.find(text)?.groupValues?.get(1)?.trim(),
    )
}

enum class PortState {
    UP,
    /** The cable or the other side is the problem. */
    DOWN,
    /** Someone typed `shutdown`. */
    SHUT,
}

data class RouterInterface(val name: String, val address: String?, val state: PortState, val description: String? = null) {
    /** False for loopbacks, tunnels, VLANs and subinterfaces: they have no socket on the front of the router. */
    val isPort: Boolean get() = '.' !in name && PORT.matches(name)

    /** The number printed next to the socket, such as `0/1`. */
    val number: String get() = name.dropWhile { !it.isDigit() }

    /** The short name engineers type, such as `Fa0/1`. */
    val shortName: String get() = if (name.length > 2) name.take(2) + number else name

    private companion object {
        val PORT = Regex("(?:\\w*Ethernet|TwentyFiveGigE|HundredGigE|FortyGigE|Serial|ATM|POS)[\\d/]+")
    }
}

private val BRIEF = Regex("^(\\S+)\\s+(\\S+)\\s+(?:YES|NO)\\s+\\S+\\s+(administratively down|\\S+)\\s+(\\S+)\\s*$")

/** Reads the output of `show ip interface brief`. */
fun parseInterfaces(output: String, descriptions: Map<String, String> = emptyMap()): List<RouterInterface> =
    output.replace("\r", "").lineSequence().mapNotNull { BRIEF.find(it) }.map { match ->
        val (name, address, status, protocol) = match.destructured
        RouterInterface(
            name = name,
            address = address.takeUnless { it == "unassigned" },
            state = when {
                status == "administratively down" -> PortState.SHUT
                status == "up" && protocol == "up" -> PortState.UP
                else -> PortState.DOWN
            },
            description = descriptions[name],
        )
    }.toList()
