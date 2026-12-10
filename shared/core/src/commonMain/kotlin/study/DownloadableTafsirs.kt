package com.haithamassoli.aywabayan.core.study

/**
 * The catalog of tafsirs that can be downloaded separately from the data pack. Hardcoded for the same reason
 * [com.haithamassoli.aywabayan.core.Surahs] is: the list changes only with app updates, and embedding it avoids
 * a network request at startup.
 *
 * The sizes and ayah counts come from `build/downloadable-tafsirs/catalog.json`, built by the tafsir builder.
 */
object DownloadableTafsirs {
    val all: List<DownloadableTafsir> =
        listOf(
            DownloadableTafsir(
                "qurtubi",
                "تفسير القُرْطبي",
                "الجامع لأحكام القرآن للقرطبي (ت 671 هـ)",
                33_136_640,
                3262,
            ),
            DownloadableTafsir(
                "ibn-ashur",
                "تفسير ابن عاشور",
                "تفسير التحرير والتنوير لابن عاشور (ت 1393 هـ)",
                46_764_032,
                3923,
            ),
            DownloadableTafsir(
                "wasit-tantawi",
                "تفسير الوسيط لطنطاوي",
                "التفسير الوسيط للقرآن الكريم لسيد طنطاوي",
                23_543_808,
                5827,
            ),
            DownloadableTafsir(
                "moyassar-ghareeb",
                "الميسر في غريب القرآن الكريم",
                "الميسر في غريب القرآن الكريم - مجمع الملك فهد (1433 هـ)",
                1_220_608,
                5085,
            ),
            DownloadableTafsir("asbab-nuzul-wahidi", "أسباب النزول للواحدي", "تحقيق الحميدان", 1_830_912, 455),
            DownloadableTafsir("hidayat-quran", "هدايات القرآن الكريم", "tadabbor.com - مصحف التدبر", 4_595_712, 6235),
            DownloadableTafsir("irab-quran", "إعراب القرآن الكريم", "مركز تفسير للدراسات القرآنية", 25_047_040, 6236),
            DownloadableTafsir(
                "mawsua-qiraat",
                "الموسوعة القرآنية (القراءات)",
                "الموسوعة القرآنية - لإبراهيم بن إسماعيل الأبياري (ت 1414 هـ)",
                974_848,
                2343,
            ),
            DownloadableTafsir(
                "jalalayn",
                "تفسير الجلالين",
                "تفسير الجلالين للمحلي والسيوطي (864هـ، ت 911هـ)",
                3_694_592,
                6236,
            ),
            DownloadableTafsir(
                "siraj-ghareeb",
                "السراج في بيان غريب القرآن",
                "السراج في بيان غريب القرآن للخضيري",
                638_976,
                3654,
            ),
            DownloadableTafsir(
                "ibn-juzayy",
                "تفسير ابن جزي",
                "التسهيل لعلوم التنزيل لابن جزي (ت 741 هـ)",
                3_563_520,
                4922,
            ),
            DownloadableTafsir("iji", "تفسير الإيجي", "جامع البيان في تفسير القرآن للإيجي (ت 905هـ)", 3_719_168, 5965),
            DownloadableTafsir(
                "ibn-abi-zamanin",
                "تفسير ابن أبي زمنين",
                "تفسير القرآن العزيز لابن أبي زمنين (ت 399 هـ)",
                2_330_624,
                5272,
            ),
            DownloadableTafsir("muqatil", "تفسير مقاتل بن سليمان", "تفسير مقاتل بن سليمان (ت 150 هـ)", 4_104_192, 6048),
            DownloadableTafsir(
                "nasafi",
                "تفسير النسفي",
                "مدارك التنزيل وحقائق التأويل للنسفي (ت 710 هـ)",
                6_373_376,
                6035,
            ),
            DownloadableTafsir(
                "razi",
                "تفسير الرازي",
                "مفاتيح الغيب ( التفسير الكبير) للرازي (ت 606 هـ)",
                31_330_304,
                5836,
            ),
            DownloadableTafsir(
                "mawardi",
                "تفسير الماوردي (النكت والعيون)",
                "النكت والعيون للماوردي (ت 450 هـ)",
                6_238_208,
                3879,
            ),
            DownloadableTafsir(
                "wajiz-wahidi",
                "تفسير الوجيز للواحدي",
                "الوجيز في تفسير الكتاب العزيز للواحدي (ت 468 هـ)",
                1_925_120,
                5175,
            ),
            DownloadableTafsir(
                "alusi",
                "تفسير الألوسي (روح المعاني)",
                "روح المعاني في تفسير القرآن العظيم والسبع المثاني للآلوسي (ت 1270 هـ)",
                39_178_240,
                5986,
            ),
            DownloadableTafsir("asbab-nuzul-tafsir", "أسباب النزول", "مركز تفسير", 712_704, 201),
            DownloadableTafsir(
                "mawsua-mathur",
                "موسوعة التفسير المأثور مع المستدرك",
                "إعداد فريق من الباحثين تحت إشراف معهد الإمام الشاطبي بجدة، الطبعة الأولى 2019م",
                37_146_624,
                5717,
            ),
            DownloadableTafsir(
                "ibn-atiyya",
                "تفسير ابن عطية",
                "المحرر الوجيز في تفسير الكتاب العزيز",
                18_063_360,
                1672,
            ),
        )

    private val bySlug: Map<String, DownloadableTafsir> = all.associateBy { it.slug }

    /** Finds a downloadable tafsir by [slug], or `null` when it is not in the catalog. */
    fun find(slug: String): DownloadableTafsir? = bySlug[slug]
}
