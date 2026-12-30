package io.github.abdelrahmanzaher74.showrun.data

import io.github.abdelrahmanzaher74.showrun.core.Finding
import io.github.abdelrahmanzaher74.showrun.core.HostKey
import io.github.abdelrahmanzaher74.showrun.core.RouterInterface
import io.github.abdelrahmanzaher74.showrun.core.Tally
import java.time.Instant

/** Why a read failed. The screens turn each one into words and a next step. */
enum class Problem { NO_ANSWER, OLD_ENCRYPTION, KEY_UNKNOWN, KEY_CHANGED, WRONG_LOGIN, NEEDS_ENABLE, WRONG_ENABLE, REFUSED, OTHER }

class ReadFailed(val problem: Problem, val detail: String? = null, val offeredKey: HostKey? = null, cause: Throwable? = null) :
    Exception("$problem ${detail.orEmpty()}", cause)

/** A router as the screens see it. It never carries the password. */
data class Router(
    val id: Long,
    val name: String,
    val host: String,
    val port: Int,
    val username: String,
    val oldEncryption: Boolean,
    val demo: Boolean,
    val model: String?,
    val ios: String?,
    val uptime: String?,
    val readAt: Instant?,
    val problem: Problem?,
    val problemDetail: String?,
    val interfaces: List<RouterInterface>,
    val backups: List<Backup>,
    val trustedKey: HostKey?,
    val trustedAt: Instant?,
    val offeredKey: HostKey?,
) {
    val tally: Tally? get() = backups.firstOrNull()?.tally
    val ports: List<RouterInterface> get() = interfaces.filter { it.isPort }
}

data class Backup(val id: Long, val takenAt: Instant, val tally: Tally, val added: Int, val removed: Int, val isFirst: Boolean)

/** The findings of the newest backup. */
data class SecurityCheck(val backupId: Long, val findings: List<Finding>)

/** What the user types. [password] is null when an existing router keeps the one it has. */
data class Login(
    val name: String,
    val host: String,
    val port: Int,
    val username: String,
    val password: String?,
    val enablePassword: String?,
    val oldEncryption: Boolean,
)
