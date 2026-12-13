package com.hyperliquid.module

internal data class GithubRelease(val tag: String, val prerelease: Boolean, val draft: Boolean = false)

internal class ReleaseVersion private constructor(
    private val core: List<Int>,
    private val suffix: List<String>,
) : Comparable<ReleaseVersion> {
    companion object {
        private val format = Regex("""[vV]?([0-9]+(?:\.[0-9]+){0,2})(?:-([0-9A-Za-z]+(?:[.-][0-9A-Za-z]+)*))?(?:\+[0-9A-Za-z.-]+)?""")
        private val tokens = Regex("[0-9]+|[a-z]+")

        fun parse(tag: String): ReleaseVersion? {
            val parts = format.matchEntire(tag) ?: return null
            val numbers = parts.groupValues[1].split('.').map { it.toIntOrNull() ?: return null }
            val suffix = tokens.findAll(parts.groupValues[2].lowercase()).map { it.value }.toList()
            return ReleaseVersion(List(3) { numbers.getOrElse(it) { 0 } }, suffix)
        }

        fun newest(installed: String, releases: List<GithubRelease>, includePre: Boolean): String? {
            var best = parse(installed) ?: return null
            var tag: String? = null
            for (release in releases) {
                val version = parse(release.tag) ?: continue
                if (release.draft || (!includePre && (release.prerelease || version.suffix.isNotEmpty()))) continue
                if (version > best) {
                    best = version
                    tag = release.tag
                }
            }
            return tag
        }
    }

    override fun compareTo(other: ReleaseVersion): Int {
        for (i in core.indices) {
            val order = core[i].compareTo(other.core[i])
            if (order != 0) return order
        }
        if (suffix.isEmpty() || other.suffix.isEmpty()) return suffix.isEmpty().compareTo(other.suffix.isEmpty())
        // Treat beta10, beta.10 and beta-10 alike, with numeric ordering.
        for (i in 0 until minOf(suffix.size, other.suffix.size)) {
            val a = suffix[i]
            val b = other.suffix[i]
            val order = when {
                a.first().isDigit() && b.first().isDigit() -> a.toBigInteger().compareTo(b.toBigInteger())
                a.first().isDigit() -> -1
                b.first().isDigit() -> 1
                else -> a.compareTo(b)
            }
            if (order != 0) return order
        }
        return suffix.size.compareTo(other.suffix.size)
    }
}
