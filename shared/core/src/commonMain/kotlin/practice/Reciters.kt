package com.haithamassoli.aywabayan.core.practice

/**
 * The reciters of the listening mode and of «استمع وردّد». Hardcoded for the same reason as
 * [com.haithamassoli.aywabayan.core.study.DownloadableTafsirs]: the list changes only with app updates, and holding it
 * avoids a network request at startup.
 *
 * The voices are those of Wahy's catalog (https://web.wahy.net/api/catalog): 64 recitations of Hafs, and eight of
 * Warsh with their own tag, whose words differ from the mushaf's here and there and whose ayahs [AyahNumbering] moves
 * to its count. The six the app started with come first and keep their EveryAyah recordings, then the others by name.
 *
 * Where Wahy's own source does not serve, the same voice comes from elsewhere. Its streams no longer answer, a few of
 * its files of Yassin Al-Jazaery are broken, and MP3Quran's timings are the better ones of Al-Aloosi and most of Warsh:
 * those play MP3Quran's files with the timings made for them. Ayman Suwaid's teaching recording is EveryAyah's, for
 * Wahy's timings miss most of al-Qiyamah. Left out: the audio tafsir and the translated recitation, which are not
 * recitations alone, and Ahmed Anwar, whose files no source has with timings that fit.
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
        Reciter(
            "ahmed-al-ajamy",
            "أحمد العجمي",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/ahmed_ibn_3ali_al-3ajamy/{surah3}.mp3",
                SurahTiming.Wahy(25),
            ),
            1_897_834_598,
        ),
        Reciter(
            "ahmed-khalil-shahin",
            "أحمد خليل شاهين",
            RecitationAudio.PerSurah(
                "https://audio.ayah.app/shahin/{surah3}-1.mp3",
                SurahTiming.Wahy(75),
            ),
            1_661_171_202,
        ),
        Reciter(
            "ahmed-naina",
            "أحمد نعينع",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/ahmad_nauina/{surah3}.mp3",
                SurahTiming.Wahy(24),
            ),
            1_743_928_981,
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
        Reciter(
            "ayman-suwaid",
            "أيمن سويد",
            RecitationAudio.PerAyah("Ayman_Sowaid_64kbps"),
            1_190_120_408,
            recording = "تعليمي",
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
        Reciter(
            "tawfeeq-as-sayegh",
            "توفيق الصائغ",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/tawfeeq_bin_saeed-as-sawaaigh/{surah3}.mp3",
                SurahTiming.Wahy(64),
            ),
            1_469_630_720,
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
            "khalid-al-qahtaanee",
            "خالد عبد الله القحطاني",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/khaalid_al-qahtaanee/{surah3}.mp3",
                SurahTiming.Wahy(34),
            ),
            2_356_616_627,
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
        Reciter(
            "saad-al-ghamadi",
            "سعد الغامدي",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/sa3d_al-ghaamidi/complete/128kbps/{surah3}.mp3",
                SurahTiming.Wahy(30),
            ),
            1_448_565_191,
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
        Reciter(
            "sabir-abdulhakam",
            "صابر عبد الحكم",
            RecitationAudio.PerSurah(
                "https://resources.surahpedia.com/abdulhakam/{surah3}.mp3",
                SurahTiming.Wahy(68),
            ),
            1_678_695_985,
        ),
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
            "abdurrashid-sufi",
            "عبد الرشيد صوفي",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/abdurrashid_sufi/128kbps/{surah3}.mp3",
                SurahTiming.Wahy(63),
            ),
            1_405_684_435,
        ),
        Reciter(
            "abdulaziz-al-zahrani",
            "عبد العزيز الزهراني",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/abdulaziz_bin_saleh_alzahrani/{surah3}.mp3",
                SurahTiming.Wahy(54),
            ),
            1_844_306_061,
        ),
        Reciter(
            "abdullah-al-juhaynee",
            "عبد الله الجهني",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/abdullaah_3awwaad_al-juhaynee/mobile/{surah3}.mp3",
                SurahTiming.Wahy(19),
            ),
            588_739_308,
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
        Reciter(
            "abdullah-ghailan",
            "عبد الله غيلان",
            RecitationAudio.PerSurah(
                "https://audio.ayah.app/ghailan/{surah3}-1.mp3",
                SurahTiming.Wahy(71),
            ),
            1_220_773_159,
        ),
        Reciter(
            "abdullah-matroud",
            "عبد الله مطرود",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/abdullah_matroud/{surah3}.mp3",
                SurahTiming.Wahy(23),
            ),
            1_610_459_447,
        ),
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
            "ali-al-hudhaify",
            "علي الحذيفي",
            RecitationAudio.PerSurah(
                "https://mirrors.quranicaudio.com/qurancomplex/ali_hudhayfi/{surah3}.mp3",
                SurahTiming.Wahy(31),
            ),
            863_141_773,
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
            "omar-al-qazabri-warsh",
            "عمر القزابري",
            RecitationAudio.PerSurah(
                "https://cdn.mp3quran.net/audio/omar-kazabri/r1/{surah3}.mp3",
                SurahTiming.Mp3Quran(80, AyahNumbering.WARSH),
            ),
            1_821_832_139,
            recording = "رواية ورش",
        ),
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
        Reciter(
            "fares-abbad",
            "فارس عباد",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/fares/reencode/{surah3}.mp3",
                SurahTiming.Wahy(29),
            ),
            1_349_304_332,
        ),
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
        Reciter(
            "muhammad-jibreel",
            "محمد جبريل",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/muhammad_jibreel/complete/reencoded/{surah3}.mp3",
                SurahTiming.Wahy(37),
            ),
            1_519_208_756,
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
        Reciter(
            "muhammad-al-luhaidan",
            "محمد اللحيدان",
            RecitationAudio.PerSurah(
                "https://cdn.mp3quran.net/audio/muhammad-luhaidan/r1/{surah3}.mp3",
                SurahTiming.Mp3Quran(107),
            ),
            1_461_098_685,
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
        Reciter(
            "mahmoud-al-banna",
            "محمود البنا",
            RecitationAudio.PerSurah(
                "https://download.quranicaudio.com/quran/mahmood_ali_albana/{surah3}.mp3",
                SurahTiming.Wahy(47),
            ),
            1_507_332_061,
        ),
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
        Reciter(
            "mansour-al-salimi",
            "منصور السالمي",
            RecitationAudio.PerSurah(
                "https://cdn.mp3quran.net/audio/mansour-salimi/r1/{surah3}.mp3",
                SurahTiming.Mp3Quran(245),
            ),
            3_392_518_621,
        ),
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
    )
