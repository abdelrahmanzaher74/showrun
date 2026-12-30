package io.github.abdelrahmanzaher74.showrun.core

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/**
 * Every command the app can run. [IosShell.run] takes nothing else, so no part of the app can change a router.
 * The first one is for the session alone: it stops IOS from pausing after each page.
 */
enum class ReadCommand(val text: String) {
    NO_PAGING("terminal length 0"),
    VERSION("show version"),
    INTERFACES("show ip interface brief"),
    CONFIG("show running-config"),
}

class NeedsEnablePassword : IOException("The user has no right to read the config, and no enable password was given")
class WrongEnablePassword : IOException("The router refused the enable password")
class CommandRefused(val command: ReadCommand, val answer: String) : IOException("${command.text}: $answer")
class RouterSilent : IOException("The router stopped answering")

/** Talks to the IOS command line over an open SSH channel. */
class IosShell(private val input: InputStream, private val output: OutputStream, private val timeoutMillis: Long = 30_000) {
    private lateinit var prompt: String

    /** Waits for the prompt, and moves to privileged mode when the user does not start there. */
    fun open(enablePassword: String?) {
        prompt = readUntil(settle = true) { PROMPT.containsMatchIn(it) }.lastLine()
        if (prompt.endsWith(">")) enable(enablePassword)
        run(ReadCommand.NO_PAGING)
    }

    fun run(command: ReadCommand): String {
        send(command.text)
        val answer = readUntil { it.endsWith("\n$prompt") }
            .removeSuffix(prompt)
            .substringAfter("\n", missingDelimiterValue = "") // the router repeats the command first
        val error = answer.lineSequence().firstOrNull { it.startsWith("% ") }
        if (error != null && answer.lines().size < 6) throw CommandRefused(command, error.removePrefix("% ").trim())
        return answer
    }

    private fun enable(password: String?) {
        send("enable")
        val first = readUntil { it.endsWith("assword:") || PROMPT.containsMatchIn(it) }
        val answer = if (first.endsWith("assword:")) {
            if (password.isNullOrEmpty()) throw NeedsEnablePassword()
            send(password)
            readUntil { it.endsWith("assword:") || PROMPT.containsMatchIn(it) }
        } else {
            first
        }
        prompt = answer.lastLine()
        if (!prompt.endsWith("#")) throw if (password.isNullOrEmpty()) NeedsEnablePassword() else WrongEnablePassword()
    }

    private fun send(line: String) {
        output.write((line + "\r").toByteArray(Charsets.ISO_8859_1))
        output.flush()
    }

    /** With [settle], waits a little longer: a login banner may hold a line that looks like a prompt. */
    private fun readUntil(settle: Boolean = false, done: (String) -> Boolean): String {
        val text = StringBuilder()
        val buffer = ByteArray(4096)
        var lastRead = System.nanoTime()
        while (true) {
            val quietMillis = (System.nanoTime() - lastRead) / 1_000_000
            if (input.available() > 0) {
                val count = input.read(buffer)
                if (count < 0) throw RouterSilent()
                text.append(String(buffer, 0, count, Charsets.ISO_8859_1).replace("\r", ""))
                lastRead = System.nanoTime()
                if (!settle && done(text.trimEnd(' ').toString())) break
            } else if (settle && quietMillis > SETTLE_MILLIS && done(text.trimEnd(' ').toString())) {
                break
            } else {
                if (quietMillis > timeoutMillis) throw RouterSilent()
                Thread.sleep(POLL_MILLIS)
            }
        }
        return text.trimEnd(' ').toString()
    }

    private fun String.lastLine() = trimEnd().substringAfterLast("\n").trim()

    private companion object {
        const val SETTLE_MILLIS = 400L
        const val POLL_MILLIS = 20L
        val PROMPT = Regex("(?:^|\\n)[A-Za-z][\\w.\\-]*[>#]$")
    }
}
