package com.haithamassoli.aywabayan.core.study.quranpedia

import com.haithamassoli.aywabayan.core.study.DownloadableTafsir
import com.haithamassoli.aywabayan.core.study.HostedTafsir
import com.haithamassoli.aywabayan.core.study.quranpedia.QuranpediaBook.FootnoteMark
import com.haithamassoli.aywabayan.core.study.quranpedia.QuranpediaBook.Layout

/**
 * The books of `DownloadableTafsirs` that come from الموسوعة القرآنية, which publishes its books as files for apps
 * to use: https://quranpedia.net/dumps. Sizes and coverage are measured after conversion. The first and last page
 * are those of the commentary in the printed edition the dump follows, read off the dump itself.
 */
internal val quranpediaTafsirs: List<DownloadableTafsir> =
    listOf(
        book(
            "kashshaf",
            "تفسير الكشاف",
            "الكشاف عن حقائق غوامض التنزيل للزمخشري (ت 538 هـ)",
            QuranpediaBook(346, 4_040_927, Layout.Headings),
            13_983_744,
            6233,
        ),
        book(
            "bahr-muhit",
            "البحر المحيط",
            "البحر المحيط في التفسير لأبي حيان الأندلسي (ت 745 هـ)",
            QuranpediaBook(322, 189_425_801, Layout.Headings, pages = BookPage(1, 27)..BookPage(10, 579)),
            35_229_696,
            6236,
            // The dump repeats a passage for every ayah that shares it.
            HostedTafsir("bahr-muhit-1.jsonl.gz", 7_452_959),
        ),
        book(
            "baydawi",
            "تفسير البيضاوي",
            "أنوار التنزيل وأسرار التأويل للبيضاوي (ت 685 هـ)",
            QuranpediaBook(319, 2_302_566, Layout.Headings, pages = BookPage(1, 25)..BookPage(5, 351)),
            8_986_624,
            6236,
        ),
        book(
            "abu-suud",
            "تفسير أبي السعود",
            "إرشاد العقل السليم إلى مزايا الكتاب الكريم لأبي السعود (ت 982 هـ)",
            QuranpediaBook(37, 3_482_604, Layout.Entries, hasRunningHeads = true),
            14_172_160,
            6205,
        ),
        book(
            "nazm-durar",
            "نظم الدرر",
            "نظم الدرر في تناسب الآيات والسور للبقاعي (ت 885 هـ)",
            QuranpediaBook(168, 9_429_771, Layout.Entries),
            18_673_664,
            6236,
        ),
        book(
            "durr-manthur",
            "الدر المنثور",
            "الدر المنثور في التفسير بالمأثور للسيوطي (ت 911 هـ)",
            QuranpediaBook(1499, 6_173_412, Layout.Entries),
            16_138_240,
            6236,
        ),
        book(
            "fath-qadir",
            "فتح القدير",
            "فتح القدير الجامع بين فني الرواية والدراية للشوكاني (ت 1250 هـ)",
            QuranpediaBook(343, 9_422_609, Layout.Headings, pages = BookPage(1, 17)..BookPage(5, 645)),
            23_752_704,
            6213,
        ),
        book(
            "qasimi",
            "تفسير القاسمي",
            "محاسن التأويل لجمال الدين القاسمي (ت 1332 هـ)",
            QuranpediaBook(349, 5_325_477, Layout.Headings, pages = BookPage(1, 223)..BookPage(9, 584)),
            17_600_512,
            6236,
        ),
        book(
            "fath-bayan",
            "فتح البيان",
            "فتح البيان في مقاصد القرآن لصديق حسن خان (ت 1307 هـ)",
            QuranpediaBook(
                400,
                4_497_095,
                Layout.Entries,
                FootnoteMark.Parentheses,
                BookPage(1, 37)..BookPage(15, 469),
            ),
            18_952_192,
            6232,
        ),
        book(
            "aysar-jazairi",
            "أيسر التفاسير",
            "أيسر التفاسير لكلام العلي الكبير لأبي بكر الجزائري (ت 1439 هـ)",
            QuranpediaBook(
                201,
                3_649_962,
                Layout.Openings,
                FootnoteMark.BareDigits,
                BookPage(1, 9)..BookPage(5, 633),
            ),
            11_620_352,
            6236,
        ),
        book(
            "thalabi",
            "تفسير الثعلبي",
            "الكشف والبيان عن تفسير القرآن للثعلبي (ت 427 هـ)",
            QuranpediaBook(313, 12_615_343, Layout.Headings, pages = BookPage(1, 89)..BookPage(10, 341)),
            12_595_200,
            6236,
        ),
        book(
            "thaalibi",
            "تفسير الثعالبي",
            "الجواهر الحسان في تفسير القرآن للثعالبي (ت 875 هـ)",
            QuranpediaBook(339, 4_638_982, Layout.Headings, pages = BookPage(1, 154)..BookPage(5, 643)),
            11_485_184,
            6236,
        ),
        book(
            "samarqandi",
            "تفسير السمرقندي",
            "بحر العلوم لأبي الليث السمرقندي (ت 373 هـ)",
            QuranpediaBook(324, 2_349_478, Layout.Headings, pages = BookPage(1, 13)..BookPage(3, 639)),
            9_043_968,
            6236,
        ),
        book(
            "basit-wahidi",
            "التفسير البسيط",
            "التفسير البسيط للواحدي (ت 468 هـ)",
            QuranpediaBook(
                475,
                8_243_650,
                Layout.Openings,
                FootnoteMark.Parentheses,
                BookPage(1, 431)..BookPage(24, 474),
                hasAyahNumbers = true,
            ),
            32_821_248,
            4871,
        ),
        book(
            "hidaya-makki",
            "الهداية إلى بلوغ النهاية",
            "الهداية إلى بلوغ النهاية لمكي بن أبي طالب (ت 437 هـ)",
            QuranpediaBook(
                367,
                4_352_037,
                Layout.Openings,
                FootnoteMark.Parentheses,
                BookPage(1, 77)..BookPage(1, 8516),
            ),
            10_792_960,
            6226,
        ),
        book(
            "ibn-abi-hatim",
            "تفسير ابن أبي حاتم",
            "تفسير القرآن العظيم لابن أبي حاتم الرازي (ت 327 هـ)",
            QuranpediaBook(149, 3_146_290, Layout.Openings, pages = BookPage(1, 25)..BookPage(10, 3475)),
            17_158_144,
            3969,
        ),
        book(
            "ibn-qayyim",
            "تفسير ابن القيم",
            "التفسير القيم من كلام ابن القيم (ت 751 هـ)، جمع محمد أويس الندوي",
            QuranpediaBook(
                332,
                1_246_644,
                Layout.Headings,
                pages = BookPage(1, 11)..BookPage(1, 695),
                isSelective = true,
            ),
            1_667_072,
            249,
        ),
    )

private fun book(
    slug: String,
    name: String,
    author: String,
    source: QuranpediaBook,
    sizeBytes: Long,
    ayahCount: Int,
    hosted: HostedTafsir? = null,
) = DownloadableTafsir(slug, name, author, WEB_IDS + source.id, sizeBytes, ayahCount, source, hosted)

/** Wahy's ids and the web's bundled books are far below. */
private const val WEB_IDS = 10_000
