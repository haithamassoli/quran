package com.haithamassoli.aywabayan.core.practice

/**
 * The reciters of the listening mode and of «استمع وردّد». Hardcoded for the same reason as
 * [com.haithamassoli.aywabayan.core.study.DownloadableTafsirs]: the list changes only with app updates, and holding it
 * avoids a network request at startup.
 *
 * They are the voices of Wahy's catalog (https://web.wahy.net/api/catalog), with them every other reciter of Hafs
 * whose 114 surahs MP3Quran (https://www.mp3quran.net/api) offers with timings, and nine well-known ones it has only
 * some surahs of ([Reciter.partial]): 170 recitations of Hafs in all, and eight of Warsh with their own tag, whose
 * words differ from the mushaf's here and there and whose ayahs [AyahNumbering] moves to its count. The six the app
 * started with come first and keep their EveryAyah recordings, and after the eleventh the others are in the order of
 * their names, «ال» aside.
 *
 * Where Wahy's own source does not serve, the same voice comes from elsewhere. Its streams no longer answer, a few of
 * its files of Yassin Al-Jazaery are broken, and MP3Quran's timings are the better ones of Al-Aloosi and most of Warsh:
 * those play MP3Quran's files with the timings made for them. Ayman Suwaid's teaching recording is EveryAyah's, for
 * Wahy's timings miss most of al-Qiyamah, and so is Karim Mansoori's.
 *
 * Left out: the audio tafsir and the translated recitation, which are not recitations alone; Ahmed Anwar, whose files
 * no source has with timings that fit; and of MP3Quran's, Mahmoud Abdulhakam and Yousef bin Nouh Ahmad, whose files of
 * al-Ma'idah and an-Nas are not the ones that were timed, and Nasser Al-Majed, whose al-An'am has no timings. Two
 * ayahs of Parhizgar at EveryAyah are cut short. A second recording of a voice already here is left out too.
 *
 * A partial voice lists the surahs whose timings fit their file, which can be fewer than MP3Quran has files of. Most
 * of Muhammad Rifat's there have no timings, or ones that miss the pauses between his ayahs. A file of varying bitrate
 * is left out as well, for a stream of one cannot be sought exactly: seconds off, another ayah than the marked one is
 * heard. That is 29 surahs of Islam Sobhi, and all of Shaban Al-Sayyad.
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
     * have it the whole recording of the same person, and failing that the first voice.
     */
    fun forSurah(
        surah: Int,
        voice: Reciter,
    ): Reciter =
        voice.takeIf { it.recites(surah) }
            ?: all.find { it.complete && it.person == voice.person && it.numbering == voice.numbering }
            ?: all.first()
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
        mp3Quran("ibrahim-jormy", "إبراهيم الجرمي", 164, 1_652_316_307),
        mp3Quran("ibrahim-dosari", "إبراهيم الدوسري", 232, 2_133_041_581, folder = "ibrahim-dosari/r2"),
        Reciter(
            "ibrahim-al-dosari-warsh",
            "إبراهيم الدوسري",
            RecitationAudio.PerSurah(
                "https://mirrors.quranicaudio.com/mp3quran/warsh/ibrahim_dosari/{surah3}.mp3",
                SurahTiming.Wahy(80, AyahNumbering.WARSH),
            ),
            549_054_344,
            recording = "رواية ورش",
        ),
        mp3Quran("ibrahim-shahri", "إبراهيم الشهري", 10911, 2_310_943_403),
        mp3Quran("ibrahim-asiri", "إبراهيم العسيري", 3, 1_727_299_250),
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
        mp3Quran("ahmad-amer", "أحمد عامر", 203, 4_030_963_901),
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
        mp3Quran("idrees-abkar", "إدريس أبكر", 12, 1_787_989_287),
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
        Reciter(
            "ayman-suwaid",
            "أيمن سويد",
            RecitationAudio.PerAyah("Ayman_Sowaid_64kbps"),
            1_190_120_408,
            recording = "تعليمي",
        ),
        mp3Quran("badr-turki", "بدر التركي", 254, 2_163_073_534),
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
        mp3Quran("jamal-abdullah", "جمال شاكر عبد الله", 18, 648_139_148),
        mp3Quran("jamaan-osaimi", "جمعان العصيمي", 181, 1_049_622_698),
        mp3Quran("junaid-abdullah", "جنيد آدم عبد الله", 10908, 1_821_026_083),
        mp3Quran("hatem-waer", "حاتم فريد الواعر", 163, 1_507_758_441),
        mp3Quran("hassan-daghriri", "حسن الدغريري", 10905, 1_515_684_852),
        mp3Quran("hassan-saleh", "حسن صالح", 299, 1_420_530_823),
        mp3Quran(
            "hussain-sheikh",
            "حسين آل الشيخ",
            162,
            1_144_843_290,
            partial = surahs("1-17 19-26 29-32 34-83 85-114"),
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
        mp3Quran("rami-duais", "رامي الدعيس", 230, 3_485_831_297),
        mp3Quran("raad-kurdi", "رعد محمد الكردي", 221, 1_997_725_372),
        mp3Quran("zaki-daghistani", "زكي داغستاني", 33, 2_358_244_057),
        mp3Quran("zain-ahmad", "الزين محمد أحمد", 13, 1_012_791_137),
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
            "saleh-talib",
            "صالح آل طالب",
            41,
            180_350_712,
            partial = surahs("1 25 34 38-39 44-47 55-61 70 72-86"),
        ),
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
        mp3Quran("salah-hashim", "صلاح الهاشم", 44, 1_546_646_406),
        mp3Quran("adel-rayyan", "عادل ريان", 48, 1_439_778_675),
        mp3Quran("adel-kalbani", "عادل الكلباني", 160, 1_239_791_492),
        mp3Quran("asim-luhaidan", "عاصم اللحيدان", 10922, 1_590_838_878),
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
        mp3Quran("abdullah-qarafi", "عبد الله القرافي", 10914, 2_459_224_675),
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
                SurahTiming.Mp3Quran(52, AyahNumbering.WARSH),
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
                SurahTiming.Wahy(77, AyahNumbering.WARSH),
            ),
            1_708_823_606,
            recording = "رواية ورش",
        ),
        Reciter(
            "abdulrahman-al-shahat",
            "عبد الرحمن الشحات",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/abdulrahman_al_shahat/{surah3}.mp3",
                SurahTiming.Wahy(57),
            ),
            1_302_775_269,
        ),
        Reciter(
            "abdulrahman-al-aloosi",
            "عبد الرحمن العوسي",
            RecitationAudio.PerSurah(
                "https://cdn.mp3quran.net/audio/abdulrahman-oosi/r1/{surah3}.mp3",
                SurahTiming.Mp3Quran(225),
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
        mp3Quran("abdulkareem-hazmi", "عبد الكريم الحازمي", 316, 1_693_702_181),
        mp3Quran("abdulmohsen-harthi", "عبد المحسن الحارثي", 66, 1_055_482_160),
        mp3Quran("abdulmohsen-obaikan", "عبد المحسن العبيكان", 69, 1_098_664_128),
        Reciter(
            "abdul-muhsin-al-qasim",
            "عبد المحسن القاسم",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/abdul_muhsin_alqasim/{surah3}.mp3",
                SurahTiming.Wahy(38),
            ),
            1_663_802_387,
        ),
        Reciter(
            "abdulhadi-kanakeri",
            "عبد الهادي كناكري",
            RecitationAudio.PerSurah(
                "https://cdn.mp3quran.net/audio/abdulhadi-kanakeri/r1/{surah3}.mp3",
                SurahTiming.Mp3Quran(70),
            ),
            1_601_823_705,
        ),
        mp3Quran("abdulwadood-haneef", "عبد الودود حنيف", 71, 1_120_611_027),
        mp3Quran("abdulwali-arkani", "عبد الولي الأركاني", 72, 1_419_703_708),
        Reciter(
            "aziz-alili",
            "عزيز العليلي",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/aziz_alili/{surah3}.mp3",
                SurahTiming.Wahy(45),
            ),
            1_477_809_521,
        ),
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
        mp3Quran("alijon-hamdan", "عليجان قوري حمدان", 10917, 4_435_938_322),
        mp3Quran("imad-hafez", "عماد زهير حافظ", 78, 625_202_267),
        mp3Quran("omar-duraiwiz", "عمر الدريويز", 260, 1_891_529_752),
        Reciter(
            "omar-al-qazabri-warsh",
            "عمر القزابري",
            RecitationAudio.PerSurah(
                "https://cdn.mp3quran.net/audio/omar-kazabri/r1/{surah3}.mp3",
                SurahTiming.Mp3Quran(80, AyahNumbering.WARSH),
            ),
            1_821_832_139,
            recording = "رواية ورش",
        ),
        mp3Quran("issa-sanankoua", "عيسى عمر سناكو", 303, 2_332_898_827),
        Reciter(
            "laayoun-al-kouchi-warsh",
            "العيون الكوشي",
            RecitationAudio.PerSurah(
                "https://cdn.mp3quran.net/audio/laayoun-kouchi/r1/{surah3}.mp3",
                SurahTiming.Mp3Quran(16, AyahNumbering.WARSH),
            ),
            1_535_461_813,
            recording = "رواية ورش",
        ),
        mp3Quran("fouad-khamiri", "فؤاد الخامري", 293, 1_520_663_127),
        Reciter(
            "fares-abbad",
            "فارس عباد",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/fares/reencode/{surah3}.mp3",
                SurahTiming.Wahy(29),
            ),
            1_349_304_332,
        ),
        mp3Quran(
            "fahad-kandari",
            "فهد الكندري",
            83,
            680_607_102,
            partial = surahs("1-2 6 12 14 17-19 22-23 30-31 36 42 51-64 66-114"),
        ),
        mp3Quran("faisal-hajri", "فيصل الهاجري", 307, 4_401_661_407),
        Reciter(
            "karim-mansoori",
            "كريم منصوري",
            RecitationAudio.PerAyah("Karim_Mansoori_40kbps"),
            1_052_913_291,
            recording = "مجوّد",
        ),
        mp3Quran("majed-zamil", "ماجد الزامل", 139, 1_726_693_270),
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
        Reciter(
            "muhammad-rashad-al-shereef",
            "محمد رشاد الشريف",
            RecitationAudio.PerSurah(
                "https://mirrors.quranicaudio.com/mp3quran/muhammad_rashad_alshereef/{surah3}.mp3",
                SurahTiming.Wahy(67),
            ),
            1_732_263_584,
        ),
        mp3Quran("muhammad-refaat", "محمد رفعت", 241, 45_751_716, partial = surahs("72-73 98")),
        mp3Quran("muhammad-zubaidi", "محمد الزبيدي", 10918, 4_066_299_237),
        mp3Quran("muhammad-shah", "محمد صالح عالم شاه", 110, 1_285_927_889),
        mp3Quran("muhammad-abdulkareem", "محمد عبد الكريم", 115, 1_083_057_652),
        mp3Quran("muhammad-khan", "محمد عثمان خان", 206, 1_384_786_629),
        mp3Quran("muhammad-faqih", "محمد الفقيه", 10906, 2_156_967_464),
        Reciter(
            "muhammad-al-luhaidan",
            "محمد اللحيدان",
            RecitationAudio.PerSurah(
                "https://cdn.mp3quran.net/audio/muhammad-luhaidan/r1/{surah3}.mp3",
                SurahTiming.Mp3Quran(107),
            ),
            1_461_098_685,
        ),
        mp3Quran("muhammad-muhaisni", "محمد المحيسني", 108, 1_765_141_755),
        Reciter(
            "hady-toure",
            "محمد هادي توري",
            RecitationAudio.PerSurah(
                "https://mirrors.quranicaudio.com/tvquran/hady_toure/{surah3}.mp3",
                SurahTiming.Wahy(60),
            ),
            2_120_757_750,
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
                SurahTiming.Wahy(79, AyahNumbering.WARSH),
            ),
            1_237_148_444,
            recording = "رواية ورش",
        ),
        mp3Quran("mahmoud-rifai", "محمود الرفاعي", 165, 1_533_967_065),
        mp3Quran("mukhtar-haj", "مختار الحاج", 283, 1_601_296_441),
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
                SurahTiming.Mp3Quran(10926, AyahNumbering.WARSH),
            ),
            1_971_986_266,
            recording = "رواية ورش",
        ),
        mp3Quran("mustafa-lahouni", "مصطفى اللاهوني", 126, 625_619_763),
        mp3Quran("moeedh-harthi", "معيض الحارثي", 197, 1_189_563_318),
        mp3Quran("muftah-saltani", "مفتاح السلطني", 182, 1_859_987_305, folder = "muftah-saltani/r3"),
        Reciter(
            "mansour-al-salimi",
            "منصور السالمي",
            RecitationAudio.PerSurah(
                "https://cdn.mp3quran.net/audio/mansour-salimi/r1/{surah3}.mp3",
                SurahTiming.Mp3Quran(245),
            ),
            3_392_518_621,
        ),
        mp3Quran("musa-bilal", "موسى بلال", 161, 1_295_496_287),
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
        mp3Quran("hashim-abudalal", "هاشم أبو دلال", 292, 3_579_934_918),
        mp3Quran(
            "hazza-balushi",
            "هزاع البلوشي",
            231,
            1_048_995_690,
            partial = surahs("1 6 8 12-15 17-22 25 29-32 34-47 49-57 61 63 67-114"),
        ),
        Reciter(
            "haitham-al-dukhain",
            "هيثم الدخين",
            RecitationAudio.PerSurah(
                "https://cdn.mp3quran.net/audio/haitham-dukhain/r1/{surah3}.mp3",
                SurahTiming.Mp3Quran(273),
            ),
            1_646_207_028,
        ),
        Reciter(
            "wadee-al-yamani",
            "وديع اليمني",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/wadee_hammadi_al-yamani/{surah3}.mp3",
                SurahTiming.Wahy(51),
            ),
            1_687_531_933,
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
                SurahTiming.Mp3Quran(14, AyahNumbering.WARSH),
            ),
            1_276_227_276,
            recording = "رواية ورش",
        ),
        mp3Quran("yahya-hawwa", "يحيى حوا", 96, 690_171_391),
        mp3Quran("yousef-shoaey", "يوسف الشويعي", 97, 1_592_085_631),
        mp3Quran("yousef-aidarous", "يوسف العيدروس", 10904, 2_040_581_531),
    )

/**
 * A voice of Hafs with MP3Quran's own files and the timings it publishes for them.
 *
 * @param read the number of the recitation in MP3Quran's timings.
 */
private fun mp3Quran(
    id: String,
    person: String,
    read: Int,
    downloadBytes: Long,
    folder: String = "$id/r1",
    partial: List<Int>? = null,
): Reciter {
    val files = "https://cdn.mp3quran.net/audio/$folder/{surah3}.mp3"
    val audio = RecitationAudio.PerSurah(files, SurahTiming.Mp3Quran(read))
    return Reciter(id, person, audio, downloadBytes, partial = partial)
}

/** The surahs of a voice that did not record them all: «1-36 38 41-44». */
private fun surahs(ranges: String): List<Int> =
    ranges.split(' ').flatMap { range -> range.substringBefore('-').toInt()..range.substringAfter('-').toInt() }
