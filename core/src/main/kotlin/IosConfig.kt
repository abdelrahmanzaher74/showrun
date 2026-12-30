package io.github.abdelrahmanzaher74.showrun.core

/** One top-level line of an IOS config with the indented lines under it. */
data class Section(val header: String, val children: List<String>)

/** An IOS config split into top-level lines, each with its children. Comments and banner text are left out. */
class IosConfig private constructor(val sections: List<Section>) {

    val hostname: String
        get() = first(Regex("hostname \\S+"))?.split(WHITESPACE)?.get(1) ?: "unknown"

    /** Top-level lines that start with the pattern. */
    fun lines(pattern: Regex): List<String> = sections(pattern).map { it.header }

    fun sections(pattern: Regex): List<Section> = sections.filter { pattern.startsLine(it.header) }

    fun has(pattern: Regex): Boolean = first(pattern) != null

    private fun first(pattern: Regex): String? = sections.firstOrNull { pattern.startsLine(it.header) }?.header

    /** `description` of every interface that has one, by interface name. */
    fun descriptions(): Map<String, String> = sections(Regex("interface ")).mapNotNull { section ->
        section.child(Regex("description "))?.let { section.header.removePrefix("interface ") to it.removePrefix("description ") }
    }.toMap()

    companion object {
        private val BANNER = Regex("banner \\S+ (\\^C|\\S)(.*)")

        fun parse(text: String): IosConfig {
            val sections = mutableListOf<Pair<String, MutableList<String>>>()
            var bannerEnd: String? = null
            for (raw in text.lineSequence()) {
                val line = raw.trimEnd()
                val end = bannerEnd
                if (end != null) {
                    if (end in line) bannerEnd = null
                    continue
                }
                val banner = BANNER.matchAt(line, 0)
                when {
                    banner != null -> {
                        val (delimiter, rest) = banner.destructured
                        if (delimiter !in rest) bannerEnd = delimiter
                        sections += line to mutableListOf()
                    }
                    line.isBlank() || line.trimStart().startsWith("!") -> Unit
                    line[0] == ' ' && sections.isNotEmpty() -> sections.last().second += line.trim()
                    else -> sections += line.trim() to mutableListOf()
                }
            }
            return IosConfig(sections.map { (header, children) -> Section(header, children) })
        }
    }
}

internal val WHITESPACE = Regex("\\s+")

/** True when the pattern matches at the start of the line, like `re.match` in Python. */
internal fun Regex.startsLine(line: String): Boolean = matchAt(line, 0) != null

/** The first child line that starts with the pattern. */
internal fun Section.child(pattern: Regex): String? = children.firstOrNull { pattern.startsLine(it) }
