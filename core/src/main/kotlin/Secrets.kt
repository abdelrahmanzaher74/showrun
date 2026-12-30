package io.github.abdelrahmanzaher74.showrun.core

const val HIDDEN = "<hidden>"

private val SECRET = Regex(
    "((?:\\bsecret|\\bpassword|\\bmd5(?: key-string)?|\\bkey-string|(?<![-\\w])key(?! chain)|" +
        "pre-shared-key(?: local| remote)?|snmp-server community)(?: \\d)?) \\S+",
)
private val SNMP_HOST = Regex("(snmp-server host \\S+) .+")

/** Hides passwords, keys and communities, so the text is safe to show or copy. */
fun maskSecrets(text: String): String =
    text.replace(SNMP_HOST, "$1 $HIDDEN").replace(SECRET, "$1 $HIDDEN")
