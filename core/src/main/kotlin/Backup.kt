package io.github.abdelrahmanzaher74.showrun.core

/** Lines that differ on every read, even when nobody changed anything. */
private val NOISE = Regex(
    "(Building configuration|Current configuration|! Last configuration change|" +
        "! NVRAM config last updated|! No configuration change|ntp clock-period)",
)

/** Drops the noise, so two reads of the same config are equal. */
fun cleanConfig(text: String): String =
    text.replace("\r", "").split("\n").map { it.trimEnd() }.filterNot { NOISE.startsLine(it) }
        .joinToString("\n").trim() + "\n"
