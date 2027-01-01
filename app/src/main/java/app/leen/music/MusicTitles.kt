package app.leen.music

import java.text.Normalizer

/**
 * Whether a title says that the video has no music, such as "بدون موسيقى",
 * "من غير ايقاع", "no music" or "vocals only".
 *
 * Arabic titles are spelled in many ways, so the text is simplified first and
 * the patterns below are written in that simplified spelling.
 */
fun saysNoMusic(title: String): Boolean {
    val text = simplify(title)
    return PATTERNS.any { it.containsMatchIn(text) }
}

/**
 * One spelling for letters people mix up (أ إ آ ا, ى ي ی, ة ه, ک ك), and nothing but
 * letters and digits separated by single spaces.
 */
internal fun simplify(title: String): String {
    // Also turns decorated letters such as 𝐍𝐨 and ﻣﻮﺳﻴﻘﻰ into plain ones.
    val plain = Normalizer.normalize(title, Normalizer.Form.NFKD).lowercase()
    val out = StringBuilder(plain.length)
    for (c in plain) {
        val letter = when (c) {
            'ى', 'ی', 'ې', 'ے' -> 'ي'
            'ة', 'ۀ', 'ہ', 'ھ', 'ە' -> 'ه'
            'ک', 'گ', 'ڪ' -> 'ك'
            'ٱ' -> 'ا'
            'ڤ' -> 'ف'
            'ı' -> 'i'
            else -> c
        }
        when {
            // Vowel marks, the stretching line and invisible direction marks.
            Character.getType(c) == Character.NON_SPACING_MARK.toInt() || c == 'ـ' || Character.getType(c) == Character.FORMAT.toInt() -> Unit
            !letter.isLetterOrDigit() -> if (out.isNotEmpty() && out.last() != ' ') out.append(' ')
            // بدوووون is بدون. Latin words do have double letters.
            letter in '\u0600'..'\u06FF' && out.isNotEmpty() && out.last() == letter -> Unit
            else -> out.append(letter)
        }
    }
    return out.trim().toString()
}

private val PATTERNS: List<Regex> = run {
    fun words(pattern: String) = Regex("(?<!\\p{L})(?:$pattern)(?!\\p{L})")

    // Arabic: a word for "without", a few optional words, then something musical.
    val without = "[وبف]?(?:بدون|بدو|بدن|من دون|دون|بلا|بلاش|بغير|من غير|غير|خالي?ه? من|ما ?في(?:ها|ه|هاش|هوش)?|مفي(?:هاش|هوش)|ليس (?:فيها|فيه|بها|به)|لا (?:يوجد|توجد|يحتوي|تحتوي)(?: (?:فيها|فيه|بها|به|علي))?|لا)"
    val between = "(?:اي|ايه|كل|جميع|استخدام|استعمال|وجود|صوت|اصوات|مصاحبه|خلفيه|خلفيات|ادوات|الات|ال|هذه|هذا|نغمات|لحن)"
    val ending = "(?:يه|يا|ي|ا|ه|ات|يات)?"
    val musical = "و?(?:ال)?(?:" +
        "م[وي]{0,2}س[يو]{0,2}[قف](?:ي|ا|ه|يه|يا)|" + // موسيقى and its misspellings
        "م[يو]{1,3}ز[يو]?[كج]$ending|مزي?كا?ه?|" + // ميوزك, مزيكا
        "[اي]{1,2}قاع$ending|ايقع|معازف|معزوفات|عزف|" +
        "موثرات|الات|الالات|الادوات|ادوات عزف|" +
        "طبل|طبول|طبله|دف|دفوف|اورج|اورغ)"
    val arabic = words("$without ?(?:$between ){0,3}$musical")

    // Arabic: only voices.
    val human = words(
        "(?:ب|و|بال|ال)?(?:صوت|اصوات|موثرات|ايقاع|ايقاعات|الحان)(?: صوتيه)? بشري(?:ه)?|بشري(?:ه)? فقط|فوكال(?:ز)?|اكا?بيلا|كابيلا|بالصوت فقط|صوت فقط"
    )

    val things = "(?:music\\w*|muzi[ck]|musiqa|mosi[qk]a|instruments?|instrumentals?|beats?|drums?|percussion|rhythm|duff?|daff?)"
    val english = words("(?:no|non|without|w o|with no|zero|minus|free of|free from|sans) (?:(?:any|the|all|background|bg|musical|loud|extra) ){0,3}$things")
    val musicFree = words("(?<!free )(?:music|instrument|beat) ?free(?! (?:download|for|to|copyright|use|mp3|fire|sound|background))|music ?less")
    val voices = words("(?:vocals?|voices?) only|only (?:vocals?|voices?)|a ?c{1,2}ap{1,2}el{1,2}a")
    // Arabic written in Latin letters, and a few neighbours on YouTube.
    val latin = words("b[ieu]?d[uo]{1,2}n (?:al )?(?:m[uo]{1,2}[sz][iey]{0,2}[qk]{1,2}[aie]?|[iea]{1,2}[qk]a{1,2}3?)|sans musique|sin musica|sem musica|muziksiz|без музыки|ohne musik")

    listOf(arabic, human, english, musicFree, voices, latin)
        // "No music no life" is a saying, and "no vocals" means the opposite.
        .map { Regex("^(?!.*(?<!\\p{L})no music no (?:life|party))(?:.*?)${it.pattern}") }
}
