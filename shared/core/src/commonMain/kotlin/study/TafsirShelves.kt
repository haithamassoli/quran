package com.haithamassoli.aywabayan.core.study

import com.haithamassoli.aywabayan.core.backup.IRAB_SOURCE
import com.haithamassoli.aywabayan.core.backup.NOZOOL_SOURCE

/**
 * What a tafsir is for, in the order every list of tafsirs shows: the plainest books first, for most readers, and the
 * books about one side of the text last. The names readers see are strings of each platform; [topics] are the words
 * they may search the category by.
 */
enum class TafsirCategory(
    internal val topics: String,
) {
    /** ميسّرة ومعاصرة */
    EASY("ميسرة معاصرة حديثة سهلة مبسطة واضحة للمبتدئين تدبر"),

    /** أمهات التفاسير */
    MAJOR("أمهات أصول مشهورة معتمدة كبرى"),

    /** مركّزة العبارة */
    CONCISE("مركزة العبارة مختصرة موجزة قصيرة وجيزة"),

    /** التفسير بالمأثور */
    NARRATED("بالمأثور آثار رواية روايات أحاديث حديث أسانيد السلف الصحابة التابعين"),

    /** جامعة */
    GENERAL("جامعة عامة شاملة أقوال المفسرين"),

    /** موسّعة */
    EXTENSIVE("موسعة مطولة موسوعات موسوعة كبيرة"),

    /** لغة وبلاغة */
    LANGUAGE("لغة لغوية بلاغة بيان نحو"),

    /** غريب وإعراب */
    WORDS("غريب إعراب معاني الكلمات المفردات كلمات نحو لغة"),

    /** نزول وقراءات */
    CONTEXT("نزول قراءات تجويد"),
}

/**
 * The tafsirs by [TafsirCategory] and, in each, the most widely read first. It covers every source an app can show, by
 * its id in the settings and the backup: the bundled books, those of [DownloadableTafsirs], and the pack's
 * [IRAB_SOURCE] and [NOZOOL_SOURCE]. A new book of the catalog gets its place here.
 */
object TafsirShelves {
    /** The ids of each category's tafsirs, in order. */
    val all: Map<TafsirCategory, List<String>> = shelves.mapValues { (_, books) -> books.map { it.source } }

    private val places: Map<String, Place> =
        shelves.entries
            .flatMap { (category, books) -> books.map { category to it } }
            .mapIndexed { index, (category, book) -> book.source to Place(index, category, book) }
            .toMap()

    /** A book this version does not know, from a newer data pack, is one of the general ones. */
    fun categoryOf(source: String): TafsirCategory = places[source]?.category ?: TafsirCategory.GENERAL

    /** [items] in the order of the shelves; [source] is the id of an item's tafsir. */
    fun <T> sorted(
        items: List<T>,
        source: (T) -> String,
    ): List<T> = items.sortedWith(compareBy({ categoryOf(source(it)) }, { places[source(it)]?.index ?: Int.MAX_VALUE }))

    /** [items] under their categories, in the order of the shelves, without the categories that have none. */
    fun <T> grouped(
        items: List<T>,
        source: (T) -> String,
    ): Map<TafsirCategory, List<T>> = sorted(items, source).groupBy { categoryOf(source(it)) }

    internal fun find(source: String): ShelvedTafsir? = places[source]?.book

    private class Place(
        val index: Int,
        val category: TafsirCategory,
        val book: ShelvedTafsir,
    )
}

/**
 * What the search knows of a tafsir besides the name and the author line the apps show.
 *
 * @property centuries the hijri century its author died in, or it was published in when its authors are of our time.
 * @property names other names of the book and its author, as readers type them, the whole formal title included when
 *   neither line shows it.
 * @property topics what the book is known for.
 */
internal class ShelvedTafsir(
    val source: String,
    val centuries: List<Int>,
    val names: List<String>,
    val topics: String,
)

private fun book(
    source: String,
    century: Int,
    vararg names: String,
    topics: String = "",
) = ShelvedTafsir(source, listOf(century), names.asList(), topics)

private const val MODERN = 15

private val shelves: Map<TafsirCategory, List<ShelvedTafsir>> =
    mapOf(
        TafsirCategory.EASY to
            listOf(
                book("mokhtasar", MODERN, "المختصر", "mukhtasar"),
                book("moyassar", MODERN, "الميسر", "مجمع الملك فهد", "muyassar"),
                book("saadi", 14, "تيسير الكريم الرحمن", "عبد الرحمن بن ناصر السعدي", "saadi"),
                book("aysar-jazairi", MODERN, "أبو بكر الجزائري", "jazairi"),
                book("ibn-uthaymin", MODERN, "ابن عثيمين", "uthaymeen", topics = "فقه فوائد"),
                book("wasit-tantawi", MODERN, "محمد سيد طنطاوي", "شيخ الأزهر", "tantawi"),
                book("muin-tadabbur", MODERN, "مجد مكي"),
                book("hidayat-quran", MODERN, "مصحف التدبر", topics = "هدايات فوائد"),
            ),
        TafsirCategory.MAJOR to
            listOf(
                book(
                    "tabary",
                    4,
                    "محمد بن جرير",
                    "ابن جرير الطبري",
                    "أبو جعفر الطبري",
                    "tabari",
                    topics = "مأثور آثار أسانيد",
                ),
                book("katheer", 8, "إسماعيل بن عمر بن كثير", "ibn kathir", topics = "مأثور أحاديث"),
                book("qurtubi", 7, "أبو عبد الله القرطبي", "qurtubi", topics = "أحكام فقه فقهي"),
                book("baghawy", 6, "الحسين بن مسعود البغوي", "baghawi", topics = "مأثور"),
            ),
        TafsirCategory.CONCISE to
            listOf(
                ShelvedTafsir(
                    "jalalayn",
                    listOf(9, 10),
                    listOf("جلال الدين المحلي", "جلال الدين السيوطي", "jalalayn"),
                    topics = "",
                ),
                book("baydawi", 7, "ناصر الدين البيضاوي", "baydawi", topics = "لغة"),
                book("nasafi", 8, "أبو البركات النسفي", "nasafi", topics = "لغة"),
                book("wajiz-wahidi", 5, "أبو الحسن الواحدي", "wahidi"),
                book("iji", 10, "معين الدين الإيجي", "iji"),
                book("ibn-abi-zamanin", 4, "ابن أبي زمنين"),
            ),
        TafsirCategory.NARRATED to
            listOf(
                book("mawsua-mathur", MODERN, "معهد الشاطبي", topics = "موسوعات"),
                book("durr-manthur", 10, "در منثور", "جلال الدين السيوطي", "suyuti"),
                book("ibn-abi-hatim", 4, "ابن أبي حاتم الرازي"),
                book("muqatil", 2, "مقاتل البلخي", "muqatil", topics = "أقدم التفاسير"),
            ),
        TafsirCategory.GENERAL to
            listOf(
                book("zad-al-masir", 6, "ابن الجوزي", "ibn al jawzi"),
                book("fath-qadir", 13, "محمد بن علي الشوكاني", "shawkani", topics = "أحكام فقه لغة"),
                book("mawardi", 5, "أبو الحسن الماوردي", "mawardi"),
                book("samani", 5, "أبو المظفر السمعاني", "samani", topics = "عقيدة"),
                book("ibn-juzayy", 8, "ابن جزي الكلبي", "ibn juzayy"),
                book("qasimi", 14, "جمال الدين القاسمي", "qasimi"),
                book("samarqandi", 4, "أبو الليث السمرقندي", "samarqandi"),
                book("thalabi", 5, "أبو إسحاق الثعلبي", "thalabi", topics = "قصص آثار"),
                book("thaalibi", 9, "أبو زيد الثعالبي", "عبد الرحمن الثعالبي", "thaalibi"),
                book("hidaya-makki", 5, "مكي بن أبي طالب القيسي", "makki"),
                book("fath-bayan", 14, "القنوجي", "صديق حسن خان", "qannuji"),
                book("ibn-qayyim", 8, "ابن قيم الجوزية", "ibn qayyim", topics = "منتقاة مختارات عقيدة"),
            ),
        TafsirCategory.EXTENSIVE to
            listOf(
                book(
                    "razi",
                    7,
                    "التفسير الكبير",
                    "فخر الدين الرازي",
                    "الفخر الرازي",
                    "razi",
                    topics = "عقيدة كلام عقلي",
                ),
                // «آلوسي» alone: the search takes the beginning of that word for an article.
                book("alusi", 13, "آلوسي", "شهاب الدين الآلوسي", "أبو الثناء الآلوسي", "alusi", topics = "لغة"),
                book(
                    "adwa-al-bayan",
                    14,
                    "تفسير القرآن بالقرآن",
                    "أضواء البيان في إيضاح القرآن بالقرآن",
                    "shanqiti",
                    topics = "أحكام فقه أصول",
                ),
                book(
                    "muharrar",
                    MODERN,
                    "الدرر السنية",
                    "علوي السقاف",
                    "علوي بن عبد القادر السقاف",
                    "dorar",
                    "muharrar",
                    topics = "غريب إعراب بلاغة فوائد مناسبات معاصر حديث",
                ),
                book("nazm-durar", 9, "برهان الدين البقاعي", "biqai", topics = "مناسبات المناسبة ترتيب بلاغة"),
            ),
        TafsirCategory.LANGUAGE to
            listOf(
                book("ibn-ashur", 14, "محمد الطاهر بن عاشور", "ابن عاشور", "ibn ashur", topics = "مقاصد"),
                book("kashshaf", 6, "جار الله الزمخشري", "zamakhshari", topics = "إعجاز"),
                book("ibn-atiyya", 6, "ابن عطية الأندلسي", "ibn atiyya", topics = "قراءات"),
                book("bahr-muhit", 8, "أبو حيان الأندلسي", "abu hayyan", topics = "إعراب قراءات"),
                book("abu-suud", 10, "أبو السعود العمادي", "abu suud", topics = "إعجاز"),
                book("basit-wahidi", 5, "أبو الحسن الواحدي", "wahidi"),
                book("tafsir-balaghi", MODERN, topics = "إعجاز موسوعات"),
            ),
        TafsirCategory.WORDS to
            listOf(
                book("siraj-ghareeb", MODERN, "محمد الخضيري"),
                book("moyassar-ghareeb", MODERN, "مجمع الملك فهد"),
                book("irab-quran", MODERN),
                book(IRAB_SOURCE, MODERN),
            ),
        TafsirCategory.CONTEXT to
            listOf(
                book("asbab-nuzul-wahidi", 5, "أبو الحسن الواحدي", "wahidi"),
                book("asbab-nuzul-tafsir", MODERN),
                book(NOZOOL_SOURCE, MODERN),
                book("mawsua-qiraat", MODERN, "إبراهيم الأبياري"),
                book("tajwid-tawil", MODERN, "أحمد الطويل"),
            ),
    )
