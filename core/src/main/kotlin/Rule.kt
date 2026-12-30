package io.github.abdelrahmanzaher74.showrun.core

/** Why each finding matters, and what to watch for before fixing it. */
enum class Rule(val why: String, val careful: String? = null) {
    ENABLE_PASSWORD(
        "The enable password opens every command on the router. This form can be read, or turned back into the password in a second.",
    ),
    NO_ENABLE_SECRET(
        "Without an enable secret, anyone who reaches a console session can get full control.",
    ),
    USER_PASSWORD(
        "Anyone who sees the config, or a backup of it, can read this password. A secret is stored as a hash.",
        "Keep one session open until you have logged in again with the new secret.",
    ),
    PLAIN_PASSWORDS(
        "Someone who looks at your screen or at a backup can read them. This is only light protection, so use secrets where you can.",
    ),
    TELNET(
        "Telnet sends everything in the open, so anyone on the path can read the login.",
        "Check that SSH works first. Telnet stops as soon as you apply this.",
    ),
    NO_LOGIN(
        "The router gives a session to anyone who can reach it.",
        "Make sure a local username exists first, or you will lock yourself out.",
    ),
    NO_ACCESS_CLASS(
        "Attackers can keep guessing passwords from any network. An access list lets only your admin addresses try.",
        "Create the access list first, with your own address in it.",
    ),
    SSH_VERSION_1(
        "SSH version 1 has known weaknesses that let someone on the path tamper with the session.",
    ),
    NO_TIMEOUT(
        "A forgotten session stays open, and the next person who finds it is already logged in.",
    ),
    HTTP_SERVER(
        "The web page asks for the same login as the router, and plain HTTP does not protect it.",
    ),
    SNMP_KNOWN_NAME(
        "The community name works like a password, and this is the first one that scanners try.",
        "Update your monitoring system at the same time, or it will lose the router.",
    ),
    SNMP_WRITE(
        "Whoever knows this name can change the router over SNMP, without a login.",
        "Update your monitoring system at the same time, or it will lose the router.",
    ),
    SNMP_NO_ACL(
        "Any address that knows the name can ask. An access list limits it to your monitoring system.",
    ),
    NO_TIME_SERVER(
        "When something goes wrong, you compare the logs of several devices. That works only if their clocks agree.",
    ),
    NO_LOG_SERVER(
        "Logs kept only on the router are lost when it restarts, and an intruder can clear them.",
    ),
    OSPF_OPEN(
        "Someone who plugs in a router can send false routes and pull traffic to it.",
        "Set it on both ends of the link. The neighbours drop until the two sides match.",
    ),
    WEAK_IKE(
        "These settings are old enough to break, so the VPN keys are not safe with them.",
        "Change both ends together, or the tunnel stays down.",
    ),
    WEAK_IPSEC(
        "The traffic inside the tunnel is protected with ciphers that are no longer considered safe.",
        "Change both ends together, or the tunnel stays down.",
    ),
}
