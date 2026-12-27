package com.example.data.football

import java.text.Normalizer
import java.util.Locale

/**
 * Hebrew names of football clubs, and the text normalisation used to find a club in
 * Israeli EPG titles ("ישיר! הפועל ב''ש - יובנטוס") and ESPN names ("Hapoel Be'er").
 */
object TeamNames {

    private val whitespaceRegex = Regex("\\s+")

    /** One club: English keys (normalised, matched as whole words) and Hebrew names, canonical first. */
    data class Entry(val englishKeys: List<String>, val hebrew: List<String>)

    private fun e(en: List<String>, he: List<String>) =
        Entry(en.map { normalize(it) }, he.map { normalize(it) }.distinct())

    // Canonical Hebrew display names keep their punctuation; matching uses the normalised forms.
    private val displayNames = mutableMapOf<String, String>()

    private fun club(en: List<String>, display: String, vararg aliases: String): Entry {
        val entry = e(en, listOf(display) + aliases.toList())
        displayNames[entry.hebrew.first()] = display
        return entry
    }

    val israeliClubs: List<Entry> = listOf(
        club(listOf("maccabi tel aviv", "maccabi tel-aviv"), "מכבי תל אביב", "מכבי ת\"א", "מ. ת\"א"),
        club(listOf("maccabi haifa"), "מכבי חיפה", "מ. חיפה"),
        club(listOf("hapoel beer sheva", "hapoel be'er sheva", "hapoel be'er", "hapoel beer", "beer sheva", "be'er sheva"), "הפועל באר שבע", "הפועל ב\"ש", "ה. ב\"ש", "באר שבע"),
        club(listOf("beitar jerusalem", "beitar"), "בית\"ר ירושלים", "בית\"ר", "בית\"ר י-ם"),
        club(listOf("hapoel tel aviv", "hapoel tel-aviv"), "הפועל תל אביב", "הפועל ת\"א", "ה. ת\"א"),
        club(listOf("hapoel haifa"), "הפועל חיפה", "ה. חיפה"),
        club(listOf("maccabi netanya"), "מכבי נתניה", "מ. נתניה"),
        club(listOf("bnei sakhnin", "sakhnin"), "בני סכנין", "ב. סכנין", "סכנין"),
        club(listOf("hapoel jerusalem", "hapoel katamon jerusalem"), "הפועל ירושלים", "הפועל י-ם", "ה. י-ם"),
        club(listOf("maccabi bnei reineh", "bnei reineh", "reineh", "bnei raina"), "מכבי בני ריינה", "בני ריינה", "ריינה"),
        club(listOf("fc ashdod", "ms ashdod", "ashdod"), "מ.ס. אשדוד", "אשדוד"),
        club(listOf("ironi kiryat shmona", "kiryat shmona"), "עירוני קריית שמונה", "קריית שמונה", "קרית שמונה", "ק. שמונה"),
        club(listOf("ironi tiberias", "tiberias"), "עירוני טבריה", "ע. טבריה", "טבריה"),
        club(listOf("hapoel hadera", "hadera"), "הפועל חדרה", "ה. חדרה"),
        club(listOf("maccabi petah tikva", "maccabi petach tikva"), "מכבי פתח תקווה", "מכבי פ\"ת", "מ. פ\"ת"),
        club(listOf("hapoel petah tikva", "hapoel petach tikva"), "הפועל פתח תקווה", "הפועל פ\"ת", "ה. פ\"ת"),
        club(listOf("bnei yehuda"), "בני יהודה"),
        club(listOf("hapoel kfar saba"), "הפועל כפר סבא", "ה. כ\"ס"),
        // Israel, second division and State Cup
        club(listOf("hapoel acre", "hapoel akko"), "הפועל עכו"),
        club(listOf("hapoel afula"), "הפועל עפולה"),
        club(listOf("hapoel kfar shalem"), "הפועל כפר שלם"),
        club(listOf("hapoel ra'anana"), "הפועל רעננה"),
        club(listOf("hapoel rishon lezion"), "הפועל ראשון לציון", "הפועל ראשל\"צ"),
        club(listOf("hapoel ramat gan"), "הפועל רמת גן", "הפועל ר\"ג"),
        club(listOf("hapoel ramat hasharon"), "הפועל רמת השרון"),
        club(listOf("hapoel nof hagalil"), "הפועל נוף הגליל"),
        club(listOf("hapoel umm al-fahm"), "הפועל אום אל פחם"),
        club(listOf("hapoel herzliya"), "הפועל הרצליה"),
        club(listOf("hapoel ironi karmiel"), "הפועל עירוני כרמיאל", "הפועל כרמיאל"),
        club(listOf("hapoel rahat"), "הפועל רהט"),
        club(listOf("hapoel sderot"), "הפועל שדרות"),
        club(listOf("hapoel azor"), "הפועל אזור"),
        club(listOf("ironi modi'in"), "עירוני מודיעין"),
        club(listOf("ironi nesher"), "עירוני נשר"),
        club(listOf("kafr qasim"), "מ.ס. כפר קאסם", "כפר קאסם"),
        club(listOf("kiryat yam sc"), "מ.ס. קריית ים", "קריית ים"),
        club(listOf("maccabi ahi nazareth", "maccabi akhi nazareth"), "מכבי אחי נצרת", "אחי נצרת"),
        club(listOf("maccabi herzliya"), "מכבי הרצליה"),
        club(listOf("maccabi kabilio jaffa"), "מכבי קביליו יפו", "מכבי יפו"),
        club(listOf("maccabi kiryat gat"), "מכבי קריית גת"),
        club(listOf("maccabi kiryat malachi"), "מכבי קריית מלאכי"),
        club(listOf("maccabi yavne"), "מכבי יבנה"),
    )

    val entries: List<Entry> = israeliClubs + listOf(
        // England
        club(listOf("arsenal"), "ארסנל"),
        club(listOf("liverpool"), "ליברפול"),
        club(listOf("manchester city", "man city"), "מנצ'סטר סיטי", "מנ. סיטי"),
        club(listOf("manchester united", "man utd", "man united"), "מנצ'סטר יונייטד", "מנ. יונייטד"),
        club(listOf("chelsea"), "צ'לסי"),
        club(listOf("tottenham", "tottenham hotspur", "spurs"), "טוטנהאם", "טוטנהם"),
        club(listOf("aston villa"), "אסטון וילה"),
        club(listOf("newcastle", "newcastle united"), "ניוקאסל"),
        club(listOf("brighton", "brighton & hove albion"), "ברייטון"),
        club(listOf("west ham", "west ham united"), "ווסטהאם", "וסטהאם", "ווסט האם"),
        club(listOf("everton"), "אברטון"),
        club(listOf("fulham"), "פולהאם"),
        club(listOf("nottingham forest", "nottm forest"), "נוטינגהאם פורסט", "נוטינגהאם"),
        club(listOf("crystal palace", "c palace"), "קריסטל פאלאס"),
        club(listOf("brentford"), "ברנטפורד"),
        club(listOf("bournemouth", "afc bournemouth"), "בורנמות'"),
        club(listOf("wolverhampton", "wolves"), "וולבס", "וולברהמפטון"),
        club(listOf("sunderland"), "סנדרלנד"),
        club(listOf("leeds", "leeds united"), "לידס"),
        club(listOf("burnley"), "ברנלי"),
        club(listOf("coventry", "coventry city"), "קובנטרי"),
        club(listOf("leicester", "leicester city"), "לסטר"),
        club(listOf("ipswich", "ipswich town"), "איפסוויץ'"),
        club(listOf("southampton"), "סאות'המפטון"),
        club(listOf("norwich", "norwich city"), "נוריץ'"),
        club(listOf("sheffield united", "sheffield utd"), "שפילד יונייטד"),
        // Spain
        club(listOf("real madrid"), "ריאל מדריד"),
        club(listOf("barcelona", "barca"), "ברצלונה", "בארסה"),
        club(listOf("atletico madrid", "atletico", "atl madrid"), "אתלטיקו מדריד", "אתלטיקו"),
        club(listOf("sevilla"), "סביליה"),
        club(listOf("villarreal"), "ויאריאל"),
        club(listOf("real sociedad"), "ריאל סוסיאדד", "סוסיאדד"),
        club(listOf("athletic club", "athletic bilbao", "bilbao"), "אתלטיק בילבאו", "בילבאו"),
        club(listOf("real betis", "betis"), "ריאל בטיס", "בטיס"),
        club(listOf("valencia"), "ולנסיה"),
        club(listOf("girona"), "ג'ירונה", "גירונה"),
        club(listOf("celta vigo", "celta"), "סלטה ויגו"),
        club(listOf("osasuna"), "אוסאסונה"),
        club(listOf("getafe"), "חטאפה"),
        club(listOf("mallorca"), "מיורקה"),
        club(listOf("rayo vallecano"), "ראיו וייקאנו"),
        club(listOf("espanyol"), "אספניול"),
        club(listOf("alaves", "deportivo alaves"), "אלאבס"),
        club(listOf("elche"), "אלצ'ה"),
        club(listOf("levante"), "לבאנטה"),
        club(listOf("real oviedo", "oviedo"), "אוביידו"),
        club(listOf("racing santander", "racing"), "ראסינג סנטנדר", "ראסינג"),
        club(listOf("deportivo la coruna", "dep la coruna", "la coruna"), "דפורטיבו לה קורוניה", "לה קורוניה"),
        club(listOf("malaga"), "מלאגה"),
        club(listOf("almeria"), "אלמריה"),
        club(listOf("las palmas"), "לאס פלמאס"),
        club(listOf("leganes"), "לגאנס"),
        club(listOf("real valladolid", "valladolid"), "ויאדוליד"),
        club(listOf("cadiz"), "קאדיס"),
        club(listOf("granada"), "גרנדה"),
        club(listOf("sporting gijon"), "ספורטינג חיחון", "חיחון"),
        club(listOf("eibar"), "אייבר"),
        club(listOf("huesca"), "אוסקה"),
        club(listOf("zaragoza", "real zaragoza"), "סרגוסה"),
        // Italy
        club(listOf("internazionale", "inter milan", "inter"), "אינטר"),
        club(listOf("ac milan", "milan"), "מילאן"),
        club(listOf("juventus"), "יובנטוס"),
        club(listOf("napoli"), "נאפולי"),
        club(listOf("as roma", "roma"), "רומא"),
        club(listOf("lazio"), "לאציו"),
        club(listOf("atalanta"), "אטאלנטה", "אטלנטה"),
        club(listOf("fiorentina"), "פיורנטינה"),
        club(listOf("bologna"), "בולוניה"),
        club(listOf("torino"), "טורינו"),
        club(listOf("como"), "קומו"),
        club(listOf("genoa"), "גנואה"),
        club(listOf("udinese"), "אודינזה"),
        club(listOf("lecce"), "לצ'ה"),
        club(listOf("cagliari"), "קליארי"),
        club(listOf("parma"), "פארמה"),
        club(listOf("frosinone"), "פרוזינונה"),
        club(listOf("sassuolo"), "סאסואולו"),
        club(listOf("venezia"), "ונציה"),
        club(listOf("pisa"), "פיזה"),
        club(listOf("cremonese"), "קרמונזה"),
        club(listOf("hellas verona", "verona"), "ורונה", "הלאס ורונה"),
        club(listOf("empoli"), "אמפולי"),
        club(listOf("monza"), "מונצה"),
        club(listOf("palermo"), "פאלרמו"),
        club(listOf("sampdoria"), "סמפדוריה"),
        // Germany
        club(listOf("bayern munich", "bayern"), "באיירן מינכן", "באיירן", "ב. מינכן"),
        club(listOf("borussia dortmund", "dortmund"), "בורוסיה דורטמונד", "דורטמונד"),
        club(listOf("bayer leverkusen", "leverkusen"), "באייר לברקוזן", "לברקוזן"),
        club(listOf("rb leipzig", "leipzig"), "לייפציג"),
        club(listOf("eintracht frankfurt", "frankfurt"), "איינטרכט פרנקפורט", "פרנקפורט"),
        club(listOf("stuttgart", "vfb stuttgart"), "שטוטגרט"),
        club(listOf("hoffenheim", "tsg hoffenheim"), "הופנהיים"),
        club(listOf("wolfsburg"), "וולפסבורג"),
        club(listOf("freiburg"), "פרייבורג"),
        club(listOf("union berlin"), "אוניון ברלין"),
        club(listOf("werder bremen", "bremen"), "ורדר ברמן"),
        club(listOf("monchengladbach", "gladbach"), "מנשנגלדבאך", "גלדבאך"),
        club(listOf("mainz"), "מיינץ"),
        club(listOf("augsburg"), "אאוגסבורג"),
        club(listOf("hamburg", "hamburg sv"), "המבורג"),
        club(listOf("koln", "cologne"), "קלן"),
        club(listOf("schalke", "schalke 04"), "שאלקה"),
        club(listOf("heidenheim"), "היידנהיים"),
        club(listOf("st. pauli", "st pauli"), "סנט פאולי"),
        club(listOf("bochum", "vfl bochum"), "בוכום"),
        club(listOf("holstein kiel"), "הולשטיין קיל"),
        club(listOf("darmstadt"), "דרמשטאט"),
        club(listOf("paderborn"), "פדרבורן"),
        club(listOf("hertha berlin", "hertha"), "הרטה ברלין"),
        club(listOf("fortuna dusseldorf"), "פורטונה דיסלדורף"),
        // France
        club(listOf("paris saint-germain", "paris saint germain", "paris sg", "psg"), "פריז סן ז'רמן", "פ.ס.ז'", "פריס סן ז'רמן"),
        club(listOf("monaco", "as monaco"), "מונאקו"),
        club(listOf("marseille"), "מארסיי"),
        club(listOf("lyon"), "ליון"),
        club(listOf("lille"), "ליל"),
        club(listOf("nice", "ogc nice"), "ניס"),
        club(listOf("lens"), "לאנס"),
        club(listOf("stade rennais", "rennes"), "סטאד רן"),
        club(listOf("nantes"), "נאנט"),
        club(listOf("strasbourg"), "שטרסבורג"),
        club(listOf("auxerre"), "אוסר"),
        club(listOf("toulouse"), "טולוז"),
        club(listOf("brest", "stade brestois"), "ברסט"),
        club(listOf("le havre"), "לה האבר"),
        club(listOf("angers"), "אנז'ה"),
        club(listOf("lorient"), "לוריין"),
        club(listOf("metz"), "מץ"),
        club(listOf("paris fc"), "פריז FC"),
        club(listOf("montpellier"), "מונפלייה"),
        club(listOf("reims", "stade de reims"), "ריימס"),
        club(listOf("saint-etienne", "st etienne", "saint etienne"), "סנט אטיין"),
        // Rest of Europe
        club(listOf("ajax"), "אייאקס", "איאקס"),
        club(listOf("psv", "psv eindhoven"), "פ.ס.וו איינדהובן", "איינדהובן", "פ.ס.וו"),
        club(listOf("feyenoord"), "פיינורד"),
        club(listOf("az alkmaar"), "אלקמאר"),
        club(listOf("benfica"), "בנפיקה"),
        club(listOf("porto", "fc porto"), "פורטו"),
        club(listOf("sporting cp", "sporting lisbon", "sporting"), "ספורטינג ליסבון", "ספורטינג"),
        club(listOf("celtic"), "סלטיק"),
        club(listOf("rangers"), "ריינג'רס"),
        club(listOf("galatasaray"), "גלאטסראיי", "גלטסראיי"),
        club(listOf("fenerbahce"), "פנרבחצ'ה"),
        club(listOf("besiktas"), "בשיקטאש"),
        club(listOf("olympiacos"), "אולימפיאקוס"),
        club(listOf("paok"), "פאוק"),
        club(listOf("panathinaikos"), "פנאתינייקוס"),
        club(listOf("anderlecht"), "אנדרלכט"),
        club(listOf("club brugge"), "קלאב ברוז'", "ברוז'"),
        club(listOf("union st.-gilloise", "union st gilloise", "union saint-gilloise", "union sg"), "יוניון סן ז'ילואז"),
        club(listOf("st. truiden", "st truiden", "sint-truiden"), "סט. טרויידן", "סינט טרויידן"),
        club(listOf("shakhtar donetsk", "shakhtar"), "שחטאר דונייצק", "שחטאר"),
        club(listOf("dynamo kyiv", "dynamo kiev"), "דינמו קייב"),
        club(listOf("red star belgrade", "crvena zvezda", "red star"), "הכוכב האדום בלגרד", "הכוכב האדום"),
        club(listOf("partizan"), "פרטיזן"),
        club(listOf("slavia prague"), "סלביה פראג"),
        club(listOf("sparta prague"), "ספרטה פראג"),
        club(listOf("viktoria plzen"), "ויקטוריה פלזן"),
        club(listOf("rb salzburg", "salzburg"), "זלצבורג"),
        club(listOf("sturm graz"), "שטורם גראץ"),
        club(listOf("basel"), "באזל"),
        club(listOf("young boys"), "יאנג בויז"),
        club(listOf("f.c. kobenhavn", "fc copenhagen", "kobenhavn", "copenhagen"), "קופנהגן"),
        club(listOf("bodo/glimt", "bodo glimt"), "בודה גלימט"),
        club(listOf("midtjylland"), "מידטיילנד"),
        club(listOf("dinamo zagreb"), "דינמו זאגרב"),
        club(listOf("ferencvaros"), "פרנצווארוש"),
        club(listOf("lech poznan"), "לך פוזנן"),
        club(listOf("legia warsaw", "legia"), "לגיה ורשה"),
        club(listOf("jagiellonia bialystok", "jagiellonia"), "יאגלוניה ביאליסטוק", "יאגלוניה"),
        club(listOf("omonia nicosia", "omonia"), "אומוניה ניקוסיה", "אומוניה"),
        club(listOf("apoel"), "אפואל")
    )

    /**
     * National teams, apart from [entries]: a country's name is found only as the whole name of a team,
     * because "ישראל" or "צרפת" in a guide text is seldom about football.
     */
    private val nationalTeams: List<Entry> = listOf(
        club(listOf("Israel"), "ישראל", "נבחרת ישראל"),
        club(listOf("Albania"), "אלבניה"),
        club(listOf("Andorra"), "אנדורה"),
        club(listOf("Armenia"), "ארמניה"),
        club(listOf("Austria"), "אוסטריה"),
        club(listOf("Azerbaijan"), "אזרבייג'ן"),
        club(listOf("Belarus"), "בלארוס"),
        club(listOf("Belgium"), "בלגיה"),
        club(listOf("Bosnia-Herzegovina", "Bosnia and Herzegovina"), "בוסניה והרצגובינה", "בוסניה"),
        club(listOf("Bulgaria"), "בולגריה"),
        club(listOf("Croatia"), "קרואטיה"),
        club(listOf("Cyprus"), "קפריסין"),
        club(listOf("Czechia", "Czech Republic"), "צ'כיה"),
        club(listOf("Denmark"), "דנמרק"),
        club(listOf("England"), "אנגליה"),
        club(listOf("Estonia"), "אסטוניה"),
        club(listOf("Faroe Islands"), "איי פארו"),
        club(listOf("Finland"), "פינלנד"),
        club(listOf("France"), "צרפת"),
        club(listOf("Georgia"), "גאורגיה"),
        club(listOf("Germany"), "גרמניה"),
        club(listOf("Gibraltar"), "גיברלטר"),
        club(listOf("Greece"), "יוון"),
        club(listOf("Hungary"), "הונגריה"),
        club(listOf("Iceland"), "איסלנד"),
        club(listOf("Republic of Ireland", "Ireland", "Rep of Ireland"), "אירלנד"),
        club(listOf("Italy"), "איטליה"),
        club(listOf("Kazakhstan"), "קזחסטן"),
        club(listOf("Kosovo"), "קוסובו"),
        club(listOf("Latvia"), "לטביה"),
        club(listOf("Liechtenstein"), "ליכטנשטיין"),
        club(listOf("Lithuania"), "ליטא"),
        club(listOf("Luxembourg"), "לוקסמבורג"),
        club(listOf("Malta"), "מלטה"),
        club(listOf("Moldova"), "מולדובה"),
        club(listOf("Montenegro"), "מונטנגרו"),
        club(listOf("Netherlands"), "הולנד"),
        club(listOf("North Macedonia"), "צפון מקדוניה", "מקדוניה"),
        club(listOf("Northern Ireland"), "צפון אירלנד"),
        club(listOf("Norway"), "נורווגיה"),
        club(listOf("Poland"), "פולין"),
        club(listOf("Portugal"), "פורטוגל"),
        club(listOf("Romania"), "רומניה"),
        club(listOf("San Marino"), "סן מרינו"),
        club(listOf("Scotland"), "סקוטלנד"),
        club(listOf("Serbia"), "סרביה"),
        club(listOf("Slovakia"), "סלובקיה"),
        club(listOf("Slovenia"), "סלובניה"),
        club(listOf("Spain"), "ספרד"),
        club(listOf("Sweden"), "שוודיה"),
        club(listOf("Switzerland"), "שווייץ"),
        club(listOf("Türkiye", "Turkey"), "טורקיה"),
        club(listOf("Ukraine"), "אוקראינה"),
        club(listOf("Wales"), "וויילס")
    )

    /** Says nothing about a match on an Israeli channel. The other side, or "נבחרת ישראל", does. */
    private val tooCommon = setOf("israel", "ישראל")

    private val prefixLetters = listOf("ו", "ה", "ב", "ל", "מ", "ש", "כ")

    /**
     * Lowercases, strips accents and niqqud, drops quotes and dots ("ב''ש" and "ב\"ש" both
     * become "בש", "מ. חיפה" becomes "מ חיפה") and turns other punctuation into spaces.
     */
    fun normalize(raw: String): String {
        // "י-ם" is the usual short form of ירושלים.
        val decomposed = Normalizer.normalize(raw.lowercase(Locale.ROOT).replace("י-ם", "ים"), Normalizer.Form.NFD)
        val sb = StringBuilder(decomposed.length)
        for (ch in decomposed) {
            when {
                Character.getType(ch) == Character.NON_SPACING_MARK.toInt() -> Unit
                ch == '\'' || ch == '"' || ch == '`' || ch == '׳' || ch == '״' || ch == '’' || ch == '‘' || ch == '.' -> Unit
                Character.isLetterOrDigit(ch) -> sb.append(ch)
                else -> sb.append(' ')
            }
        }
        return sb.toString().replace(whitespaceRegex, " ").trim()
    }

    /** True when [term] appears in [normalizedText] as whole words, allowing a Hebrew prefix letter. */
    fun containsTerm(normalizedText: String, term: String): Boolean {
        if (term.isBlank()) return false
        val padded = " $normalizedText "
        if (padded.contains(" $term ")) return true
        val isHebrew = term.first() in '֐'..'׿'
        return isHebrew && prefixLetters.any { padded.contains(" $it$term ") }
    }

    private val finalForms = mapOf('ך' to 'כ', 'ם' to 'מ', 'ן' to 'נ', 'ף' to 'פ', 'ץ' to 'צ')
    private val vowelLetters = setOf('א', 'ו', 'י')

    /**
     * Spelling-tolerant form of one Hebrew word: drops the vowel letters א/ו/י (except the first letter), turns final
     * letters into regular ones and merges doubled letters. Guides spell foreign names in
     * different ways ("לבאנטה" / "לאבנטה", "ויאריאל" / "וייאריאל"); all of them share one skeleton.
     * Words without Hebrew letters are returned as they are.
     */
    fun skeletonWord(word: String): String {
        if (word.none { it in '֐'..'׿' }) return word
        val sb = StringBuilder(word.length)
        for ((i, raw) in word.withIndex()) {
            // The first letter stays: a leading א/ו/י is a consonant ("אלאבס", "ויאריאל").
            if (i > 0 && raw in vowelLetters) continue
            val ch = finalForms[raw] ?: raw
            if (sb.isNotEmpty() && sb.last() == ch) continue
            sb.append(ch)
        }
        return sb.toString()
    }

    /** [skeletonWord] applied to every word of an already normalised text. */
    fun skeleton(normalizedText: String): String =
        normalizedText.split(' ').filter { it.isNotEmpty() }.joinToString(" ") { skeletonWord(it) }

    /**
     * Like [containsTerm], but on skeletons ([skeleton]) so spelling variants of Hebrew names match.
     * Weaker evidence than an exact hit: terms whose skeleton is shorter than 3 letters never match.
     */
    fun containsTermLoose(skeletonText: String, term: String): Boolean {
        if (term.isBlank() || term.none { it in '֐'..'׿' }) return false
        val sk = skeleton(term)
        if (sk.replace(" ", "").length < 3) return false
        return containsTerm(skeletonText, sk)
    }

    /** Clubs whose English keys match one of [englishNames] (ESPN short or full name). */
    fun entriesFor(vararg englishNames: String): List<Entry> {
        val names = englishNames.map { normalize(it) }.filter { it.isNotBlank() }
        if (names.isEmpty()) return emptyList()
        nationalTeams.filter { team -> team.englishKeys.any { it in names } }.takeIf { it.isNotEmpty() }?.let { return it }
        return entries.filter { entry ->
            entry.englishKeys.any { key -> names.any { containsTerm(it, key) } }
        }.sortedByDescending { entry ->
            entry.englishKeys.filter { key -> names.any { containsTerm(it, key) } }.maxOf { it.length }
        }
    }

    /** Hebrew display name for an ESPN team, or null when the club isn't in the table. */
    fun hebrewName(vararg englishNames: String): String? =
        entriesFor(*englishNames).firstOrNull()?.let { displayNames[it.hebrew.first()] }

    /** Every normalised name a team can appear under in EPG text. */
    fun searchTerms(vararg englishNames: String): Set<String> {
        val out = linkedSetOf<String>()
        englishNames.map { normalize(it) }.filter { it.length >= 3 }.forEach { out += it }
        entriesFor(*englishNames).forEach { entry ->
            out += entry.englishKeys.filter { it.length >= 3 }
            out += entry.hebrew.filter { it.length >= 2 }
        }
        return out - tooCommon
    }

    /** Clubs from the table mentioned in [normalizedText]. */
    fun clubsMentioned(normalizedText: String): List<Entry> =
        entries.filter { entry ->
            entry.hebrew.any { containsTerm(normalizedText, it) } ||
                entry.englishKeys.any { it.length >= 4 && containsTerm(normalizedText, it) }
        }
}

/** Hebrew name when known, otherwise ESPN's full English name. */
val FootballFixture.homeNameHe: String
    get() = TeamNames.hebrewName(homeTeamFull, homeTeam) ?: homeTeamFull.ifBlank { homeTeam }

val FootballFixture.awayNameHe: String
    get() = TeamNames.hebrewName(awayTeamFull, awayTeam) ?: awayTeamFull.ifBlank { awayTeam }
