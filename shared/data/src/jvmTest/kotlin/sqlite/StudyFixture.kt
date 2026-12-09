package io.github.haithamassoli44.quran.data.sqlite

/**
 * Rows of a miniature quran-study.db: word 1:1:1 with every text, the whole of 2:1 (its four basmala words copy
 * the study rows of 1:1, sharing the same de-duplicated `word_text` rows and statistics, as the builder stores
 * them; «الم» as 2:1:5 with only a meaning), «وَمِمَّا» 2:3:6 with two roots and so no root counts, the ayah
 * study of 2:255 and its six tafsirs inserted in scrambled book order, the surah study of Al-Fatihah and
 * Al-Kawthar (statistics the source has none of are NULL), and the benefits of pages 2 and 3, out of order.
 */
internal val studyFixtureRows: List<String> =
    listOf(
        "INSERT INTO meta VALUES ('schema_version', '2')",
        "INSERT INTO word_text VALUES " +
            "(1, 'معنى بسم'), (2, 'إعراب بسم'), (3, 'تصريف بسم'), (4, 'رسم بسم'), (5, 'لا خلاف بين القراء'), " +
            "(6, 'ملاحظة'), (7, 'معنى الم'), (8, 'معنى ومما')",
        // word_key, word_index, surah, ayah, word, text, text_uthmani, text_plain, text_normalized, root,
        // meaning_id, irab_id, sarf_id, rasm_id, qiraat_id, qiraat_note_id, location_url,
        // word_freq, word_surahs, word_ayahs, word_rank, root_freq, root_surahs, root_ayahs, root_rank
        "INSERT INTO word VALUES " +
            "(1001001, 1, 1, 1, 1, 'بِسْمِ', 'بِسْمِ', 'بسم', 'بسم', 'سمو', 1, 2, 3, 4, 5, 6, " +
            "'https://example.org/1/1/1', 3, 3, 3, 1, 71, 37, 63, 1), " +
            "(2001004, 33, 2, 1, 4, 'الرَّحِيمِ', 'ٱلرَّحِيمِ', 'الرحيم', 'الرحيم', 'رحم', NULL, NULL, NULL, NULL, " +
            "5, NULL, NULL, 6, 5, 6, 1, 339, 62, 313, 2), " +
            "(2001001, 30, 2, 1, 1, 'بِسْمِ', 'بِسْمِ', 'بسم', 'بسم', 'سمو', 1, 2, 3, 4, 5, 6, " +
            "NULL, 3, 3, 3, 1, 71, 37, 63, 1), " +
            "(2001005, 34, 2, 1, 5, 'الم', 'الٓمٓ', 'الم', 'الم', NULL, 7, NULL, NULL, NULL, " +
            "NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL), " +
            "(2001002, 31, 2, 1, 2, 'اللَّهِ', 'ٱللَّهِ', 'الله', 'الله', 'اله', NULL, NULL, NULL, NULL, " +
            "5, NULL, NULL, 828, 71, 718, 1, 2851, 86, 1879, 1), " +
            "(2001003, 32, 2, 1, 3, 'الرَّحْمَنِ', 'ٱلرَّحْمَٰنِ', 'الرحمن', 'الرحمن', 'رحم', " +
            "NULL, NULL, NULL, NULL, 5, NULL, NULL, 21, 10, 21, 1, 339, 62, 313, 1), " +
            "(2003006, 47, 2, 3, 6, 'وَمِمَّا', 'وَمِمَّا', 'ومما', 'ومما', 'مِن/ما', 8, NULL, NULL, NULL, " +
            "5, NULL, NULL, 11, 10, 11, 1, NULL, NULL, NULL, NULL)",
        "INSERT INTO ayah_study VALUES (2255, 'إعراب آية الكرسي', NULL, 'مد لازم')",
        "INSERT INTO tafsir_book VALUES " +
            "(4, 'baghawy', 'تفسير البغوي', 'البغوي'), (1, 'mokhtasar', 'المختصر في التفسير', 'مركز تفسير'), " +
            "(6, 'tabary', 'تفسير الطبري', 'الطبري'), (2, 'moyassar', 'التفسير الميسر', 'مجمع الملك فهد'), " +
            "(5, 'katheer', 'تفسير ابن كثير', 'ابن كثير'), (3, 'saadi', 'تفسير السعدي', 'السعدي')",
        "INSERT INTO tafsir VALUES " +
            "(2255, 6, 'نص الطبري'), (2255, 3, 'نص السعدي'), (2255, 1, 'نص المختصر'), " +
            "(2255, 5, 'نص ابن كثير'), (2255, 2, 'نص الميسر'), (2255, 4, 'نص البغوي'), (2256, 1, 'آية ٢٥٦')",
        // surah, names, revelation, virtues, goals, ayah_count_dani, ayah_count_jabari, revelation_order, period,
        // length_class, opening, ayah_count, unique_ayah_count, repeated_ayahs, word_count, longest_word,
        // most_frequent_words, letter_count, letters_missing, letters_in_every_ayah, most_frequent_letter,
        // harakat_count, harakat_missing, harakat_in_every_ayah
        "INSERT INTO surah_study VALUES " +
            "(1, 'سورة الفاتحة\n\n*أسماؤها التوقيفية*\nفاتحة الكتاب', 'ذهب الجمهور إلى أن الفاتحة مكية ¬ترجمته¥', " +
            "'سورة الفاتحة أعظم سورة في القرآن الكريم', 'تحقيق العبودية الخالصة لله تعالى.', " +
            "'هي سبعُ آياتٍ في جميع العدد.', 'وآيُها: سبع متفق الإجمال.', 5, 'مكية', 'المثاني', 'ثناء', 7, 7, " +
            "NULL, 29, 'الْمُسْتَقِيمَ', 'الرحمن/عليهم/الرحيم', 139, 'ث/ج/خ', 'ا/ن/ي', 'ل', 117, " +
            "'الفتحتان/الكسرتان/الضمتان', 'الفتحة/الكسرة/السكون/الشدة'), " +
            "(108, 'سورة الكوثر', 'نزول السورة', 'فضائل سورة الكوثر', 'بيان منّة الله على نبيه.', " +
            "'وهي: ثلاثُ آياتٍ', 'وآيها: ثلاث.', 15, 'مكية', 'قصار المفصل', 'خبر', 3, 3, NULL, 10, " +
            "'أَعْطَيْنَٰكَ/الْكَوْثَرَ/الْأَبْتَرُ', NULL, 42, NULL, NULL, 'ن', 41, NULL, NULL)",
        "INSERT INTO page_benefit VALUES " +
            "(3, 1, 'فائدة الصفحة الثالثة'), (2, 2, 'الفائدة الثانية'), (2, 1, 'الفائدة الأولى')",
    )
