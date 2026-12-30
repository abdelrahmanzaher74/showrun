package io.github.abdelrahmanzaher74.showrun.core

/** Order matters: the most serious level comes first. */
enum class Level { HIGH, MEDIUM, LOW }

/**
 * One problem in a config.
 *
 * [level], [where], [problem] and [fix] are the same words that router-config-audit prints.
 * [evidence] holds the config lines that caused the finding, and [commands] is the fix as lines to paste.
 */
data class Finding(
    val rule: Rule,
    val level: Level,
    val where: String,
    val problem: String,
    val fix: String,
    val evidence: List<String> = emptyList(),
    val commands: List<String> = emptyList(),
)

data class Tally(val high: Int = 0, val medium: Int = 0, val low: Int = 0) {
    val total get() = high + medium + low
}

fun List<Finding>.tally() = Tally(
    high = count { it.level == Level.HIGH },
    medium = count { it.level == Level.MEDIUM },
    low = count { it.level == Level.LOW },
)

/** Finds common security mistakes in a saved IOS config. A clean result does not prove that a router is safe. */
object Audit {

    fun run(configText: String): List<Finding> = run(IosConfig.parse(configText))

    fun run(config: IosConfig): List<Finding> =
        CHECKS.flatMap { check -> buildList { check(config) } }.sortedBy { it.level }

    private val CHECKS: List<MutableList<Finding>.(IosConfig) -> Unit> = listOf(
        { passwords(it) }, { remoteAccess(it) }, { services(it) }, { routing(it) }, { vpn(it) },
    )

    private fun MutableList<Finding>.passwords(config: IosConfig) {
        val enablePassword = config.lines(Regex("enable password "))
        if (enablePassword.isNotEmpty()) {
            this += Finding(
                Rule.ENABLE_PASSWORD, Level.HIGH, GLOBAL, "'enable password' is readable or easy to reverse",
                "no enable password, then: enable secret <password>",
                enablePassword, listOf("no enable password", "enable secret <password>"),
            )
        } else if (!config.has(Regex("enable secret "))) {
            this += Finding(
                Rule.NO_ENABLE_SECRET, Level.MEDIUM, GLOBAL, "No enable secret is set", "enable secret <password>",
                commands = listOf("enable secret <password>"),
            )
        }
        for (line in config.lines(Regex("username \\S+ .*\\bpassword "))) {
            val user = line.split(WHITESPACE)[1]
            this += Finding(
                Rule.USER_PASSWORD, Level.HIGH, "username $user", "The password is stored in a readable or reversible form",
                "username $user secret <password>",
                listOf(line), listOf("no username $user", "username $user privilege 15 secret <password>"),
            )
        }
        if (!config.has(Regex("service password-encryption"))) {
            this += Finding(
                Rule.PLAIN_PASSWORDS, Level.LOW, GLOBAL, "Other passwords show as plain text in the config",
                "service password-encryption", commands = listOf("service password-encryption"),
            )
        }
    }

    private fun MutableList<Finding>.remoteAccess(config: IosConfig) {
        var sshUsed = false
        for (section in config.sections(Regex("line vty"))) {
            val header = section.header
            val transport = section.child(Regex("transport input "))
            val methods = transport?.split(WHITESPACE)?.drop(2) ?: listOf("all")
            if (methods == listOf("none")) continue
            if ("ssh" in methods || "all" in methods) sshUsed = true
            if (transport == null) {
                this += Finding(
                    Rule.TELNET, Level.HIGH, header, "No 'transport input' line, so many IOS versions accept Telnet",
                    "transport input ssh", listOf(header), under(header, "transport input ssh"),
                )
            } else if ("telnet" in methods || "all" in methods) {
                this += Finding(
                    Rule.TELNET, Level.HIGH, header, "Telnet is allowed, and it sends passwords as plain text",
                    "transport input ssh", under(header, transport), under(header, "transport input ssh"),
                )
            }
            section.child(Regex("no login$"))?.let {
                this += Finding(
                    Rule.NO_LOGIN, Level.HIGH, header, "Anyone can log in without a password", "login local",
                    under(header, it), under(header, "login local"),
                )
            }
            if (section.child(Regex("access-class \\S+ in")) == null) {
                this += Finding(
                    Rule.NO_ACCESS_CLASS, Level.MEDIUM, header, "Any address may try to log in", "access-class <acl> in",
                    listOf(header), under(header, "access-class <acl> in"),
                )
            }
        }
        if (sshUsed && !config.has(Regex("ip ssh version 2"))) {
            this += Finding(
                Rule.SSH_VERSION_1, Level.MEDIUM, GLOBAL, "SSH version 1 may still be accepted", "ip ssh version 2",
                commands = listOf("ip ssh version 2"),
            )
        }
        for (section in config.sections(Regex("line (con|vty)"))) {
            if (section.child(Regex("transport input none$")) != null) continue
            section.child(Regex("(exec-timeout 0 0|no exec-timeout)$"))?.let {
                this += Finding(
                    Rule.NO_TIMEOUT, Level.LOW, section.header, "An idle session never closes", "exec-timeout 10 0",
                    under(section.header, it), under(section.header, "exec-timeout 10 0"),
                )
            }
        }
    }

    private fun MutableList<Finding>.services(config: IosConfig) {
        config.lines(Regex("ip http server")).firstOrNull()?.let {
            this += Finding(
                Rule.HTTP_SERVER, Level.MEDIUM, GLOBAL, "The web page of the router uses plain HTTP", "no ip http server",
                listOf(it), listOf("no ip http server"),
            )
        }
        for (line in config.lines(Regex("snmp-server community "))) {
            val parts = line.replace(Regex(" view \\S+"), "").split(WHITESPACE)
            val name = parts.getOrElse(2) { "" }
            val rest = parts.drop(3).map { it.uppercase() }
            val replace = listOf("no snmp-server community $name", "snmp-server community <name> RO <acl>")
            if (name.lowercase() in setOf("public", "private")) {
                this += Finding(
                    Rule.SNMP_KNOWN_NAME, Level.HIGH, SNMP, "The well-known community '$name' is in use",
                    "Use SNMPv3, or another name with an ACL", listOf(line), replace,
                )
            }
            if ("RW" in rest) {
                this += Finding(
                    Rule.SNMP_WRITE, Level.HIGH, SNMP, "A community can change the config", "Use RO, or SNMPv3",
                    listOf(line), replace,
                )
            }
            if (rest.none { it != "RO" && it != "RW" }) {
                this += Finding(
                    Rule.SNMP_NO_ACL, Level.MEDIUM, SNMP, "A community has no access list",
                    "snmp-server community <name> RO <acl>", listOf(line), listOf("snmp-server community <name> RO <acl>"),
                )
            }
        }
        if (!config.has(Regex("ntp server "))) {
            this += Finding(
                Rule.NO_TIME_SERVER, Level.LOW, GLOBAL, "No time server, so log times cannot be trusted",
                "ntp server <address>", commands = listOf("ntp server <address>"),
            )
        }
        if (!config.has(Regex("logging (host )?\\d"))) {
            this += Finding(
                Rule.NO_LOG_SERVER, Level.LOW, GLOBAL, "Logs are not sent to a server", "logging host <address>",
                commands = listOf("logging host <address>"),
            )
        }
    }

    private fun MutableList<Finding>.routing(config: IosConfig) {
        val byInterface = config.sections(Regex("interface ")).any { it.child(Regex("ip ospf authentication")) != null }
        for (section in config.sections(Regex("router ospf"))) {
            if (byInterface || section.child(Regex("area \\S+ authentication")) != null) continue
            this += Finding(
                Rule.OSPF_OPEN, Level.MEDIUM, section.header, "Any router on the link can join and send routes",
                "ip ospf authentication message-digest", listOf(section.header),
                under("interface <name>", "ip ospf authentication message-digest", "ip ospf message-digest-key 1 md5 <key>"),
            )
        }
    }

    private fun MutableList<Finding>.vpn(config: IosConfig) {
        for (section in config.sections(Regex("crypto isakmp policy"))) {
            // IOS hides default values, and the old defaults are weak
            val encryption = section.child(Regex("encr")) ?: "encryption des (default)"
            val digest = section.child(Regex("hash")) ?: "hash sha (default)"
            val group = section.child(Regex("group")) ?: "group 1 (default)"
            val weak = buildList {
                if (Regex("\\b3?des\\b").containsMatchIn(encryption)) add(encryption)
                if (Regex("\\bmd5\\b").containsMatchIn(digest)) add(digest)
                if (Regex("group [125]\\b").containsMatchIn(group)) add(group)
            }
            if (weak.isNotEmpty()) {
                this += Finding(
                    Rule.WEAK_IKE, Level.HIGH, section.header, "Weak settings: " + weak.joinToString(", "),
                    "encryption aes 256, hash sha256, group 14",
                    listOf(section.header) + weak.map { " $it" },
                    under(section.header, "encryption aes 256", "hash sha256", "group 14"),
                )
            }
        }
        for (line in config.lines(Regex("crypto ipsec transform-set "))) {
            val parts = line.split(WHITESPACE)
            val weak = parts.drop(4).filter { it in WEAK_TRANSFORMS }
            if (weak.isNotEmpty()) {
                val name = parts[3]
                this += Finding(
                    Rule.WEAK_IPSEC, Level.HIGH, "transform-set $name", "Weak settings: " + weak.joinToString(", "),
                    "esp-aes 256 esp-sha256-hmac", listOf(line),
                    listOf("crypto ipsec transform-set $name esp-aes 256 esp-sha256-hmac"),
                )
            }
        }
    }

    private fun under(header: String, vararg children: String) = listOf(header) + children.map { " $it" }

    private const val GLOBAL = "global"
    private const val SNMP = "SNMP"
    private val WEAK_TRANSFORMS = setOf("esp-des", "esp-3des", "esp-md5-hmac", "esp-null", "ah-md5-hmac")
}
