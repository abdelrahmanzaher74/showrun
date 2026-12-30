package io.github.abdelrahmanzaher74.showrun.fakerouter

import org.apache.sshd.common.cipher.BuiltinCiphers
import org.apache.sshd.common.kex.BuiltinDHFactories
import org.apache.sshd.common.mac.BuiltinMacs
import org.apache.sshd.common.signature.BuiltinSignatures
import org.apache.sshd.server.Environment
import org.apache.sshd.server.ExitCallback
import org.apache.sshd.server.ServerBuilder
import org.apache.sshd.server.SshServer
import org.apache.sshd.server.auth.password.PasswordAuthenticator
import org.apache.sshd.server.channel.ChannelSession
import org.apache.sshd.server.command.Command
import org.apache.sshd.common.keyprovider.KeyPairProvider
import org.apache.sshd.server.shell.ShellFactory
import java.io.InputStream
import java.io.OutputStream
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread

/**
 * Behaves like an old Cisco router on SSH: it offers only the algorithms that a real IOS 12.4 router offered in the lab,
 * and answers the four commands the app sends with text from a real IOS 15.3 router. For tests, and for trying the app.
 */
class FakeRouter(
    private val username: String = "admin",
    private val password: String,
    private val enablePassword: String? = null,
    private val modern: Boolean = false,
) : AutoCloseable {
    /** Every line the client sent, except passwords. */
    val received = CopyOnWriteArrayList<String>()

    /** Which config it answers with: weak, or after the fixes. */
    @Volatile var fixed = false

    private var key = newKey()
    private var server = SshServer.setUpDefaultServer()
    val port: Int get() = server.port

    fun start(port: Int = 0, host: String = "127.0.0.1"): FakeRouter {
        server.host = host
        server.port = port
        server.keyPairProvider = KeyPairProvider.wrap(key)
        server.passwordAuthenticator = PasswordAuthenticator { user, given, _ -> user == username && given == password }
        if (!modern) {
            server.keyExchangeFactories = listOf(ServerBuilder.DH2KEX.apply(BuiltinDHFactories.dhg1))
            server.signatureFactories = listOf(BuiltinSignatures.rsa)
            server.cipherFactories = listOf(BuiltinCiphers.aes128cbc, BuiltinCiphers.aes256cbc)
            server.macFactories = listOf(BuiltinMacs.hmacsha1)
        }
        server.shellFactory = ShellFactory { CommandLine() }
        server.start()
        return this
    }

    /** The same address with another key, like a router that was replaced, or someone in the middle. */
    fun restartWithNewKey() {
        val port = server.port
        server.stop(true)
        key = newKey()
        server = SshServer.setUpDefaultServer()
        start(port)
    }

    override fun close() = server.stop(true)

    private fun newKey(): KeyPair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()

    private fun text(name: String) = checkNotNull(FakeRouter::class.java.getResource("/$name")).readText()

    private inner class CommandLine : Command {
        private lateinit var input: InputStream
        private lateinit var output: OutputStream
        private lateinit var exit: ExitCallback
        private var privileged = enablePassword == null

        override fun setInputStream(stream: InputStream) { input = stream }
        override fun setOutputStream(stream: OutputStream) { output = stream }
        override fun setErrorStream(stream: OutputStream) = Unit
        override fun setExitCallback(callback: ExitCallback) { exit = callback }
        override fun destroy(channel: ChannelSession?) = Unit

        override fun start(channel: ChannelSession?, env: Environment?) {
            thread(isDaemon = true) {
                say("\n" + prompt())
                while (true) {
                    val line = readLine(echo = true) ?: break
                    received += line
                    answer(line)
                    say(prompt())
                }
                exit.onExit(0)
            }
        }

        private fun prompt() = if (privileged) "R1#" else "R1>"

        private fun answer(line: String) = when {
            line.isBlank() || line == "terminal length 0" -> Unit
            line == "show version" -> say(text("version.txt"))
            line == "show ip interface brief" -> say(text("interfaces.txt"))
            line == "show running-config" && privileged -> say(text(if (fixed) "after.cfg" else "before.cfg"))
            line == "enable" && !privileged -> {
                say("Password: ")
                privileged = readLine(echo = false) == enablePassword
                say(if (privileged) "\n" else "\n% Bad secrets\n\n")
            }
            else -> say("                ^\n% Invalid input detected at '^' marker.\n\n")
        }

        private fun readLine(echo: Boolean): String? {
            val line = StringBuilder()
            while (true) {
                when (val c = input.read()) {
                    -1 -> return null
                    '\r'.code, '\n'.code -> { if (echo) say("\n"); return line.toString() }
                    else -> { line.append(c.toChar()); if (echo) say(c.toChar().toString()) }
                }
            }
        }

        private fun say(text: String) {
            output.write(text.replace("\n", "\r\n").toByteArray(Charsets.ISO_8859_1))
            output.flush()
        }
    }
}

/** `gradlew :fakerouter:run --args="2222 some-password"` starts one that a phone on the same network can reach. */
fun main(args: Array<String>) {
    val port = args.getOrNull(0)?.toInt() ?: 2222
    val password = args.getOrNull(1) ?: error("Give a port and a password for the user admin")
    val router = FakeRouter(password = password).start(port, "0.0.0.0")
    println("Fake router on port ${router.port}, user admin. Press Enter to apply the fixes, Ctrl+C to stop.")
    while (readlnOrNull() != null) {
        router.fixed = !router.fixed
        println(if (router.fixed) "The config is fixed now" else "The config is weak again")
    }
    Thread.currentThread().join()
}
