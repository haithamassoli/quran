package com.haithamassoli.aywabayan.core.practice

/**
 * The reciters of the listening mode and of «استمع وردّد». Hardcoded for the same reason as
 * [com.haithamassoli.aywabayan.core.study.DownloadableTafsirs]: the list changes only with app updates, and holding it
 * avoids a network request at startup.
 *
 * They are the voices of Wahy's catalog (https://web.wahy.net/api/catalog), with them the other reciters MP3Quran
 * (https://docs.mp3quran.net) offers with timings, in every riwaya it times, and those of Itqan (https://cms.itqan.dev)
 * that neither has. Another riwaya than Hafs has its own tag: its words differ from the mushaf's here and there, and
 * [AyahNumbering] moves its ayahs to the mushaf's count. The six the app started with come first and keep their
 * EveryAyah recordings, and after the eleventh the others are in the order of their names, «ال» aside.
 *
 * Where Wahy's own source does not serve, the same voice comes from elsewhere. Its streams no longer answer, a few of
 * its files of Yassin Al-Jazaery are broken, and MP3Quran's timings are the better ones of Al-Aloosi and most of Warsh:
 * those play MP3Quran's files with the timings made for them. Ayman Suwaid's teaching recording is EveryAyah's, for
 * Wahy's timings miss most of al-Qiyamah, and so is Karim Mansoori's.
 *
 * A partial voice ([Reciter.partial]) lists the surahs whose timings fit their file and whose file can be sought, which
 * can be far fewer than the source has. A surah was left out when
 * - the source has no timings of it, or ones that are not of its file, or that miss the pauses between the ayahs, as
 *   most of Muhammad Rifat's;
 * - its bitrate varies, or its frames are cut short of their bitrate, by which a stream is sought more than a second
 *   off: another ayah than the marked one is heard. Most long surahs of the partial voices are missing for the latter.
 *   Itqan has such recitations in a second encoding without that fault ([SurahTiming.Itqan.quality]), timed for some.
 *
 * Left out altogether: the audio tafsir and the translated recitation, which are not recitations alone; Ahmed Anwar,
 * whose files no source has with timings that fit; of MP3Quran's, whoever has fewer than two surahs that pass (Haroon
 * Baqai, Abdullah Al-Mishal, Rachid Belalia's Warsh, Deeban's Khalaf and the Malay reciters with a few surahs); and of
 * Itqan's, Moftah Al-Sultany and Saber Abdulhakam, which it does not time, and Abdulrahman As-Suwayid, whom MP3Quran has
 * more of. Another recording of a voice in the same riwaya is left out too, MP3Quran's mujawwad and teaching ones
 * included, but for those of Wahy's catalog and the second murattal of Al-Minshawi. Two ayahs of Parhizgar at EveryAyah
 * are cut short.
 *
 * Every surah file and its timings were checked against the ayah count when an entry was added; a few ayahs without a
 * time of their own are played with the ayah before (see [RecitationAudio.PerSurah]). Sizes are the sum of the surah
 * files, or of the ayah files (of a tenth of them scaled up for the first eleven).
 *
 * Never remove a voice: [Reciter.id] names saved choices and downloads.
 */
object Reciters {
    val all: List<Reciter> = catalog

    fun find(id: String): Reciter? = all.find { it.id == id }

    /** For an id that came from [all]; anything else, such as a path, is refused. */
    fun require(id: String): Reciter = find(id) ?: throw NoSuchElementException("Unknown reciter $id")

    /**
     * Who to hear [surah] from when it is the surah that was asked for, as from the mushaf: [voice], or if it does not
     * have it a whole recording of the same person: in the same riwaya, else in Hafs, the riwaya of the mushaf's text.
     * Any third riwaya would be neither what was chosen nor what is read, so the first voice is heard instead.
     */
    fun forSurah(
        surah: Int,
        voice: Reciter,
    ): Reciter =
        voice.takeIf { it.recites(surah) }
            ?: whole(voice.person, voice.riwaya)
            ?: whole(voice.person, Riwaya.HAFS)
            ?: all.first()

    private fun whole(
        person: String,
        riwaya: Riwaya,
    ): Reciter? = all.find { it.complete && it.person == person && it.riwaya == riwaya }
}

/** Apart from [Reciters], which would be too large a class with it: the list is data and only grows. */
private val catalog: List<Reciter> =
    listOf(
        Reciter(
            "husary",
            "محمود خليل الحصري",
            RecitationAudio.PerAyah("Husary_128kbps"),
            2_515_189_002,
        ),
        Reciter(
            "minshawi",
            "محمد صدّيق المنشاوي",
            RecitationAudio.PerAyah("Minshawy_Murattal_128kbps"),
            1_689_979_622,
        ),
        Reciter(
            "alafasy",
            "مشاري راشد العفاسي",
            RecitationAudio.PerAyah("Alafasy_128kbps"),
            1_752_422_682,
        ),
        Reciter(
            "abdulbasit",
            "عبد الباسط عبد الصمد",
            RecitationAudio.PerAyah("Abdul_Basit_Murattal_64kbps"),
            928_128_413,
        ),
        Reciter(
            "sudais",
            "عبد الرحمن السديس",
            RecitationAudio.PerAyah("Abdurrahmaan_As-Sudais_64kbps"),
            621_640_714,
        ),
        Reciter(
            "shuraym",
            "سعود الشريم",
            RecitationAudio.PerAyah("Saood_ash-Shuraym_128kbps"),
            1_075_384_646,
        ),
        Reciter(
            "minshawi-mujawwad",
            "محمد صدّيق المنشاوي",
            RecitationAudio.PerAyah("Minshawy_Mujawwad_64kbps"),
            1_744_358_353,
            recording = "مجوّد",
        ),
        Reciter(
            "shaatree",
            "أبو بكر الشاطري",
            RecitationAudio.PerAyah("Abu_Bakr_Ash-Shaatree_64kbps"),
            772_223_789,
        ),
        Reciter(
            "husary-muallim",
            "محمود خليل الحصري",
            RecitationAudio.PerAyah("Husary_Muallim_128kbps"),
            2_809_221_527,
            recording = "المصحف المعلّم",
        ),
        Reciter(
            "hani-rifai",
            "هاني الرفاعي",
            RecitationAudio.PerAyah("Hani_Rifai_64kbps"),
            752_603_521,
        ),
        Reciter(
            "tablaway",
            "محمد محمود الطبلاوي",
            RecitationAudio.PerAyah("Mohammad_al_Tablaway_64kbps"),
            875_458_797,
        ),
        Reciter(
            "ibrahim-al-akhdar",
            "إبراهيم الأخضر",
            RecitationAudio.PerSurah(
                "https://mirrors.quranicaudio.com/qurancomplex/ibrahim_alakhdar/{surah3}.mp3",
                SurahTiming.Wahy(32),
            ),
            480_855_137,
        ),
        mp3Quran("ibrahim-bahoul", "إبراهيم بحول", 870_348_772, partial = surahs("17-28 33-114")),
        mp3Quran(
            "ibrahim-jibreen",
            "إبراهيم الجبرين",
            1_040_630_097,
            partial = surahs("1-3 6-8 10 12-15 17 20-22 24-27 30 32-35 39-41 44-55 57-74 76-92 94-98 100 103-114"),
        ),
        mp3Quran("ibrahim-jormy", "إبراهيم الجرمي", 164, 1_652_316_307),
        mp3Quran("ibrahim-dosari", "إبراهيم الدوسري", 232, 2_133_041_581, folder = "ibrahim-dosari/r2"),
        Reciter(
            "ibrahim-al-dosari-warsh",
            "إبراهيم الدوسري",
            RecitationAudio.PerSurah(
                "https://mirrors.quranicaudio.com/mp3quran/warsh/ibrahim_dosari/{surah3}.mp3",
                SurahTiming.Wahy(80),
                Riwaya.WARSH,
            ),
            549_054_344,
            recording = "رواية ورش",
        ),
        mp3Quran("ibrahim-saadan", "إبراهيم السعدان", 708_723_341, partial = surahs("1 4-9 11-12 15-16 19-20 78-114")),
        mp3Quran("ibrahim-shahri", "إبراهيم الشهري", 10911, 2_310_943_403),
        mp3Quran("ibrahim-asiri", "إبراهيم العسيري", 3, 1_727_299_250),
        mp3Quran(
            "ibrahim-kshidan-qalun",
            "إبراهيم كشيدان",
            3_363_939_903,
            folder = "ibrahim-kshidan/r1",
            partial = surahs("1-5 7-29 31-114"),
            riwaya = Riwaya.QALUN,
        ),
        mp3Quran("ahmad-hudhaifi", "أحمد الحذيفي", 1_644_547_206, partial = surahs("1-32 34-36 38-39 41-45 47-114")),
        mp3Quran("ahmad-hawashi", "أحمد الحواشي", 6, 1_308_043_111),
        Reciter(
            "ahmed-khalil-shahin",
            "أحمد خليل شاهين",
            RecitationAudio.PerSurah(
                "https://audio.ayah.app/shahin/{surah3}-1.mp3",
                SurahTiming.Wahy(75),
            ),
            1_661_171_202,
        ),
        mp3Quran("ahmad-deeban", "أحمد ديبان", 265, 3_890_584_816),
        mp3Quran(
            "ahmad-deeban-shubah",
            "أحمد ديبان",
            1_389_643_118,
            folder = "ahmad-deeban/r2",
            partial = surahs("1-8 10-114"),
            riwaya = Riwaya.SHUBAH,
        ),
        mp3Quran(
            "ahmad-deeban-warsh",
            "أحمد ديبان",
            4_183_442_389,
            folder = "ahmad-deeban/r7",
            partial = surahs("1-6 8-17 19-114"),
            riwaya = Riwaya.WARSH,
        ),
        mp3Quran("ahmad-deeban-qalun", "أحمد ديبان", 3_810_522_307, folder = "ahmad-deeban/r5", riwaya = Riwaya.QALUN),
        mp3Quran("ahmad-deeban-bazzi", "أحمد ديبان", 3_392_350_879, folder = "ahmad-deeban/r4", riwaya = Riwaya.BAZZI),
        mp3Quran(
            "ahmad-deeban-qunbul",
            "أحمد ديبان",
            3_232_632_229,
            folder = "ahmad-deeban/r3",
            partial = surahs("1-46 48-54 56-77 79-114"),
            riwaya = Riwaya.QUNBUL,
        ),
        mp3Quran(
            "ahmad-deeban-duri",
            "أحمد ديبان",
            3_726_518_237,
            folder = "ahmad-deeban/r6",
            riwaya = Riwaya.DURI_ABU_AMR,
        ),
        mp3Quran(
            "ahmad-deeban-susi",
            "أحمد ديبان",
            39_950_283,
            folder = "ahmad-deeban/r9",
            partial = surahs("1 82 86-88 93-95 99 102-103 106 108-114"),
            riwaya = Riwaya.SUSI,
        ),
        mp3Quran(
            "ahmad-deeban-duri-kisai",
            "أحمد ديبان",
            15_192_965,
            folder = "ahmad-deeban/r10",
            partial = surahs("1 94-95 103 105-106 108-110 112-114"),
            riwaya = Riwaya.DURI_KISAI,
        ),
        mp3Quran(
            "ahmad-deeban-ibn-jammaz",
            "أحمد ديبان",
            16_230_421,
            folder = "ahmad-deeban/r13",
            partial = surahs("1 93 100 102-103 109-114"),
            riwaya = Riwaya.IBN_JAMMAZ,
        ),
        mp3Quran("ahmad-saud", "أحمد سعود", 38_352_698, partial = surahs("85-114")),
        mp3Quran("ahmad-suwailem", "أحمد السويلم", 252, 2_262_743_764),
        mp3Quran("ahmad-saber", "أحمد صابر", 8, 782_837_619),
        mp3Quran(
            "ahmad-humaid",
            "أحمد طالب بن حميد",
            137,
            1_171_071_505,
            partial = surahs("1-8 10-13 15 18-22 25-32 34-114"),
        ),
        mp3Quran("ahmad-tarabulsi", "أحمد الطرابلسي", 201, 3_277_942_396, folder = "ahmad-tarabulsi/r2"),
        mp3Quran(
            "ahmad-tarabulsi-qalun",
            "أحمد الطرابلسي",
            429_043_040,
            folder = "ahmad-tarabulsi/r1",
            partial = surahs("1 3 5 8 13-14 28-29 61-66 69-114"),
            riwaya = Riwaya.QALUN,
        ),
        mp3Quran("ahmad-amer", "أحمد عامر", 203, 4_030_963_901),
        itqan(
            "ahmad-jadouri",
            "أحمد عبد الناصر الجادوري",
            SurahTiming.Itqan(123, "1.1"),
            153_725_809,
            partial = surahs("1 52 54 61-114"),
        ),
        itqan(
            "ahmad-obaidi",
            "أحمد العبيدي",
            SurahTiming.Itqan(40, "1.1"),
            145_998_075,
            partial = surahs("1 52 61-114"),
        ),
        Reciter(
            "ahmed-al-ajamy",
            "أحمد العجمي",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/ahmed_ibn_3ali_al-3ajamy/{surah3}.mp3",
                SurahTiming.Wahy(25),
            ),
            1_897_834_598,
        ),
        mp3Quran("ahmad-masarawi", "أحمد عيسى المعصراوي", 289, 1_298_235_415),
        Reciter(
            "ahmed-naina",
            "أحمد نعينع",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/ahmad_nauina/{surah3}.mp3",
                SurahTiming.Wahy(24),
            ),
            1_743_928_981,
        ),
        mp3Quran("ahmad-nufais", "أحمد النفيس", 259, 1_986_934_769),
        mp3Quran("idrees-abkar", "إدريس أبكر", 12, 1_787_989_287, former = surahs("33")),
        itqan("osama-abuzaid", "أسامة أبو زيد", SurahTiming.Itqan(193, "1.0"), 2_064_481_569, folder = "101/"),
        mp3Quran(
            "islam-sobhi",
            "إسلام صبحي",
            253,
            1_310_847_614,
            partial =
                surahs(
                    "1-16 18-20 22 26-28 31-36 41-44 46 50-51 53-56 58-61 63-64 66-71 73 75-94 96-97 102-103 112-114",
                ),
        ),
        Reciter(
            "akram-al-aalakmi",
            "أكرم العلاقمي",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/akram_al_alaqmi/{surah3}.mp3",
                SurahTiming.Wahy(26),
            ),
            1_619_614_474,
        ),
        mp3Quran("anas-emadi", "أنس العمادي", 314, 1_481_354_299),
        mp3Quran("anas-almalik", "أنس المالك", 1_268_527_218, partial = surahs("2-19 22-25 27-114")),
        itqan(
            "anas-maiman",
            "أنس الميمان",
            SurahTiming.Itqan(182, "1.0", "128kbps-with-effects"),
            1_730_480_470,
            folder = "96/",
        ),
        Reciter(
            "ayman-suwaid",
            "أيمن سويد",
            RecitationAudio.PerAyah("Ayman_Sowaid_64kbps"),
            1_190_120_408,
            recording = "تعليمي",
        ),
        mp3Quran("badr-turki", "بدر التركي", 254, 2_163_073_534),
        itqan(
            "buraik-qarni",
            "بريك القرني",
            SurahTiming.Itqan(36, "1.0", "with-fx"),
            1_529_508_574,
            folder = "82/",
            partial = surahs("1-2 4-114"),
        ),
        Reciter(
            "bandar-baleela",
            "بندر بليلة",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/bandar_baleela/complete/{surah3}.mp3",
                SurahTiming.Wahy(73),
            ),
            1_672_190_486,
        ),
        mp3Quran("peshawa-kurdi", "بيشه وا قادر الكردي", 268, 2_128_293_543),
        Reciter(
            "tawfeeq-as-sayegh",
            "توفيق الصائغ",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/tawfeeq_bin_saeed-as-sawaaigh/{surah3}.mp3",
                SurahTiming.Wahy(64),
            ),
            1_469_630_720,
        ),
        mp3Quran("jamaluddin-zailai", "جمال الدين الزيلعي", 27_058_255, partial = surahs("32 67 70 73")),
        mp3Quran("jamal-abdullah", "جمال شاكر عبد الله", 18, 648_139_148),
        mp3Quran("jamaan-osaimi", "جمعان العصيمي", 181, 1_049_622_698),
        mp3Quran("junaid-abdullah", "جنيد آدم عبد الله", 10908, 1_821_026_083),
        mp3Quran("hatem-waer", "حاتم فريد الواعر", 163, 1_507_758_441),
        mp3Quran("hassan-daghriri", "حسن الدغريري", 10905, 1_515_684_852),
        mp3Quran("hassan-saleh", "حسن صالح", 299, 1_420_530_823, former = surahs("42")),
        mp3Quran(
            "hussain-sheikh",
            "حسين آل الشيخ",
            162,
            1_144_843_290,
            partial = surahs("1-17 19-26 29-32 34-83 85-114"),
            former = surahs("56"),
        ),
        mp3Quran(
            "husayni-azazi",
            "الحسيني العزازي",
            82_576_823,
            partial = surahs("81-82 84-88 90-114"),
            recording = "المصحف المعلّم",
        ),
        mp3Quran(
            "hamad-daghriri",
            "حمد الدغريري",
            555_559_832,
            partial = surahs("1 12 19 21 23 27 29 31 36 38-42 45-114"),
        ),
        Reciter(
            "khalid-al-jalil",
            "خالد الجليل",
            RecitationAudio.PerSurah(
                "https://mirrors.quranicaudio.com/tvquran/khalid_jalil/{surah3}.mp3",
                SurahTiming.Wahy(76),
            ),
            1_975_682_282,
        ),
        Reciter(
            "khalid-al-juhaimy",
            "خالد الجهيمي",
            RecitationAudio.PerSurah(
                "https://audio.ayah.app/juhaim/{surah3}-1.mp3",
                SurahTiming.Wahy(70),
            ),
            1_799_234_772,
        ),
        mp3Quran("khalid-ziyadi", "خالد الزيادي", 10909, 4_508_605_295),
        mp3Quran("khalid-sharekh", "خالد الشارخ", 173_840_384, partial = surahs("5 15 68-98 100-114")),
        mp3Quran("khalid-shuraimi", "خالد الشريمي", 162_152_064, partial = surahs("1 43-114")),
        Reciter(
            "khalid-al-qahtaanee",
            "خالد عبد الله القحطاني",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/khaalid_al-qahtaanee/{surah3}.mp3",
                SurahTiming.Wahy(34),
            ),
            2_356_616_627,
        ),
        mp3Quran("khalid-abdulkafi", "خالد عبد الكافي", 22, 1_286_225_930),
        mp3Quran(
            "khalid-ghamdi",
            "خالد الغامدي",
            226,
            1_198_142_112,
            partial = surahs("1 3-37 39 41-43 45-47 49-55 57-71 73 75-77 80 82-83 85-95 97-99 101-114"),
            former = surahs("4 7 9 13-14"),
        ),
        mp3Quran("khalid-mohammadi", "خالد كريم محمدي", 295, 1_173_520_183),
        Reciter(
            "khaled-al-muhanna",
            "خالد المهنا",
            RecitationAudio.PerSurah(
                "https://mirrors.quranicaudio.com/qurancomplex/khaled_almuhanna/{surah3}.mp3",
                SurahTiming.Wahy(52),
            ),
            1_108_989_186,
        ),
        mp3Quran("khalid-wahaibi", "خالد الوهيبي", 86_618_611, partial = surahs("12-14 16 20 32")),
        Reciter(
            "khalefa-al-tunaiji",
            "خليفة الطنيجي",
            RecitationAudio.PerSurah(
                "https://mirrors.quranicaudio.com/mp3quran/khalifah_taniji/{surah3}.mp3",
                SurahTiming.Wahy(46),
            ),
            1_617_675_999,
        ),
        mp3Quran("dawood-hamza", "داود حمزة", 25, 1_385_866_104),
        mp3Quran(
            "dokali-alim-qalun",
            "الدوكالي محمد العالم",
            1_573_666_391,
            folder = "dokali-alim/r1",
            riwaya = Riwaya.QALUN,
        ),
        mp3Quran("rami-duais", "رامي الدعيس", 230, 3_485_831_297),
        mp3Quran(
            "rachid-ifrad-warsh",
            "رشيد إفراد",
            886_206_943,
            folder = "rachid-ifrad/r1",
            partial = surahs("1 12-14 18 20 22 25-31 33 35-43 46-49 67 69-71 75 79 82 86-89 93-94 104 109 112"),
            riwaya = Riwaya.WARSH,
        ),
        mp3Quran("rachid-belalia", "رشيد بلعالية", 13_629_243, folder = "rachid-belalia/r2", partial = surahs("49-50")),
        mp3Quran("raad-kurdi", "رعد محمد الكردي", 221, 1_997_725_372),
        mp3Quran(
            "ramadan-shakoor",
            "رمضان شكور",
            307_693_490,
            partial = surahs("1-2 9 12 24 49 51 60 63 68-72 82-109 111-114"),
        ),
        mp3Quran("zamri-abdullah", "زامري عبد الله", 16_602_083, partial = surahs("61 67 76")),
        mp3Quran("zakaria-hamama", "زكريا حمامة", 9_030_858, partial = surahs("76 85")),
        mp3Quran("zaki-daghistani", "زكي داغستاني", 33, 2_358_244_057),
        mp3Quran("zain-ahmad", "الزين محمد أحمد", 13, 1_012_791_137),
        mp3Quran(
            "sami-hassan",
            "سامي الحسن",
            224_978_420,
            partial = surahs("1 19 24 26-27 32 34 50 55 81-82 86-88 91-95 97 102 104-105 109-112"),
        ),
        mp3Quran("sami-dosari", "سامي الدوسري", 409_828_066, partial = surahs("2 8-9 12-14 33-35 39-41 78-114")),
        itqan("sami-sulami", "سامي السلمي", SurahTiming.Itqan(41, "1.1"), 156_590_409, partial = surahs("1 61-114")),
        Reciter(
            "saad-al-ghamadi",
            "سعد الغامدي",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/sa3d_al-ghaamidi/complete/128kbps/{surah3}.mp3",
                SurahTiming.Wahy(30),
            ),
            1_448_565_191,
        ),
        mp3Quran("saad-muqrin", "سعد المقرن", 257, 1_014_588_061),
        mp3Quran("salman-siddiq", "سلمان الصديق", 1_535_662_156, partial = surahs("1-41 46-114")),
        mp3Quran(
            "salman-otaibi",
            "سلمان العتيبي",
            559_172_736,
            partial = surahs("1-3 10-11 19 23 25 32 36 38 40 46 52 55-56 58-59 61-64 66-82 84-89 91-114"),
        ),
        Reciter(
            "sahl-yasin",
            "سهل ياسين",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/sahl_yaaseen/{surah3}.mp3",
                SurahTiming.Wahy(40),
            ),
            1_402_161_455,
        ),
        mp3Quran("sayed-hashemi", "سيد أحمد هاشمي", 294, 1_238_633_065),
        mp3Quran("sayed-ramadan", "سيد رمضان", 36, 1_444_047_239),
        mp3Quran("shaban-sayyad", "شعبان الصياد", 5_972_382, partial = surahs("87 91 94-97 99-105")),
        mp3Quran("shirzad-taher", "شيرزاد عبد الرحمن طاهر", 38, 1_665_483_181),
        Reciter(
            "sabir-abdulhakam",
            "صابر عبد الحكم",
            RecitationAudio.PerSurah(
                "https://resources.surahpedia.com/abdulhakam/{surah3}.mp3",
                SurahTiming.Wahy(68),
            ),
            1_678_695_985,
        ),
        mp3Quran(
            "sabir-abdulhakam-shubah",
            "صابر عبد الحكم",
            4_673_009_923,
            folder = "saber-abdulhakam/r7",
            partial = surahs("1-57 59-114"),
            riwaya = Riwaya.SHUBAH,
            recording = "رواية شعبة، مجوّد",
        ),
        mp3Quran(
            "sabir-abdulhakam-qalun",
            "صابر عبد الحكم",
            4_033_571_460,
            folder = "saber-abdulhakam/r10",
            riwaya = Riwaya.QALUN,
            recording = "رواية قالون، مجوّد",
        ),
        mp3Quran(
            "sabir-abdulhakam-duri",
            "صابر عبد الحكم",
            4_149_596_864,
            folder = "saber-abdulhakam/r4",
            riwaya = Riwaya.DURI_ABU_AMR,
        ),
        mp3Quran(
            "saleh-talib",
            "صالح آل طالب",
            41,
            180_350_712,
            partial = surahs("1 25 34 38-39 44-47 55-61 70 72-86"),
        ),
        mp3Quran("saleh-shamrani", "صالح الشمراني", 1_079_103_831, partial = surahs("1-78 80-114")),
        mp3Quran("saleh-sahood", "صالح الصاهود", 40, 1_548_082_569),
        mp3Quran("saleh-quraishi", "صالح القريشي", 306, 3_925_251_642),
        mp3Quran("saleh-habdan", "صالح الهبدان", 42, 2_303_098_279),
        Reciter(
            "salah-al-budair",
            "صلاح البدير",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/salahbudair/{surah3}.mp3",
                SurahTiming.Wahy(42),
            ),
            1_786_131_512,
        ),
        Reciter(
            "salaah-bukhatir",
            "صلاح بوخاطر",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/salaah_bukhaatir/{surah3}.mp3",
                SurahTiming.Wahy(41),
            ),
            1_362_672_918,
        ),
        mp3Quran("salah-musalli", "صلاح مصلي", 192_320_329, partial = surahs("50 67-114")),
        mp3Quran("salah-hashim", "صلاح الهاشم", 44, 1_546_646_406),
        mp3Quran(
            "salah-hashim-qalun",
            "صلاح الهاشم",
            85_720_562,
            folder = "salah-hashim/r2",
            partial = surahs("1 12 40 50 53 75-76"),
            riwaya = Riwaya.QALUN,
        ),
        mp3Quran(
            "tareq-daawob-qalun",
            "طارق عبد الغني دعوب",
            718_171_624,
            folder = "tareq-daawob/r1",
            riwaya = Riwaya.QALUN,
        ),
        itqan(
            "dhafar-qulaib",
            "ظفر القليب",
            SurahTiming.Itqan(14, "1.0", "with-fx"),
            1_746_760_134,
            folder = "55/",
            partial = surahs("1-21 23-114"),
        ),
        mp3Quran("adel-rayyan", "عادل ريان", 48, 1_439_778_675),
        mp3Quran("adel-kalbani", "عادل الكلباني", 160, 1_239_791_492),
        mp3Quran("asim-luhaidan", "عاصم اللحيدان", 10922, 1_590_838_878, former = surahs("3")),
        itqan(
            "atef-abduljawad",
            "عاطف مفتاح عبد الجواد",
            SurahTiming.Itqan(127, "1.1"),
            158_202_761,
            partial = surahs("1 32 44 49-54 60-114"),
        ),
        mp3Quran("abdullah-bukhari", "عبد الله بخاري", 525_053_988, partial = surahs("1-2 37-38 44-45 47-57 59-114")),
        mp3Quran(
            "abdullah-buraimi",
            "عبد الله البريمي",
            275_361_713,
            partial = surahs("1 19 23-25 31-32 36 55 57 61-66 69-114"),
        ),
        Reciter(
            "abdullah-basfar",
            "عبد الله بصفر",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/abdullaah_basfar/archive/{surah3}.mp3",
                SurahTiming.Wahy(20),
            ),
            1_721_813_198,
        ),
        mp3Quran("abdullah-buaijan", "عبد الله البعيجان", 58, 1_191_364_042),
        Reciter(
            "abdullah-al-juhaynee",
            "عبد الله الجهني",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/abdullaah_3awwaad_al-juhaynee/mobile/{surah3}.mp3",
                SurahTiming.Wahy(19),
            ),
            588_739_308,
        ),
        mp3Quran("abdullah-khalaf", "عبد الله الخلف", 244, 1_500_089_740),
        mp3Quran("abdullah-khayyat", "عبد الله خياط", 61, 1_129_877_097),
        itqan(
            "abdullah-suhaibani",
            "عبد الله السحيباني",
            SurahTiming.Itqan(129, "1.2"),
            189_438_662,
            partial = surahs("1 49-54 60-114"),
        ),
        mp3Quran("abdullah-abdal", "عبد الله عبدل", 284, 1_773_277_418),
        Reciter(
            "abdullah-ghailan",
            "عبد الله غيلان",
            RecitationAudio.PerSurah(
                "https://audio.ayah.app/ghailan/{surah3}-1.mp3",
                SurahTiming.Wahy(71),
            ),
            1_220_773_159,
        ),
        mp3Quran("abdullah-qarafi", "عبد الله القرافي", 10914, 2_459_224_675, former = surahs("1-2")),
        mp3Quran("abdullah-kamel", "عبد الله كامل", 267, 681_333_743),
        mp3Quran("abdullah-kandari", "عبد الله الكندري", 202, 3_038_226_827),
        Reciter(
            "abdullah-matroud",
            "عبد الله مطرود",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/abdullah_matroud/{surah3}.mp3",
                SurahTiming.Wahy(23),
            ),
            1_610_459_447,
        ),
        mp3Quran("abdullah-mousa", "عبد الله الموسى", 243, 1_697_472_562),
        mp3Quran("abdulelah-aoun", "عبد الإله بن عون", 136, 1_523_432_637),
        mp3Quran("abdulbari-thubaiti", "عبد البارئ الثبيتي", 49, 1_140_238_723),
        mp3Quran("abdulbari-muhammad", "عبد البارئ محمد", 50, 1_571_252_560),
        Reciter(
            "abdulbasit-mujawwad",
            "عبد الباسط عبد الصمد",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/qdc/abdul_baset/mujawwad/{surah}.mp3",
                SurahTiming.QuranCom(1),
            ),
            3_374_164_989,
            recording = "مجوّد",
        ),
        Reciter(
            "abdulbasit-warsh",
            "عبد الباسط عبد الصمد",
            RecitationAudio.PerSurah(
                "https://cdn.mp3quran.net/audio/abdulbasit-abdulsamad/r2/{surah3}.mp3",
                SurahTiming.Mp3Quran("abdulbasit-abdulsamad/r2", 52),
                Riwaya.WARSH,
            ),
            501_427_820,
            recording = "رواية ورش",
        ),
        mp3Quran("abdulbadi-ghailan", "عبد البديع غيلان", 10915, 2_960_052_001),
        mp3Quran("abdulrahman-badr", "عبد الرحمن بن عبد الرزاق البدر", 10913, 2_589_097_496),
        Reciter(
            "abdulrahman-benmoussa-warsh",
            "عبد الرحمن بن موسى",
            RecitationAudio.PerSurah(
                "https://mirrors.quranicaudio.com/tvquran/warsh/abderrahmane_benmoussa/{surah3}.mp3",
                SurahTiming.Wahy(77),
                Riwaya.WARSH,
            ),
            1_708_823_606,
            recording = "رواية ورش",
        ),
        mp3Quran("abdulrahman-suwayid", "عبد الرحمن السويّد", 1_716_465_520, partial = surahs("1-9 11-15 17-114")),
        Reciter(
            "abdulrahman-al-shahat",
            "عبد الرحمن الشحات",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/abdulrahman_al_shahat/{surah3}.mp3",
                SurahTiming.Wahy(57),
            ),
            1_302_775_269,
        ),
        itqan(
            "abdulrahman-olayan",
            "عبد الرحمن العليان",
            SurahTiming.Itqan(42, "1.0", "with-fx"),
            1_656_937_051,
            folder = "88/",
        ),
        Reciter(
            "abdulrahman-al-aloosi",
            "عبد الرحمن العوسي",
            RecitationAudio.PerSurah(
                "https://cdn.mp3quran.net/audio/abdulrahman-oosi/r1/{surah3}.mp3",
                SurahTiming.Mp3Quran("abdulrahman-oosi/r1", 225),
            ),
            1_587_402_191,
        ),
        mp3Quran("abdulrahman-majed", "عبد الرحمن الماجد", 236, 1_374_877_767),
        Reciter(
            "abdurrashid-sufi",
            "عبد الرشيد صوفي",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/abdurrashid_sufi/128kbps/{surah3}.mp3",
                SurahTiming.Wahy(63),
            ),
            1_405_684_435,
        ),
        mp3Quran(
            "abdurrashid-sufi-khalaf",
            "عبد الرشيد صوفي",
            155_369_666,
            folder = "abdulrasheed-sufi/r1",
            partial = surahs("1 52 56 61-93 95-111 113-114"),
            riwaya = Riwaya.KHALAF,
        ),
        mp3Quran(
            "abdurrashid-sufi-susi",
            "عبد الرشيد صوفي",
            1_345_642_092,
            folder = "abdulrasheed-sufi/r2",
            riwaya = Riwaya.SUSI,
        ),
        mp3Quran("abdulaziz-ahmad", "عبد العزيز الأحمد", 55, 1_703_218_857),
        mp3Quran("abdulaziz-turki", "عبد العزيز التركي", 282, 1_640_490_535),
        Reciter(
            "abdulaziz-al-zahrani",
            "عبد العزيز الزهراني",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/abdulaziz_bin_saleh_alzahrani/{surah3}.mp3",
                SurahTiming.Wahy(54),
            ),
            1_844_306_061,
        ),
        mp3Quran(
            "abdelaziz-sheim-warsh",
            "عبد العزيز سحيم",
            110_369_206,
            folder = "abdelaziz-sheim/r1",
            partial = surahs("18-19 31 49-51 55-56 66-67 75 87 89"),
            riwaya = Riwaya.WARSH,
        ),
        mp3Quran(
            "abdulaziz-asiri",
            "عبد العزيز العسيري",
            1_755_181_083,
            partial = surahs("1-28 30-32 35-37 39-40 45 50-57 63 66-67 69-73 75-78 80-81 83 86-89 93 99 101 107 110"),
        ),
        mp3Quran("abdulghani-abdullah", "عبد الغني عبد الله", 19_408_045, partial = surahs("1 87 91-92 94-95 97 114")),
        mp3Quran("abdulkareem-hazmi", "عبد الكريم الحازمي", 316, 1_693_702_181, former = surahs("4")),
        mp3Quran(
            "abdelmoujib-benkirane-warsh",
            "عبد المجيب بنكيران",
            3_653_516_606,
            folder = "abdelmoujib-benkirane/r1",
            partial = surahs("1-12 14-114"),
            riwaya = Riwaya.WARSH,
        ),
        mp3Quran(
            "abdulmajeed-arkani",
            "عبد المجيد الأركاني",
            353_445_393,
            partial = surahs("1 12 14-15 18-19 21-22 40 50 56 76 78-114"),
        ),
        mp3Quran("abdulmohsen-harthi", "عبد المحسن الحارثي", 66, 1_055_482_160),
        mp3Quran("abdulmohsen-obaikan", "عبد المحسن العبيكان", 69, 1_098_664_128),
        mp3Quran("abdulmohsen-askar", "عبد المحسن العسكر", 128_983_242, partial = surahs("1-2 7 55")),
        Reciter(
            "abdul-muhsin-al-qasim",
            "عبد المحسن القاسم",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/abdul_muhsin_alqasim/{surah3}.mp3",
                SurahTiming.Wahy(38),
            ),
            1_663_802_387,
        ),
        mp3Quran("abdulmalik-askar", "عبد الملك العسكر", 124_055_111, partial = surahs("30 40 69-71 75")),
        itqan(
            "abdulmalik-masoud",
            "عبد الملك المسعود",
            SurahTiming.Itqan(45, "1.1"),
            170_034_138,
            partial = surahs("1 49 52-53 61-114"),
        ),
        Reciter(
            "abdulhadi-kanakeri",
            "عبد الهادي كناكري",
            RecitationAudio.PerSurah(
                "https://cdn.mp3quran.net/audio/abdulhadi-kanakeri/r1/{surah3}.mp3",
                SurahTiming.Mp3Quran("abdulhadi-kanakeri/r1", 70),
            ),
            1_601_823_705,
        ),
        mp3Quran("abdulwadood-haneef", "عبد الودود حنيف", 71, 1_120_611_027),
        mp3Quran("abdulwali-arkani", "عبد الولي الأركاني", 72, 1_419_703_708),
        mp3Quran(
            "othman-ansari",
            "عثمان الأنصاري",
            1_321_402_553,
            partial = surahs("1-7 40-44 46-56 58-69 74-80 82-114"),
        ),
        Reciter(
            "aziz-alili",
            "عزيز العليلي",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/aziz_alili/{surah3}.mp3",
                SurahTiming.Wahy(45),
            ),
            1_477_809_521,
        ),
        mp3Quran(
            "ashri-omran",
            "العشري عمران",
            343_188_680,
            partial = surahs("1 3 5 8 11-16 19 23 32-36 39 41 45 50-51 53-54 56 59 64 66-75 77-114"),
        ),
        mp3Quran(
            "okasha-kameny-duri-kisai",
            "عكاشة كميني",
            41_892_228,
            folder = "okasha-kameny/r1",
            partial = surahs("17 78-80 82-87 89-91 93 95-99 101-105 107-108 110-112"),
            riwaya = Riwaya.DURI_KISAI,
        ),
        mp3Quran(
            "okasha-kameny-bazzi",
            "عكاشة كميني",
            1_558_023_652,
            folder = "okasha-kameny/r2",
            riwaya = Riwaya.BAZZI,
        ),
        mp3Quran("ali-abuhashim", "علي أبو هاشم", 214_902_213, partial = surahs("11-12 18-19 21 25 50-57")),
        Reciter(
            "ali-jaber",
            "علي جابر",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/ali_jaber/{surah3}.mp3",
                SurahTiming.Wahy(28),
            ),
            1_514_817_030,
        ),
        Reciter(
            "ali-hajjaj-alsuesy",
            "علي حجاج السويسي",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/ali_hajjaj_alsouasi/{surah3}.mp3",
                SurahTiming.Wahy(27),
            ),
            1_774_654_490,
        ),
        Reciter(
            "ali-al-hudhaify",
            "علي الحذيفي",
            RecitationAudio.PerSurah(
                "https://mirrors.quranicaudio.com/qurancomplex/ali_hudhayfi/{surah3}.mp3",
                SurahTiming.Wahy(31),
            ),
            863_141_773,
        ),
        mp3Quran(
            "ali-al-hudhaify-qalun",
            "علي الحذيفي",
            1_542_787_590,
            folder = "ali-hudhaifi/r2",
            riwaya = Riwaya.QALUN,
        ),
        mp3Quran(
            "ali-al-hudhaify-shubah",
            "علي الحذيفي",
            1_293_347_646,
            folder = "ali-hudhaifi/r3",
            riwaya = Riwaya.SHUBAH,
        ),
        mp3Quran("alijon-hamdan", "عليجان قوري حمدان", 10917, 4_435_938_322),
        mp3Quran("imad-hafez", "عماد زهير حافظ", 78, 625_202_267),
        mp3Quran("omar-duraiwiz", "عمر الدريويز", 260, 1_891_529_752),
        Reciter(
            "omar-al-qazabri-warsh",
            "عمر القزابري",
            RecitationAudio.PerSurah(
                "https://cdn.mp3quran.net/audio/omar-kazabri/r1/{surah3}.mp3",
                SurahTiming.Mp3Quran("omar-kazabri/r1", 80),
                Riwaya.WARSH,
            ),
            1_821_832_139,
            recording = "رواية ورش",
        ),
        itqan("omar-nabrawi", "عمر النبراوي", SurahTiming.Itqan(37, "1.1", "with-fx"), 1_546_433_359, folder = "83/"),
        itqan("omar-nuaim", "عمر النعيم", SurahTiming.Itqan(124, "1.1"), 147_353_755, partial = surahs("1 52 61-114")),
        mp3Quran("issa-sanankoua", "عيسى عمر سناكو", 303, 2_332_898_827),
        Reciter(
            "laayoun-al-kouchi-warsh",
            "العيون الكوشي",
            RecitationAudio.PerSurah(
                "https://cdn.mp3quran.net/audio/laayoun-kouchi/r1/{surah3}.mp3",
                SurahTiming.Mp3Quran("laayoun-kouchi/r1", 16),
                Riwaya.WARSH,
            ),
            1_535_461_813,
            recording = "رواية ورش",
        ),
        mp3Quran("fouad-khamiri", "فؤاد الخامري", 293, 1_520_663_127),
        mp3Quran(
            "fateh-zubair-duri",
            "الفاتح محمد الزبير",
            630_319_974,
            folder = "fateh-zubair/r1",
            partial = surahs("1-39 41-114"),
            riwaya = Riwaya.DURI_ABU_AMR,
        ),
        Reciter(
            "fares-abbad",
            "فارس عباد",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/fares/reencode/{surah3}.mp3",
                SurahTiming.Wahy(29),
            ),
            1_349_304_332,
        ),
        mp3Quran("fahad-otaibi", "فهد العتيبي", 33_947_043, partial = surahs("69 72-76")),
        mp3Quran(
            "fahad-kandari",
            "فهد الكندري",
            83,
            680_607_102,
            partial = surahs("1-2 6 12 14 17-19 22-23 30-31 36 42 51-64 66-114"),
            former = surahs("12"),
        ),
        mp3Quran(
            "fawaz-kaabi",
            "فواز الكعبي",
            1_266_561_834,
            partial = surahs("1-16 18 21-22 26 28 30 33 35-36 41 54 58-59 62-63 78 87 109 112"),
        ),
        mp3Quran("faisal-hajri", "فيصل الهاجري", 307, 4_401_661_407),
        itqan("riyadh-reciters", "قراء الرياض", SurahTiming.Itqan(181, "1.1"), 1_664_651_631, folder = "94/"),
        Reciter(
            "karim-mansoori",
            "كريم منصوري",
            RecitationAudio.PerAyah("Karim_Mansoori_40kbps"),
            1_052_913_291,
            recording = "مجوّد",
        ),
        mp3Quran("lafi-oni", "لافي العوني", 616_371_961, partial = surahs("8-11 13-14 17-18 21-24 29 35 39-45 67-114")),
        mp3Quran("majed-zamil", "ماجد الزامل", 139, 1_726_693_270),
        mp3Quran("majed-anazi", "ماجد العنزي", 1_317_743_950, partial = surahs("1 3-16 19-30 33 35-114")),
        mp3Quran("malallah-jaber", "مال الله عبد الرحمن الجابر", 297, 1_140_783_441),
        mp3Quran("maher-shakhashiro", "ماهر شخاشيرو", 149, 1_268_769_868),
        Reciter(
            "maher-muaiqly",
            "ماهر المعيقلي",
            RecitationAudio.PerSurah(
                "https://mirrors.quranicaudio.com/tvquran/maher_al_mu3aiqly/{surah3}.mp3",
                SurahTiming.Wahy(17),
            ),
            658_662_278,
        ),
        Reciter(
            "maher-muaiqly-muallim",
            "ماهر المعيقلي",
            RecitationAudio.PerSurah(
                "https://mirrors.quranicaudio.com/qurancomplex/maher_muaiqly/{surah3}.mp3",
                SurahTiming.Wahy(49),
            ),
            2_069_747_414,
            recording = "تعليمي",
        ),
        mp3Quran(
            "muhammad-abusnaina-qalun",
            "محمد أبو سنينة",
            753_107_908,
            folder = "muhammad-abusnaina/r1",
            riwaya = Riwaya.QALUN,
        ),
        mp3Quran(
            "muhammad-qeniwa-qalun",
            "محمد الأمين قنيوة",
            718_820_331,
            folder = "muhammad-qeniwa/r1",
            partial = surahs("1-2 5 7 9 17-18 22 24 26-27 30 32 34 36 39 52 61-114"),
            riwaya = Riwaya.QALUN,
        ),
        mp3Quran(
            "muhammad-iraoui-warsh",
            "محمد الأيراوي",
            1_024_517_110,
            folder = "muhammad-iraoui/r1",
            partial = surahs("1-4 7-40 42-114"),
            riwaya = Riwaya.WARSH,
        ),
        Reciter(
            "muhammad-ayyoub",
            "محمد أيوب",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/muhammad_ayyoob/{surah3}.mp3",
                SurahTiming.Wahy(36),
            ),
            1_856_939_268,
        ),
        mp3Quran("muhammad-bukhait", "محمد البخيت", 250, 2_454_771_594),
        mp3Quran("muhammad-barrak", "محمد البراك", 134_208_599, partial = surahs("1 14 53-54 67 69-114")),
        mp3Quran("muhammad-burhaji", "محمد برهجي", 340, 3_511_753_756),
        Reciter(
            "muhammad-jibreel",
            "محمد جبريل",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/muhammad_jibreel/complete/reencoded/{surah3}.mp3",
                SurahTiming.Wahy(37),
            ),
            1_519_208_756,
        ),
        mp3Quran("muhammad-khalil", "محمد خليل القارئ", 229, 1_820_893_344),
        mp3Quran(
            "muhammad-dibirov",
            "محمد ديبيروف",
            1_144_012_598,
            partial = surahs("2 12-13 17-20 24 26 31-32 36-37 41 44 53 55-56 67 70 72 76 79"),
        ),
        Reciter(
            "muhammad-rashad-al-shereef",
            "محمد رشاد الشريف",
            RecitationAudio.PerSurah(
                "https://mirrors.quranicaudio.com/mp3quran/muhammad_rashad_alshereef/{surah3}.mp3",
                SurahTiming.Wahy(67),
            ),
            1_732_263_584,
        ),
        mp3Quran("muhammad-refaat", "محمد رفعت", 241, 91_450_224, partial = surahs("72-73 76 85-86 96 98 100")),
        mp3Quran("muhammad-zubaidi", "محمد الزبيدي", 10918, 4_066_299_237),
        mp3Quran(
            "muhammad-saayed-warsh",
            "محمد سايد",
            1_530_055_342,
            folder = "muhammad-saayed/r1",
            riwaya = Riwaya.WARSH,
        ),
        mp3Quran("muhammad-shah", "محمد صالح عالم شاه", 110, 1_285_927_889),
        itqan(
            "minshawi-second",
            "محمد صدّيق المنشاوي",
            SurahTiming.Itqan(131, "1.3"),
            1_725_632_357,
            folder = "105/",
            recording = "المرتّل الثاني",
        ),
        mp3Quran(
            "muhammad-abdullah-ibn-kathir",
            "محمد عبد الحكيم سعيد العبد الله",
            17_013_401,
            folder = "muhammad-abdullah/r1",
            partial = surahs("1 62 75 81-82 85-114"),
            riwaya = Riwaya.IBN_KATHIR,
        ),
        mp3Quran(
            "muhammad-abdullah-duri-kisai",
            "محمد عبد الحكيم سعيد العبد الله",
            1_582_733_160,
            folder = "muhammad-abdullah/r2",
            partial =
                surahs(
                    "1-5 7-10 12-14 16-22 24-30 32-34 36 38-44 46-50 53-59 61-70 72-73 75-100 102-108 110-114",
                ),
            riwaya = Riwaya.DURI_KISAI,
        ),
        mp3Quran("muhammad-abdulkareem", "محمد عبد الكريم", 115, 1_083_057_652),
        mp3Quran(
            "muhammad-abdulkareem-warsh",
            "محمد عبد الكريم",
            2_140_681_474,
            folder = "muhammad-abdulkareem/r2",
            riwaya = Riwaya.WARSH,
            recording = "رواية ورش من طريق الأصبهاني",
        ),
        mp3Quran("muhammad-khan", "محمد عثمان خان", 206, 1_384_786_629),
        mp3Quran("muhammad-faqih", "محمد الفقيه", 10906, 2_156_967_464, former = surahs("53")),
        Reciter(
            "muhammad-al-luhaidan",
            "محمد اللحيدان",
            RecitationAudio.PerSurah(
                "https://cdn.mp3quran.net/audio/muhammad-luhaidan/r1/{surah3}.mp3",
                SurahTiming.Mp3Quran("muhammad-luhaidan/r1", 107, former = surahs("3")),
            ),
            1_461_098_685,
        ),
        mp3Quran("muhammad-muhaisni", "محمد المحيسني", 108, 1_765_141_755),
        mp3Quran(
            "muhammad-monshed",
            "محمد المنشد",
            142_202_128,
            partial = surahs("1 49-50 52 61-77 80-88 90-99 101-114"),
        ),
        Reciter(
            "hady-toure",
            "محمد هادي توري",
            RecitationAudio.PerSurah(
                "https://mirrors.quranicaudio.com/tvquran/hady_toure/{surah3}.mp3",
                SurahTiming.Wahy(60),
            ),
            2_120_757_750,
        ),
        itqan(
            "muhammad-wadei",
            "محمد الوادعي",
            SurahTiming.Itqan(190, "1.0", "192kbps-with-effects"),
            1_577_434_162,
            folder = "99/",
            partial = surahs("2-46 48-114"),
        ),
        Reciter(
            "mahmoud-al-banna",
            "محمود البنا",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/mahmood_ali_albana/{surah3}.mp3",
                SurahTiming.Wahy(47),
            ),
            1_507_332_061,
        ),
        mp3Quran("mahmoud-harfoush", "محمود حرفوش", 10923, 4_247_652_051),
        Reciter(
            "husary-iza3a",
            "محمود خليل الحصري",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/mahmood_khaleel_al-husaree_iza3a/128kbps/{surah3}.mp3",
                SurahTiming.Wahy(74),
            ),
            1_707_771_227,
            recording = "إذاعة",
        ),
        Reciter(
            "husary-mujawwad",
            "محمود خليل الحصري",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/generated/husary_mujawwad/{surah3}.mp3",
                SurahTiming.Wahy(39),
            ),
            3_573_121_647,
            recording = "مجوّد",
        ),
        Reciter(
            "husary-warsh",
            "محمود خليل الحصري",
            RecitationAudio.PerSurah(
                "https://mirrors.quranicaudio.com/islamway/warsh/husary/64kbps/{surah3}.mp3",
                SurahTiming.Wahy(79),
                Riwaya.WARSH,
            ),
            1_237_148_444,
            recording = "رواية ورش",
        ),
        mp3Quran(
            "husary-duri",
            "محمود خليل الحصري",
            2_248_514_744,
            folder = "mahmoud-husary/r4",
            riwaya = Riwaya.DURI_ABU_AMR,
        ),
        mp3Quran(
            "husary-qalun",
            "محمود خليل الحصري",
            2_210_904_735,
            folder = "mahmoud-husary/r5",
            partial = surahs("1-38 40-114"),
            riwaya = Riwaya.QALUN,
        ),
        mp3Quran("mahmoud-rifai", "محمود الرفاعي", 165, 1_533_967_065),
        mp3Quran(
            "mahmoud-sheimy-duri-kisai",
            "محمود الشيمي",
            1_690_762_344,
            folder = "mahmoud-sheimy/r1",
            partial = surahs("1-20 22-36 38-39 41-108 110-114"),
            riwaya = Riwaya.DURI_KISAI,
        ),
        mp3Quran("mahmoud-abdulhakam", "محمود عبد الحكم", 1_677_323_056, partial = surahs("1-4 6-33 35-114")),
        mp3Quran("mukhtar-haj", "مختار الحاج", 283, 1_601_296_441),
        mp3Quran(
            "marwan-akri-qalun",
            "مروان العكري",
            371_125_806,
            folder = "marwan-akri/r1",
            partial = surahs("1 32 44 49-54 58-114"),
            riwaya = Riwaya.QALUN,
        ),
        Reciter(
            "alafasy-california",
            "مشاري راشد العفاسي",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/mishaari_california/{surah3}.mp3",
                SurahTiming.Wahy(50),
            ),
            1_684_891_904,
            recording = "كاليفورنيا",
        ),
        mp3Quran(
            "alafasy-duri-kisai",
            "مشاري راشد العفاسي",
            89_416_012,
            folder = "mishary-alafasy/r2",
            partial = surahs("12 14 25 97 99"),
            riwaya = Riwaya.DURI_KISAI,
        ),
        Reciter(
            "mostafa-ismaeel",
            "مصطفى إسماعيل",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/mostafa_ismaeel/128kbps/{surah3}.mp3",
                SurahTiming.Wahy(66),
            ),
            1_749_578_199,
        ),
        mp3Quran("mustafa-azzawi", "مصطفى رعد العزاوي", 127, 1_460_268_237),
        Reciter(
            "mustapha-gharbi-warsh",
            "مصطفى الغربي",
            RecitationAudio.PerSurah(
                "https://cdn.mp3quran.net/audio/mustapha-gharbi/r1/{surah3}.mp3",
                SurahTiming.Mp3Quran("mustapha-gharbi/r1", 10926),
                Riwaya.WARSH,
            ),
            1_971_986_266,
            recording = "رواية ورش",
        ),
        mp3Quran("mustafa-lahouni", "مصطفى اللاهوني", 126, 625_619_763),
        mp3Quran("muammar-za", "معمر الأندونيسي", 19_769_180, partial = surahs("36 93-94 97 109 111")),
        mp3Quran("moeedh-harthi", "معيض الحارثي", 197, 1_189_563_318),
        mp3Quran("muftah-saltani", "مفتاح السلطني", 182, 1_859_987_305, folder = "muftah-saltani/r3"),
        mp3Quran(
            "muftah-saltani-duri",
            "مفتاح السلطني",
            1_529_496_925,
            folder = "muftah-saltani/r1",
            riwaya = Riwaya.DURI_ABU_AMR,
        ),
        mp3Quran(
            "muftah-saltani-duri-kisai",
            "مفتاح السلطني",
            2_135_048_995,
            folder = "muftah-saltani/r2",
            partial = surahs("1-76 78-80 82-114"),
            riwaya = Riwaya.DURI_KISAI,
        ),
        mp3Quran(
            "muftah-saltani-shubah",
            "مفتاح السلطني",
            1_432_701_350,
            folder = "muftah-saltani/r4",
            partial = surahs("1-77"),
            riwaya = Riwaya.SHUBAH,
        ),
        Reciter(
            "mansour-al-salimi",
            "منصور السالمي",
            RecitationAudio.PerSurah(
                "https://cdn.mp3quran.net/audio/mansour-salimi/r1/{surah3}.mp3",
                SurahTiming.Mp3Quran("mansour-salimi/r1", 245),
            ),
            3_392_518_621,
        ),
        mp3Quran("musa-bilal", "موسى بلال", 161, 1_295_496_287),
        itqan("nasser-bahaj", "ناصر باحاج", SurahTiming.Itqan(38, "1.1", "with-fx"), 1_477_237_017, folder = "84/"),
        mp3Quran("nasser-obaid", "ناصر العبيد", 347_820_417, partial = surahs("3 10 13-15 21 32 35-41 67-114")),
        mp3Quran("nasser-asfour", "ناصر العصفور", 248, 1_842_934_720),
        Reciter(
            "nasser-alqatami",
            "ناصر القطامي",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/nasser_bin_ali_alqatami/{surah3}.mp3",
                SurahTiming.Wahy(18),
            ),
            1_187_683_008,
        ),
        mp3Quran("nasser-majed", "ناصر الماجد", 3_087_548_307, partial = surahs("1-5 7-114")),
        Reciter(
            "nabil-rifai",
            "نبيل الرفاعي",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/nabil_rifa3i/reencode/{surah3}.mp3",
                SurahTiming.Wahy(61),
            ),
            1_406_526_399,
        ),
        mp3Quran("nadhir-maliki", "نذير المالكي", 271, 1_512_873_148),
        mp3Quran("neama-hassan", "نعمة الحسان", 88, 1_324_842_664),
        mp3Quran(
            "nour-al-din-al-maslati-qalun",
            "نور الدين المسلاتي",
            1_361_786_040,
            folder = "nour-al-din-al-maslati/r1",
            riwaya = Riwaya.QALUN,
        ),
        mp3Quran(
            "noreen-siddiq-duri",
            "نورين محمد صديق",
            141_824_222,
            folder = "noreen-siddiq/r1",
            partial = surahs("1 52 61-114"),
            riwaya = Riwaya.DURI_ABU_AMR,
        ),
        mp3Quran("hashim-abudalal", "هاشم أبو دلال", 292, 3_579_934_918),
        mp3Quran(
            "hazza-balushi",
            "هزاع البلوشي",
            231,
            1_048_995_690,
            partial = surahs("1 6 8 12-15 17-22 25 29-32 34-47 49-57 61 63 67-114"),
        ),
        mp3Quran(
            "hicham-lharraz-warsh",
            "هشام الهراز",
            1_463_803_719,
            folder = "hicham-lharraz/r1",
            partial = surahs("1-32 34-43 45-71 73-80 82-114"),
            riwaya = Riwaya.WARSH,
        ),
        mp3Quran(
            "haitham-jadani",
            "هيثم الجدعاني",
            1_171_496_851,
            partial = surahs("1-4 6-17 19-21 23-41 43-57 61-64 67-70 72 75-85 87-114"),
        ),
        Reciter(
            "haitham-al-dukhain",
            "هيثم الدخين",
            RecitationAudio.PerSurah(
                "https://cdn.mp3quran.net/audio/haitham-dukhain/r1/{surah3}.mp3",
                SurahTiming.Mp3Quran("haitham-dukhain/r1", 273),
            ),
            1_646_207_028,
        ),
        mp3Quran("wasel-methen", "واصل المذن", 141_130_519, partial = surahs("8-9 36 38 42 45 50 59-60")),
        Reciter(
            "wadee-al-yamani",
            "وديع اليمني",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/wadee_hammadi_al-yamani/{surah3}.mp3",
                SurahTiming.Wahy(51),
            ),
            1_687_531_933,
        ),
        mp3Quran("wishear-arbili", "وشيار حيدر أربيلي", 37_239_463, partial = surahs("55-56")),
        mp3Quran("waleed-dulaimi", "وليد الدليمي", 240_824_562, partial = surahs("1 8 11 17 19 37 63 70 75 79-114")),
        mp3Quran(
            "waleed-shamsan",
            "الوليد الشمسان",
            506_347_683,
            partial = surahs("1 8 17 19-20 24-26 29-33 35-37 41-43 45 47-60 62-68 70 75-76 81-82 85-86 93-114"),
        ),
        mp3Quran(
            "waleed-naehi-qalun",
            "وليد النائحي",
            1_383_445_675,
            folder = "waleed-naehi/r1",
            riwaya = Riwaya.QALUN,
        ),
        Reciter(
            "yasser-ad-dussary",
            "ياسر الدوسري",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/yasser_ad-dussary/{surah3}.mp3",
                SurahTiming.Wahy(44),
            ),
            1_494_030_368,
        ),
        Reciter(
            "yaser-salamah-hadr",
            "ياسر سلامة",
            RecitationAudio.PerSurah(
                "https://mirrors.quranicaudio.com/ayahapp/yasser_salama_hadr/{surah3}.mp3",
                SurahTiming.Wahy(43),
            ),
            499_019_664,
            recording = "حدر",
        ),
        mp3Quran(
            "yasser-faylakawi",
            "ياسر الفيلكاوي",
            94,
            1_318_322_638,
            partial = surahs("1-12 14-24 26-37 39 41 44 56 67-111 113-114"),
        ),
        mp3Quran("yasser-qurashi", "ياسر القرشي", 93, 1_708_408_658),
        Reciter(
            "yassin-al-jazaery-warsh",
            "ياسين الجزائري",
            RecitationAudio.PerSurah(
                "https://cdn.mp3quran.net/audio/yassen-jazairi/r1/{surah3}.mp3",
                SurahTiming.Mp3Quran("yassen-jazairi/r1", 14),
                Riwaya.WARSH,
            ),
            1_276_227_276,
            recording = "رواية ورش",
        ),
        mp3Quran("yahya-hawwa", "يحيى حوا", 96, 690_171_391),
        itqan(
            "yousef-dosari",
            "يوسف بن سعيد الدوسري",
            SurahTiming.Itqan(39, "1.1", "128kbps-with-effects"),
            1_663_788_865,
            folder = "98/",
        ),
        mp3Quran("yousef-ahmad", "يوسف بن نوح أحمد", 1_024_176_799, partial = surahs("1-113")),
        mp3Quran(
            "youssef-edghouch",
            "يوسف الدغوش",
            42_315_780,
            partial = surahs("1 67 71 75 78 82 85 87-88 90-92 100 105-114"),
        ),
        mp3Quran("yousef-shoaey", "يوسف الشويعي", 97, 1_592_085_631),
        mp3Quran("yousef-aidarous", "يوسف العيدروس", 10904, 2_040_581_531),
        mp3Quran(
            "younes-souilass-warsh",
            "يونس اسويلص",
            1_111_584_176,
            folder = "younes-souilass/r1",
            partial = surahs("1-2 10-43 45-48 50-54 56-57 67 71 73 76-82 86 90-91 93 95 97 112"),
            riwaya = Riwaya.WARSH,
        ),
    )

/**
 * A voice released with the timings of MP3Quran's former API, where it is number [read]; [former] are the surahs that
 * only that one times.
 */
private fun mp3Quran(
    id: String,
    person: String,
    read: Int,
    downloadBytes: Long,
    folder: String = "$id/r1",
    partial: List<Int>? = null,
    former: List<Int> = emptyList(),
): Reciter {
    val audio = RecitationAudio.PerSurah(mp3QuranFiles(folder), SurahTiming.Mp3Quran(folder, read, former))
    return Reciter(id, person, audio, downloadBytes, partial = partial)
}

/** A voice with MP3Quran's own files and the timings it publishes for them. */
private fun mp3Quran(
    id: String,
    person: String,
    downloadBytes: Long,
    folder: String = "$id/r1",
    partial: List<Int>? = null,
    riwaya: Riwaya = Riwaya.HAFS,
    recording: String? = riwaya.recording,
): Reciter {
    val audio = RecitationAudio.PerSurah(mp3QuranFiles(folder), SurahTiming.Mp3Quran(folder), riwaya)
    return Reciter(id, person, audio, downloadBytes, recording, partial)
}

private fun mp3QuranFiles(folder: String) = "https://cdn.mp3quran.net/audio/$folder/{surah3}.mp3"

/** A voice of Hafs with Itqan's own files, in [folder] of the recitation that [timing] is of, and its timings. */
private fun itqan(
    id: String,
    person: String,
    timing: SurahTiming.Itqan,
    downloadBytes: Long,
    folder: String = "",
    partial: List<Int>? = null,
    recording: String? = null,
): Reciter {
    val files = "https://storage.cms.itqan.dev/media/uploads/assets/${timing.id}/recitations/$folder{surah3}.mp3"
    return Reciter(id, person, RecitationAudio.PerSurah(files, timing), downloadBytes, recording, partial)
}

/** The surahs of a voice that did not record them all: «1-36 38 41-44». */
private fun surahs(ranges: String): List<Int> =
    ranges.split(' ').flatMap { range -> range.substringBefore('-').toInt()..range.substringAfter('-').toInt() }
