package io.github.haithamassoli44.quran.data.sqlite

/**
 * Rows of a miniature quran-study.db: word 1:1:1 with every text, its copy as the first basmala word of 2:1
 * (sharing the same de-duplicated `word_text` rows, as the builder stores it), «الم» as 2:1:5 with only a
 * meaning, the ayah study of 2:255, and its six tafsirs inserted in scrambled book order.
 */
internal val studyFixtureRows: List<String> =
    listOf(
        "INSERT INTO meta VALUES ('schema_version', '1')",
        "INSERT INTO word_text VALUES " +
            "(1, 'معنى بسم'), (2, 'إعراب بسم'), (3, 'تصريف بسم'), (4, 'رسم بسم'), (5, 'لا خلاف بين القراء'), " +
            "(6, 'ملاحظة'), (7, 'معنى الم')",
        "INSERT INTO word VALUES " +
            "(1001001, 1, 1, 1, 1, 'بِسْمِ', 'بِسْمِ', 'بسم', 'بسم', 'سمو', 'In (the) name', 1, 2, 3, 4, 5, 6, " +
            "'https://example.org/1/1/1', 3, 22), " +
            "(2001001, 30, 2, 1, 1, 'بِسْمِ', 'بِسْمِ', 'بسم', 'بسم', 'سمو', 'In (the) name', 1, 2, 3, 4, 5, 6, " +
            "NULL, 3, 22), " +
            "(2001005, 34, 2, 1, 5, 'الم', 'الٓمٓ', 'الم', 'الم', NULL, 'Alif Laam Meem', 7, NULL, NULL, NULL, " +
            "NULL, NULL, NULL, NULL, NULL)",
        "INSERT INTO ayah_study VALUES (2255, 'إعراب آية الكرسي', NULL, 'مد لازم')",
        "INSERT INTO tafsir_book VALUES " +
            "(4, 'baghawy', 'تفسير البغوي', 'البغوي'), (1, 'mokhtasar', 'المختصر في التفسير', 'مركز تفسير'), " +
            "(6, 'tabary', 'تفسير الطبري', 'الطبري'), (2, 'moyassar', 'التفسير الميسر', 'مجمع الملك فهد'), " +
            "(5, 'katheer', 'تفسير ابن كثير', 'ابن كثير'), (3, 'saadi', 'تفسير السعدي', 'السعدي')",
        "INSERT INTO tafsir VALUES " +
            "(2255, 6, 'نص الطبري'), (2255, 3, 'نص السعدي'), (2255, 1, 'نص المختصر'), " +
            "(2255, 5, 'نص ابن كثير'), (2255, 2, 'نص الميسر'), (2255, 4, 'نص البغوي'), (2256, 1, 'آية ٢٥٦')",
    )
