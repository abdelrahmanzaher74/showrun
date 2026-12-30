package io.github.abdelrahmanzaher74.showrun.data

import io.github.abdelrahmanzaher74.showrun.core.Audit
import io.github.abdelrahmanzaher74.showrun.core.ConfigDiff
import io.github.abdelrahmanzaher74.showrun.core.HostKey
import io.github.abdelrahmanzaher74.showrun.core.PortState
import io.github.abdelrahmanzaher74.showrun.core.RouterInterface
import io.github.abdelrahmanzaher74.showrun.core.Tally
import io.github.abdelrahmanzaher74.showrun.core.cleanConfig
import io.github.abdelrahmanzaher74.showrun.core.maskSecrets
import io.github.abdelrahmanzaher74.showrun.core.tally
import io.github.abdelrahmanzaher74.showrun.ssh.DemoRouter
import io.github.abdelrahmanzaher74.showrun.ssh.Reading
import io.github.abdelrahmanzaher74.showrun.ssh.RouterReader
import io.github.abdelrahmanzaher74.showrun.ssh.Target
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RouterRepository @Inject constructor(
    private val dao: RouterDao,
    private val vault: Vault,
    private val reader: RouterReader,
    private val demo: DemoRouter,
    private val clock: Clock,
) {
    private val nowReading = MutableStateFlow(emptySet<Long>())

    /** The routers that are being read right now. */
    val reading: StateFlow<Set<Long>> = nowReading.asStateFlow()

    val routers: Flow<List<Router>> = dao.routers().map { rows -> rows.map { it.toRouter() } }

    fun router(id: Long): Flow<Router?> = dao.router(id).map { it?.toRouter() }

    /** Tries the login before anything is saved. Throws [ReadFailed]. */
    suspend fun test(login: Login, trustedKey: HostKey?, id: Long? = null): Reading {
        val saved = id?.let { dao.login(it) }
        return reader.read(login.toTarget(saved, trustedKey))
    }

    /** Saves a router that [test] could read, together with what it read. */
    suspend fun save(login: Login, trustedKey: HostKey, first: Reading, id: Long? = null): Long {
        val saved = id?.let { dao.login(it) }
        val sameKey = saved?.trustedKey?.contentEquals(trustedKey.blob) == true
        val row = RouterRow(
            id = saved?.id ?: 0,
            name = login.name,
            host = login.host,
            port = login.port,
            username = login.username,
            password = login.password?.let { vault.seal(it) } ?: checkNotNull(saved).password,
            enablePassword = login.enablePassword?.let { vault.seal(it) } ?: saved?.enablePassword,
            oldEncryption = login.oldEncryption,
            trustedKey = trustedKey.blob,
            trustedAt = if (sameKey) saved.trustedAt else clock.millis(),
        )
        val savedId = if (saved == null) dao.insert(row) else row.id.also { dao.update(row) }
        store(savedId, first)
        return savedId
    }

    /** Adds the demo router, once. The caller reads it like any other router. */
    suspend fun addDemo(): Long {
        dao.demoId()?.let { return it }
        val row = RouterRow(
            name = "R1", host = "demo", port = 22, username = "admin", password = ByteArray(0), enablePassword = null,
            oldEncryption = false, trustedKey = null, trustedAt = null, demo = true,
        )
        return dao.insert(row)
    }

    /**
     * Reads the router again. Returns the new backup, or null when nothing changed.
     * A failure is saved with the router, so the list can show it, and then thrown.
     */
    suspend fun refresh(id: Long): Backup? {
        val login = dao.login(id) ?: return null
        if (id in nowReading.value) return null
        nowReading.update { it + id }
        try {
            val fresh = if (login.demo) demo.read(alreadyRead = dao.latestBackup(id) != null) else reader.read(login.toTarget())
            return store(id, fresh)
        } catch (e: ReadFailed) {
            val last = dao.reading(id) ?: ReadingRow(id)
            dao.save(last.copy(problem = e.problem, problemDetail = e.detail, offeredKey = e.offeredKey?.blob))
            throw e
        } finally {
            nowReading.update { it - id }
        }
    }

    /** One router that does not answer must not stop the others. */
    suspend fun refreshAll() = coroutineScope {
        val atOnce = Semaphore(READS_AT_ONCE)
        dao.routers().first().map { row ->
            async { atOnce.withPermit { runCatchingRead { refresh(row.router.id) } } }
        }.awaitAll()
        Unit
    }

    suspend fun trust(id: Long, key: HostKey) = dao.trust(id, key.blob, clock.millis())

    suspend fun delete(id: Long) = dao.delete(id)

    suspend fun securityCheck(routerId: Long): SecurityCheck? =
        dao.latestBackup(routerId)?.let { SecurityCheck(it.id, Audit.run(vault.openText(it.config))) }

    /** What changed in this backup since the one before it, or null for the first one. */
    suspend fun changes(backupId: Long): ConfigDiff? {
        val backup = dao.backup(backupId) ?: return null
        val before = dao.backupBefore(backup.routerId, backupId) ?: return null
        return ConfigDiff.between(vault.openText(before.config), vault.openText(backup.config))
    }

    suspend fun configWithoutSecrets(backupId: Long): String? = dao.backup(backupId)?.let { maskSecrets(vault.openText(it.config)) }

    private suspend fun store(id: Long, fresh: Reading): Backup? {
        val config = cleanConfig(fresh.config)
        val last = dao.latestBackup(id)
        val lastConfig = last?.let { vault.openText(it.config) }
        val now = clock.millis()
        val backup = if (config == lastConfig) null else {
            val diff = lastConfig?.let { ConfigDiff.between(it, config) }
            val tally = Audit.run(config).tally()
            BackupRow(
                routerId = id, takenAt = now, config = vault.seal(config),
                high = tally.high, medium = tally.medium, low = tally.low, added = diff?.added ?: 0, removed = diff?.removed ?: 0,
            )
        }
        dao.save(
            ReadingRow(id, fresh.version.model, fresh.version.ios, fresh.version.uptime, readAt = now),
            fresh.interfaces.mapIndexed { i, port -> InterfaceRow(id, port.name, i, port.address, port.state.name, port.description) },
            backup,
        )
        if (backup == null) return null
        val savedId = checkNotNull(dao.latestBackup(id)).id
        return Backup(savedId, Instant.ofEpochMilli(now), Tally(backup.high, backup.medium, backup.low), backup.added, backup.removed, last == null)
    }

    private suspend fun runCatchingRead(read: suspend () -> Unit) = try {
        read()
    } catch (_: ReadFailed) {
        // already saved with the router
    }

    private fun RouterRow.toTarget() = Target(
        host, port, username, vault.openText(password), enablePassword?.let { vault.openText(it) }, oldEncryption, trustedKey?.let(::HostKey),
    )

    private fun Login.toTarget(saved: RouterRow?, trustedKey: HostKey?) = Target(
        host, port, username, password ?: vault.openText(checkNotNull(saved).password),
        enablePassword ?: saved?.enablePassword?.let { vault.openText(it) }, oldEncryption, trustedKey,
    )

    private fun RouterWithState.toRouter(): Router {
        val oldest = backups.minOfOrNull { it.id }
        return Router(
            id = router.id, name = router.name, host = router.host, port = router.port, username = router.username,
            oldEncryption = router.oldEncryption, demo = router.demo,
            model = reading?.model, ios = reading?.ios, uptime = reading?.uptime, readAt = reading?.readAt?.let(Instant::ofEpochMilli),
            problem = reading?.problem, problemDetail = reading?.problemDetail,
            interfaces = interfaces.sortedBy { it.position }.map { RouterInterface(it.name, it.address, PortState.valueOf(it.state), it.description) },
            backups = backups.sortedByDescending { it.id }.map {
                Backup(it.id, Instant.ofEpochMilli(it.takenAt), Tally(it.high, it.medium, it.low), it.added, it.removed, it.id == oldest)
            },
            trustedKey = router.trustedKey?.let(::HostKey), trustedAt = router.trustedAt?.let(Instant::ofEpochMilli),
            offeredKey = reading?.offeredKey?.let(::HostKey),
        )
    }

    private companion object {
        const val READS_AT_ONCE = 4
    }
}
