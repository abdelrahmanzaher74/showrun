package io.github.abdelrahmanzaher74.showrun.core

enum class Change { ADDED, REMOVED, SAME }

data class DiffLine(val change: Change, val text: String)

/** Changed lines that belong together: "global", or one section such as "line vty 0 4". */
data class ChangeGroup(val where: String, val lines: List<DiffLine>)

data class ConfigDiff(val groups: List<ChangeGroup>) {
    val added = groups.sumOf { g -> g.lines.count { it.change == Change.ADDED } }
    val removed = groups.sumOf { g -> g.lines.count { it.change == Change.REMOVED } }
    val isEmpty get() = groups.isEmpty()

    companion object {
        /**
         * What changed from [before] to [after]. The real lines are compared, and secrets are hidden only in the result,
         * so a changed password still shows up as a change.
         */
        fun between(before: String, after: String): ConfigDiff {
            val old = entries(before)
            val new = entries(after)
            val groups = linkedMapOf<String, MutableList<DiffLine>>()
            for ((change, entry) in diff(old, new)) {
                if (change == Change.SAME) continue
                val lines = groups.getOrPut(entry.parent ?: GLOBAL) { mutableListOf() }
                lines += DiffLine(change, maskSecrets(entry.line))
            }
            return ConfigDiff(groups.map { (where, lines) -> ChangeGroup(where, lines) })
        }

        private const val GLOBAL = "global"

        /** A line with the section it is in, so the same child line in two sections is not mixed up. */
        private data class Entry(val parent: String?, val line: String)

        private fun entries(text: String): List<Entry> {
            var parent: String? = null
            return text.lineSequence().map { it.trimEnd() }.filterNot { it.isBlank() || it.trimStart().startsWith("!") }
                .map { line ->
                    if (line[0] == ' ' && parent != null) Entry(parent, line) else Entry(null, line).also { parent = maskSecrets(line) }
                }.toList()
        }

        /** Myers' algorithm: the shortest list of removals and additions. */
        private fun diff(old: List<Entry>, new: List<Entry>): List<Pair<Change, Entry>> {
            val max = old.size + new.size
            val furthest = IntArray(2 * max + 2)
            val trace = mutableListOf<IntArray>()
            search@ for (d in 0..max) {
                trace += furthest.copyOfRange(max - d, max + d + 2)
                for (k in -d..d step 2) {
                    var x = if (k == -d || (k != d && furthest[max + k - 1] < furthest[max + k + 1])) furthest[max + k + 1]
                    else furthest[max + k - 1] + 1
                    var y = x - k
                    while (x < old.size && y < new.size && old[x] == new[y]) { x++; y++ }
                    furthest[max + k] = x
                    if (x >= old.size && y >= new.size) break@search
                }
            }
            return walkBack(old, new, trace)
        }

        private fun walkBack(old: List<Entry>, new: List<Entry>, trace: List<IntArray>): List<Pair<Change, Entry>> {
            val result = ArrayDeque<Pair<Change, Entry>>()
            var x = old.size
            var y = new.size
            for (d in trace.indices.reversed()) {
                val reached = trace[d]
                fun at(k: Int) = reached[k + d]
                val k = x - y
                val previous = if (k == -d || (k != d && at(k - 1) < at(k + 1))) k + 1 else k - 1
                val fromX = if (d == 0) 0 else at(previous)
                val fromY = if (d == 0) 0 else fromX - previous
                while (x > fromX && y > fromY) { x--; y--; result.addFirst(Change.SAME to old[x]) }
                if (d == 0) break
                if (x == fromX) result.addFirst(Change.ADDED to new[--y]) else result.addFirst(Change.REMOVED to old[--x])
            }
            return result
        }
    }
}
