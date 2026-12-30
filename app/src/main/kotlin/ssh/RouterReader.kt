package io.github.abdelrahmanzaher74.showrun.ssh

import io.github.abdelrahmanzaher74.showrun.core.HostKey
import io.github.abdelrahmanzaher74.showrun.core.RouterInterface
import io.github.abdelrahmanzaher74.showrun.core.RouterVersion

/** Everything needed to reach one router. */
class Target(
    val host: String,
    val port: Int,
    val username: String,
    val password: String,
    val enablePassword: String?,
    val oldEncryption: Boolean,
    val trustedKey: HostKey?,
)

class Reading(val version: RouterVersion, val interfaces: List<RouterInterface>, val config: String)

/** Reads a router and changes nothing. Throws [io.github.abdelrahmanzaher74.showrun.data.ReadFailed]. */
interface RouterReader {
    suspend fun read(target: Target): Reading
}
