package io.github.abdelrahmanzaher74.showrun.ssh

import com.jcraft.jsch.ChannelShell
import com.jcraft.jsch.HostKeyRepository
import com.jcraft.jsch.JSch
import com.jcraft.jsch.JSchAlgoNegoFailException
import com.jcraft.jsch.JSchChangedHostKeyException
import com.jcraft.jsch.JSchException
import com.jcraft.jsch.JSchUnknownHostKeyException
import com.jcraft.jsch.Session
import com.jcraft.jsch.UserInfo
import io.github.abdelrahmanzaher74.showrun.core.CommandRefused
import io.github.abdelrahmanzaher74.showrun.core.HostKey
import io.github.abdelrahmanzaher74.showrun.core.IosConfig
import io.github.abdelrahmanzaher74.showrun.core.IosShell
import io.github.abdelrahmanzaher74.showrun.core.NeedsEnablePassword
import io.github.abdelrahmanzaher74.showrun.core.ReadCommand
import io.github.abdelrahmanzaher74.showrun.core.WrongEnablePassword
import io.github.abdelrahmanzaher74.showrun.core.parseInterfaces
import io.github.abdelrahmanzaher74.showrun.core.parseShowVersion
import io.github.abdelrahmanzaher74.showrun.data.Problem
import io.github.abdelrahmanzaher74.showrun.data.ReadFailed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import java.io.IOException
import javax.inject.Inject

class SshRouterReader @Inject constructor() : RouterReader {

    override suspend fun read(target: Target): Reading = runInterruptible(Dispatchers.IO) {
        val seen = SeenKey(target.trustedKey)
        try {
            val session = open(target, seen)
            try {
                session.connect(CONNECT_TIMEOUT_MILLIS)
                readAll(session, target)
            } finally {
                session.disconnect()
            }
        } catch (e: JSchException) {
            throw explain(e, seen)
        } catch (e: NeedsEnablePassword) {
            throw ReadFailed(Problem.NEEDS_ENABLE, cause = e)
        } catch (e: WrongEnablePassword) {
            throw ReadFailed(Problem.WRONG_ENABLE, cause = e)
        } catch (e: CommandRefused) {
            throw ReadFailed(Problem.REFUSED, "${e.command.text}: ${e.answer}", cause = e)
        } catch (e: IOException) {
            throw ReadFailed(Problem.NO_ANSWER, e.message, cause = e)
        }
    }

    private fun open(target: Target, seen: SeenKey): Session {
        val jsch = JSch().apply { hostKeyRepository = seen }
        return jsch.getSession(target.username, target.host, target.port).apply {
            setPassword(target.password.toByteArray())
            // "yes" means: stop before the login when the key is not the trusted one, so no password is sent
            setConfig("StrictHostKeyChecking", "yes")
            setConfig("PreferredAuthentications", "password,keyboard-interactive")
            if (target.oldEncryption) allowOldEncryption(this)
        }
    }

    private fun readAll(session: Session, target: Target): Reading {
        val channel = session.openChannel("shell") as ChannelShell
        channel.setPtyType("vt100", 200, 1000, 0, 0)
        val input = channel.inputStream
        val output = channel.outputStream
        channel.connect(CONNECT_TIMEOUT_MILLIS)
        val shell = IosShell(input, output).apply { open(target.enablePassword) }
        val version = parseShowVersion(shell.run(ReadCommand.VERSION))
        val interfaces = shell.run(ReadCommand.INTERFACES)
        val config = shell.run(ReadCommand.CONFIG)
        return Reading(version, parseInterfaces(interfaces, IosConfig.parse(config).descriptions()), config)
    }

    private fun explain(e: JSchException, seen: SeenKey): ReadFailed = when {
        e is JSchAlgoNegoFailException -> ReadFailed(Problem.OLD_ENCRYPTION, algorithmsIn(e.serverProposal), cause = e)
        e is JSchChangedHostKeyException -> ReadFailed(Problem.KEY_CHANGED, offeredKey = seen.offered, cause = e)
        e is JSchUnknownHostKeyException -> ReadFailed(Problem.KEY_UNKNOWN, offeredKey = seen.offered, cause = e)
        e.message.orEmpty().startsWith("Auth") || "Too many authentication failures" in e.message.orEmpty() ->
            ReadFailed(Problem.WRONG_LOGIN, cause = e)
        e.cause is IOException || "timeout" in e.message.orEmpty() || "socket" in e.message.orEmpty() ->
            ReadFailed(Problem.NO_ANSWER, e.message, cause = e)
        else -> ReadFailed(Problem.OTHER, e.message, cause = e)
    }

    /** Some servers add signs to the list that are not algorithms, and mean nothing to the reader. */
    private fun algorithmsIn(offer: String) = offer.split(",").filterNot { it.startsWith("ext-info") || it.startsWith("kex-strict") }.joinToString(",")

    /** What old IOS versions offer. Added after the modern choices, for one session only. */
    private fun allowOldEncryption(session: Session) {
        for ((setting, old) in OLD) session.setConfig(setting, session.getConfig(setting) + "," + old)
    }

    private companion object {
        const val CONNECT_TIMEOUT_MILLIS = 15_000
        const val OLD_CIPHERS = "aes256-cbc,aes192-cbc,aes128-cbc,3des-cbc"
        const val OLD_MACS = "hmac-sha1,hmac-sha1-96,hmac-md5"
        val OLD = mapOf(
            "kex" to "diffie-hellman-group14-sha1,diffie-hellman-group-exchange-sha1,diffie-hellman-group1-sha1",
            "server_host_key" to "ssh-rsa",
            "cipher.s2c" to OLD_CIPHERS,
            "cipher.c2s" to OLD_CIPHERS,
            "mac.s2c" to OLD_MACS,
            "mac.c2s" to OLD_MACS,
        )
    }
}

/** Knows one key: the trusted key of the router that is being read. Remembers what the router offered. */
private class SeenKey(private val trusted: HostKey?) : HostKeyRepository {
    var offered: HostKey? = null
        private set

    override fun check(host: String, key: ByteArray): Int {
        val now = HostKey(key).also { offered = it }
        return when (trusted) {
            null -> HostKeyRepository.NOT_INCLUDED
            now -> HostKeyRepository.OK
            else -> HostKeyRepository.CHANGED
        }
    }

    override fun add(hostkey: com.jcraft.jsch.HostKey, ui: UserInfo?) = Unit
    override fun remove(host: String?, type: String?) = Unit
    override fun remove(host: String?, type: String?, key: ByteArray?) = Unit
    override fun getKnownHostsRepositoryID() = "router"
    override fun getHostKey(): Array<com.jcraft.jsch.HostKey> = emptyArray()
    override fun getHostKey(host: String?, type: String?): Array<com.jcraft.jsch.HostKey> = emptyArray()
}
