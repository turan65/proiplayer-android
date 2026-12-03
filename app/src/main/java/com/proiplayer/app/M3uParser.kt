package com.proiplayer.app

data class TvChannel(
    val name: String,
    val url: String,
    val group: String = "Diğer",
    val logo: String? = null
)

object M3uParser {
    fun parse(content: String): List<TvChannel> {
        val result = mutableListOf<TvChannel>()
        var name = "İsimsiz kanal"
        var group = "Diğer"
        var logo: String? = null

        content.lineSequence().forEach { raw ->
            val line = raw.trim()
            when {
                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    name = line.substringAfterLast(',', "İsimsiz kanal").trim()
                    group = Regex("""group-title="([^"]*)""")
                        .find(line)?.groupValues?.getOrNull(1)?.ifBlank { "Diğer" } ?: "Diğer"
                    logo = Regex("""tvg-logo="([^"]*)""")
                        .find(line)?.groupValues?.getOrNull(1)
                }
                line.isNotBlank() && !line.startsWith("#") &&
                    (line.startsWith("https://", true) || line.startsWith("http://", true)) -> {
                    result += TvChannel(name, line, group, logo)
                    name = "İsimsiz kanal"
                    group = "Diğer"
                    logo = null
                }
            }
        }
        return result
    }
}
