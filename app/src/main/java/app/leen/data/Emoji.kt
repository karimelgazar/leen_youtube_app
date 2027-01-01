package app.leen.data

/** One line of `assets/emoji.txt`, which comes from Unicode's own English and Arabic names. */
data class Emoji(val symbol: String, val group: String, val words: String)

fun parseEmoji(text: String): List<Emoji> = text.lineSequence().mapNotNull { line ->
    val parts = line.split('|', limit = 3)
    if (parts.size == 3) Emoji(parts[0], parts[1], parts[2]) else null
}.toList()

/** Every typed word must start a word in the emoji's name or keywords. */
fun findEmoji(all: List<Emoji>, query: String): List<Emoji> {
    val wanted = query.trim().lowercase().split(' ').filter { it.isNotEmpty() }
    return all.filter { emoji -> wanted.all { emoji.words.startsWith(it) || " $it" in emoji.words } }
}

/** The last emoji in the text, for people who use the emoji on their keyboard. */
fun typedEmoji(text: String): String? = EMOJI.findAll(text).lastOrNull()?.value

private const val PICTURE = """[\x{1F000}-\x{1FAFF}\x{2190}-\x{2BFF}\x{3030}\x{303D}\x{3297}\x{3299}]"""
private const val EXTRAS = """[\x{FE0F}\x{1F3FB}-\x{1F3FF}\x{20E3}]*"""
private val EMOJI = Regex("$PICTURE$EXTRAS(?:\\x{200D}$PICTURE$EXTRAS)*")
