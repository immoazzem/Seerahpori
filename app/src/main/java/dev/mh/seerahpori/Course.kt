package dev.mh.seerahpori

import java.net.URI
import java.util.Locale

object Site {
    const val ROOT = "https://www.seerahpori.com"
    const val DASHBOARD = "$ROOT/dashboard"
    const val CATALOG = "$ROOT/courses"
    const val QUIZ = "$ROOT/quiz"
    const val BOOKS = "$ROOT/books"
    const val POLICY = "$ROOT/privacy"
    const val TERMS = "$ROOT/terms"
    const val REFUND = "$ROOT/refund"
    const val WORKSHOPS = "$ROOT/workshops"
    const val GIFT = "$ROOT/gift"
    const val SCHOLARSHIP = "$ROOT/scholarship"
    const val SCHOLARSHIP_APPLY = "$ROOT/scholarship?tab=apply"

    fun trusted(url: String?): Boolean {
        if (url.isNullOrEmpty() || url.any { it <= ' ' || it == '\\' }) return false
        val uri = runCatching { URI(url) }.getOrNull() ?: return false
        return uri.scheme.equals("https", true) && uri.rawUserInfo == null &&
            uri.port in listOf(-1, 443) &&
            uri.host?.lowercase(Locale.ROOT) in setOf("www.seerahpori.com", "seerahpori.com")
    }

    fun login(url: String?) = trusted(url) && URI(url!!).path.trimEnd('/') == "/login"

    // Only retain clean study paths. Never persist login, recovery, payment or session URLs.
    private val slug = Regex("[A-Za-z0-9][A-Za-z0-9_-]{0,95}")
    private val forbidden = setOf("checkout", "payment", "login", "auth", "account", "profile",
        "settings", "reset", "invoice", "orders", "verify", "callback", "password", "logout", "otp")
    fun studyLink(url: String?): String? {
        if (!trusted(url)) return null
        val uri = URI(url!!)
        val parts = uri.rawPath.trim('/').split('/')
        if (parts.size !in 2..10 || parts.any { !slug.matches(it) || it.lowercase() in forbidden }) return null
        if (parts.first() !in setOf("courses","course","lessons","lesson","learning","learn","watch","classroom","dashboard","books","quiz")) return null
        if (parts.first() == "dashboard" && parts.getOrNull(1) !in setOf("courses","course","lessons","learn","my-courses","watch","classroom","books")) return null
        val lesson = uri.rawQuery.orEmpty().split('&').firstOrNull {
            it.substringBefore('=') in setOf("lesson", "lessonId", "lesson_id", "class", "classId", "lecture", "videoId") &&
                slug.matches(it.substringAfter('=', ""))
        }
        return "https://" + uri.host + "/" + parts.joinToString("/") + (lesson?.let { "?$it" } ?: "")
    }
}

data class Sample(val id: String, val bn: String, val en: String, val number: String)
data class Course(val slug: String, val bn: String, val en: String, val samples: List<Sample>) {
    val url get() = Site.CATALOG + "/" + slug
    fun preview(sample: Sample) = "$url/preview/" + sample.id
}

// Public navigation metadata only. No streams, paid lessons or authentication data are bundled.
val courses = listOf(
    Course("seerah-shikkha", "বেসিক টু অ্যাডভান্সড সিরাহ শিক্ষা", "Seerah from basics to advanced", listOf(
        Sample("8d85ac0f-3ee5-49fb-8fb2-5741e9a69cef", "ভূমিকা", "Introduction", "1.1"),
        Sample("deccc9a1-20f1-462a-a45c-decde42f6f90", "রাসূলুল্লাহ আগমনের প্রেক্ষাপট", "Before the Prophet’s arrival", "2.1"),
        Sample("f9f4d642-0ede-4fad-9252-59ebc53d5f9d", "ইব্রাহিম (আ.)-এর দুআ", "The prayer of Ibrahim", "2.2"),
        Sample("b0c28bda-3f2f-4dc7-bc43-e35dac839975", "আব্দুল মুত্তালিবের ইতিহাস", "The story of Abdul Muttalib", "2.3"),
        Sample("b64d790c-645c-48f9-8935-95f731cf4375", "জন্ম ও শৈশব", "The Prophet’s birth and childhood", "3.1")
    )),
    Course("quran-shikhi", "৬০০ মিনিটে কুরআন শিখি", "Learn the Quran in 600 minutes", listOf(
        Sample("01a21b7e-847b-72cd-95a8-96dec504bf60", "কঠিন দশটি হরফের উচ্চারণ", "Pronouncing ten difficult letters", "2.7"),
        Sample("01a21b92-04ad-71e9-93ac-2109f18d4095", "কাছাকাছি চারটি হরফ চেনা", "Distinguishing four similar letters", "3.3"),
        Sample("01a1b159-e3db-73c2-98d9-e96dfc7909b2", "হারাকাত দিয়ে পড়ার চার নিয়ম", "Four reading rules for vowel marks", "4.3"),
        Sample("01a21c2c-cda3-713f-a53a-77d84fa382e0", "মাদ্দে ত্ববাঈ", "Natural elongation", "8.1"),
        Sample("01a21c39-998c-711a-9635-31efe0ce38d4", "ইখফা ও গুন্নাহ", "Ikhfa and nasal resonance", "9.2"),
        Sample("01a21cb1-0782-76ba-abc4-d59b6be3df6e", "র এবং আল্লাহ শব্দের লাম", "Reading Ra and the Lam in Allah", "11.3"),
        Sample("01a21cb3-638a-72cd-b524-891ebcb76c29", "সিজদায়ে তিলাওয়াত", "Prostration during recitation", "12.3"),
        Sample("01a1b15c-df70-76cb-8139-06ab0cd4ac22", "ফাতিহা ও ইখলাসের অনুশীলন", "Practising Al-Fatiha and Al-Ikhlas", "13.1"),
        Sample("01a22107-2c83-709a-bd6e-ce25628e2e9c", "কুরআন পাঠ ও সমাপনী পরীক্ষা", "First reading and final assessment", "14.1"),
        Sample("01a1b15d-34f7-71ad-afbb-d9428856cdf8", "সূরা আল-ফীল", "Surah Al-Fil", "15.2")
    )),
    Course("ummul-muminin-11", "উম্মুল মুমিনিন", "Mothers of the Believers", listOf(
        Sample("01a1444f-98aa-733c-97c8-b6d4ad1d8786", "বংশপরিচয়, ব্যবসা ও চারিত্রিক গুণ", "Family, trade and character", "2.1"),
        Sample("01a1444f-ecb0-7481-b8e8-52b6c0bbf7a4", "নবীজির সঙ্গে দাম্পত্য জীবন", "Marriage and family life", "2.2"),
        Sample("01a14451-cc13-76db-a690-41133d5d0399", "পরিবার, বিয়ে ও হিজরত", "Family, marriage and migration", "4.1"),
        Sample("01a14454-d1c8-7518-ab9e-b1a5a662c8c6", "জীবনকথা ও বিবাহ", "Life story and marriage", "5.1"),
        Sample("01a14455-c649-72f9-a5c9-20cd9d3f3941", "হিজরতের কঠিন দিনগুলো", "The hardship of migration", "7.1")
    ))
)

fun localizedTitle(link: String, english: Boolean): String? {
    courses.forEach { course ->
        if (course.url == link) return if (english) course.en else course.bn
        course.samples.firstOrNull { course.preview(it) == link }?.let { return if (english) it.en else it.bn }
    }
    return null
}

fun Int.bangla() = toString().map { "০১২৩৪৫৬৭৮৯"[it - '0'] }.joinToString("")

fun String.bengaliDigits() = map { if(it in '0'..'9') "০১২৩৪৫৬৭৮৯"[it-'0'] else it }.joinToString("")
