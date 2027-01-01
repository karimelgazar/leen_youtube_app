package app.leen

import app.leen.music.saysNoMusic
import org.junit.Assert.assertEquals
import org.junit.Test

class MusicTitlesTest {
    private fun check(expected: Boolean, titles: String) {
        val wrong = titles.trim().lines().map(String::trim).filter { it.isNotEmpty() && saysNoMusic(it) != expected }
        assertEquals(emptyList<String>(), wrong)
    }

    @Test fun `Arabic titles without music, in many spellings`() = check(
        true,
        """
        أغنية بطة بطوطة بدون موسيقى | قناة أسرتنا
        أغنية أسماء الإشارة بدون موسيقي للأطفال
        نشيد بدون موسيقا
        نشيد بدون موسیقی
        نشيد بِدُونِ مُوسِيقَى
        نشيد بـدون مـوسـيـقـى
        نشيد بدووون موسيقى
        نشيد (بدون-موسيقى)
        نشيد #بدون_موسيقى
        نشيد بدونموسيقى
        نشيد بدون الموسيقى
        نشيد بدون أي موسيقى
        نشيد بدون اي آلات موسيقية
        نشيد بدون استخدام الآلات الموسيقية
        نشيد بدون صوت الموسيقى
        نشيد بدون مسيقى
        نشيد بدون موسقى
        نشيد بدون موسيفى
        اغنية القرود بدون ايقاع 🥳 | اغاني اطفال بون بون
        أغنية وين عينك ؟ بدون إيقاع | قناة مرح كي جي
        نشيد بدون إيقاعات
        نشيد بدون ميوزك
        نشيد بدون ميوزيك
        نشيد بدون موزيك
        نشيد بدون مويوزك
        اغنية من غير مزيكا
        نشيد من غير موسيقى
        نشيد من دون موسيقى
        نشيد بلا موسيقى
        نشيد بلا إيقاع
        نشيد بغير موسيقى
        نشيد خالي من الموسيقى
        أناشيد خالية من الموسيقى
        نشيد بدون مؤثرات
        نشيد بدون مؤثرات صوتية
        نشيد بدون معازف
        نشيد بدون دف
        أناشيد بمؤثرات صوتية بشرية
        نشيد بأصوات بشرية فقط
        نسخة الإيقاع وبدون موسيقى
        نشيد ﺑﺪﻭﻥ ﻣﻮﺳﻴﻘﻰ
        """,
    )

    @Test fun `Arabic titles that say nothing about music`() = check(
        false,
        """
        أغنية الحيوانات للأطفال
        موسيقى هادئة للنوم
        موسيقى بدون حقوق
        موسيقى أطفال بدون حقوق نشر
        كرتون بدون إنترنت
        تحدي الاكل بدون يدين
        موسيقى بدون كلمات
        مؤثرات صوتية للمونتاج
        طال ليلي من غيرك بدون حب
        تعليم الآلات الموسيقية للأطفال
        اغنية بدون نت
        لا لا لا اغنية اطفال
        دق الباب دفوف
        ماشا والدب بدون توقف
        """,
    )

    @Test fun `English titles without music`() = check(
        true,
        """
        Baby Shark | No Music
        Baby Shark (NO MUSIC)
        Twinkle Twinkle [no-music version]
        Wheels on the Bus without music
        Nasheed w/o music
        ABC Song - Vocals Only
        Kids nasheed | Vocal only
        Voice Only | Alphabet
        Only vocals nasheed
        Nasheed without any musical instruments
        Kids songs, no background music
        No Instruments] Assalamu Alaikum
        Nursery rhymes no beats compilation
        Music-Free nursery rhymes
        Musicless cartoon
        Let it go acapella
        Let it go (A Cappella)
        Nasheed 𝐍𝐨 𝐌𝐮𝐬𝐢𝐜
        Nasheed bidun musiqa
        Nasheed bedoon mosika
        """,
    )

    @Test fun `English titles that are about something else`() = check(
        false,
        """
        No Copyright Music for videos
        No Copyright Background Music
        Free Music Download
        Music free download mp3
        Royalty free music
        No Music No Life
        Instrumental, no vocals
        Non stop music for kids
        Music for kids
        Drum lesson for beginners
        No No No! Baby song
        There is no time
        Without you (music video)
        """,
    )
}
