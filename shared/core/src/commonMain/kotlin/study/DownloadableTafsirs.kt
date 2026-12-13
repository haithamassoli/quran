package com.haithamassoli.aywabayan.core.study

/**
 * The catalog of tafsirs that can be downloaded separately from the data pack. Hardcoded for the same reason
 * [com.haithamassoli.aywabayan.core.Surahs] is: the list changes only with app updates, and embedding it avoids
 * a network request at startup.
 *
 * Source IDs come from https://web.wahy.net/api/catalog. Sizes and coverage are measured after import.
 * Append books only: saved choices and installed databases keep their IDs and slugs across upgrades.
 */
object DownloadableTafsirs {
    val all: List<DownloadableTafsir> =
        listOf(
            DownloadableTafsir(
                "qurtubi",
                "تفسير القُرْطبي",
                "الجامع لأحكام القرآن للقرطبي (ت 671 هـ)",
                49,
                34_570_240,
                6236,
            ),
            DownloadableTafsir(
                "ibn-ashur",
                "تفسير ابن عاشور",
                "تفسير التحرير والتنوير لابن عاشور (ت 1393 هـ)",
                51,
                46_895_104,
                6236,
            ),
            DownloadableTafsir(
                "wasit-tantawi",
                "تفسير الوسيط لطنطاوي",
                "التفسير الوسيط للقرآن الكريم لسيد طنطاوي",
                53,
                24_141_824,
                6236,
            ),
            DownloadableTafsir(
                "moyassar-ghareeb",
                "الميسر في غريب القرآن الكريم",
                "الميسر في غريب القرآن الكريم - مجمع الملك فهد (1433 هـ)",
                55,
                1_282_048,
                5084,
            ),
            DownloadableTafsir("asbab-nuzul-wahidi", "أسباب النزول للواحدي", "تحقيق الحميدان", 77, 2_088_960, 504),
            DownloadableTafsir(
                "hidayat-quran",
                "هدايات القرآن الكريم",
                "tadabbor.com - مصحف التدبر",
                78,
                4_677_632,
                6235,
            ),
            DownloadableTafsir(
                "irab-quran",
                "إعراب القرآن الكريم",
                "مركز تفسير للدراسات القرآنية",
                79,
                25_153_536,
                6236,
            ),
            DownloadableTafsir(
                "mawsua-qiraat",
                "الموسوعة القرآنية (القراءات)",
                "الموسوعة القرآنية - لإبراهيم بن إسماعيل الأبياري (ت 1414 هـ)",
                80,
                1_011_712,
                2343,
            ),
            DownloadableTafsir(
                "jalalayn",
                "تفسير الجلالين",
                "تفسير الجلالين للمحلي والسيوطي (864هـ، ت 911هـ)",
                81,
                3_776_512,
                6236,
            ),
            DownloadableTafsir(
                "siraj-ghareeb",
                "السراج في بيان غريب القرآن",
                "السراج في بيان غريب القرآن للخضيري",
                82,
                692_224,
                3654,
            ),
            DownloadableTafsir(
                "ibn-juzayy",
                "تفسير ابن جزي",
                "التسهيل لعلوم التنزيل لابن جزي (ت 741 هـ)",
                191,
                3_633_152,
                5102,
            ),
            DownloadableTafsir(
                "iji",
                "تفسير الإيجي",
                "جامع البيان في تفسير القرآن للإيجي (ت 905هـ)",
                192,
                6_225_920,
                6112,
            ),
            DownloadableTafsir(
                "ibn-abi-zamanin",
                "تفسير ابن أبي زمنين",
                "تفسير القرآن العزيز لابن أبي زمنين (ت 399 هـ)",
                193,
                2_736_128,
                5365,
            ),
            DownloadableTafsir(
                "muqatil",
                "تفسير مقاتل بن سليمان",
                "تفسير مقاتل بن سليمان (ت 150 هـ)",
                194,
                4_186_112,
                6079,
            ),
            DownloadableTafsir(
                "nasafi",
                "تفسير النسفي",
                "مدارك التنزيل وحقائق التأويل للنسفي (ت 710 هـ)",
                195,
                6_455_296,
                6108,
            ),
            DownloadableTafsir(
                "razi",
                "تفسير الرازي",
                "مفاتيح الغيب ( التفسير الكبير) للرازي (ت 606 هـ)",
                197,
                31_449_088,
                6122,
            ),
            DownloadableTafsir(
                "mawardi",
                "تفسير الماوردي (النكت والعيون)",
                "النكت والعيون للماوردي (ت 450 هـ)",
                198,
                6_823_936,
                3965,
            ),
            DownloadableTafsir(
                "wajiz-wahidi",
                "تفسير الوجيز للواحدي",
                "الوجيز في تفسير الكتاب العزيز للواحدي (ت 468 هـ)",
                199,
                1_994_752,
                5239,
            ),
            DownloadableTafsir(
                "alusi",
                "تفسير الألوسي (روح المعاني)",
                "روح المعاني في تفسير القرآن العظيم والسبع المثاني للآلوسي (ت 1270 هـ)",
                201,
                39_366_656,
                6202,
            ),
            DownloadableTafsir("asbab-nuzul-tafsir", "أسباب النزول", "مركز تفسير", 203, 851_968, 201),
            DownloadableTafsir(
                "mawsua-mathur",
                "موسوعة التفسير المأثور مع المستدرك",
                "إعداد فريق من الباحثين تحت إشراف معهد الإمام الشاطبي بجدة، الطبعة الأولى 2019م",
                204,
                55_635_968,
                6236,
            ),
            DownloadableTafsir(
                "ibn-atiyya",
                "تفسير ابن عطية",
                "المحرر الوجيز في تفسير الكتاب العزيز",
                205,
                18_161_664,
                6236,
            ),
            DownloadableTafsir(
                "tajwid-tawil",
                "أحكام التجويد في كلمات العزيز الحميد",
                "أحمد بن أحمد محمد عبد الله الطويل",
                206,
                2_600_960,
                6218,
            ),
            DownloadableTafsir("samani", "تفسير السمعاني", "أبو المظفر السمعاني", 207, 8_982_528, 6100),
            DownloadableTafsir("adwa-al-bayan", "أضواء البيان", "محمد الأمين الشنقيطي", 208, 21_811_200, 2320),
            DownloadableTafsir(
                "ibn-uthaymin",
                "تفسير القرآن لابن عثيمين",
                "محمد بن صالح العثيمين، تفريغ الدروس والمحاضرات",
                209,
                41_160_704,
                3456,
            ),
            DownloadableTafsir(
                "zad-al-masir",
                "زاد المسير في علم التفسير",
                "أبو الفرج ابن الجوزي",
                210,
                11_669_504,
                6236,
            ),
            DownloadableTafsir(
                "tafsir-balaghi",
                "موسوعة التفسير البلاغي",
                "مجمع القرآن الكريم بالشارقة",
                212,
                163_229_696,
                5835,
            ),
            DownloadableTafsir(
                "muin-tadabbur",
                "المعين على تدبر الكتاب المبين",
                "المعين، ١٤٣١ هـ",
                213,
                5_091_328,
                6236,
            ),
        )

    private val bySlug: Map<String, DownloadableTafsir> = all.associateBy { it.slug }

    /** Finds a downloadable tafsir by [slug], or `null` when it is not in the catalog. */
    fun find(slug: String): DownloadableTafsir? = bySlug[slug]
}
