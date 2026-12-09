package io.github.haithamassoli44.quran.data.sqlite

/**
 * Rows of a miniature quran-core.db: pages 2 and 3, modelled on the real start of Al-Baqarah.
 *
 * Page 2: line 1 surah header (frame at centre 0.5), line 2 the basmala, which is words 1..4 of 2:1, lines 3..14
 * text, line 15 an empty slot. Line 3 holds «الم» (2:1:5) and 2:2; 2:5 starts on line 14 and ends on line 1 of
 * page 3, where hizb quarter 2 starts. Ayah sections alternate so the shading flag can be checked.
 */
internal val coreFixtureRows: List<String> =
    buildList {
        add("INSERT INTO meta VALUES ('schema_version', '1'), ('mushaf', 'madani-1441')")
        add(
            "INSERT INTO surah VALUES " +
                "(1, 'الفاتحة', 'Al-Fatihah', 0, 5, 7, 1, 1, 59393), " +
                "(2, 'البقرة', 'Al-Baqarah', 1, 87, 286, 2, 49, 59394)",
        )
        add("INSERT INTO juz VALUES (1, 'الجزء الأول', 1, 1, 1), (2, 'الجزء الثاني', 2, 142, 22)")
        add(
            "INSERT INTO quarter VALUES " +
                "(1, 1, 1, 1, '١/٤ الحزب ١', 1, 1, 1, 'بِسْمِ ٱللَّهِ'), " +
                "(2, 1, 1, 2, '٢/٤ الحزب ١', 2, 6, 3, 'إِنَّ ٱلَّذِينَ كَفَرُوا۟')",
        )
        add(
            "INSERT INTO page VALUES " +
                "(2, 1, NULL, 0, '2', 2, 1, 2, 5), " +
                "(3, 1, 2, 1, '2', 2, 5, 2, 6)",
        )
        for (page in listOf(2, 3)) {
            for (line in 1..15) {
                val type =
                    when {
                        page == 2 && line == 1 -> 1
                        page == 2 && line == 2 -> 2
                        else -> 3
                    }
                val isEmpty = if (page == 2 && line == 15) 1 else 0
                add("INSERT INTO page_line VALUES ($page, $line, $type, $isEmpty)")
            }
        }
        add("INSERT INTO surah_header VALUES (2, 2, 1, 0.5)")
        add(
            // Inserted out of order: the repository must order by line and position, not by insertion.
            "INSERT INTO word_box VALUES " +
                "(2, 3, 3, 2, 2, 2, 0.45, 0.55), " +
                "(2, 3, 1, 2, 1, 5, 0.8, 0.95), " +
                "(2, 3, 2, 2, 2, 1, 0.56, 0.7), " +
                "(2, 2, 1, 2, 1, 1, 0.7, 0.8), " +
                "(2, 2, 2, 2, 1, 2, 0.55, 0.7), " +
                "(2, 2, 3, 2, 1, 3, 0.4, 0.55), " +
                "(2, 2, 4, 2, 1, 4, 0.25, 0.4), " +
                "(2, 14, 1, 2, 5, 1, 0.7, 0.9), " +
                "(3, 1, 1, 2, 5, 2, 0.6, 0.9), " +
                "(3, 1, 2, 2, 6, 1, 0.2, 0.45)",
        )
        add(
            "INSERT INTO ayah VALUES " +
                "(2001, 2, 1, 8, 2, 1, 1, 0, 'الٓمٓ', 'الم', 'الم', 'الم'), " +
                "(2002, 2, 2, 9, 2, 1, 1, 1, 'ذَٰلِكَ ٱلْكِتَٰبُ', 'ذلك الكتاب', 'ذلك الكتاب', 'ذلك الكتاب'), " +
                "(2005, 2, 5, 12, 2, 1, 1, 1, 'أُو۟لَٰٓئِكَ', 'أولئك', 'أولئك', 'اولئك'), " +
                "(2006, 2, 6, 13, 3, 1, 2, 2, 'إِنَّ', 'إن', 'إن', 'ان'), " +
                "(2255, 2, 255, 262, 42, 3, 18, 101, 'ٱللَّهُ لَآ إِلَٰهَ إِلَّا هُوَ', 'الله لا إله إلا هو', " +
                "'الله لا إله إلا هو', 'الله لا اله الا هو')",
        )
        add(
            "INSERT INTO ayah_rect VALUES " +
                "(2, 2, 2001, 0.25, 0.8), " +
                "(2, 3, 2001, 0.79, 0.95), " +
                "(2, 3, 2002, 0.05, 0.71), " +
                "(2, 14, 2005, 0.05, 0.9), " +
                "(3, 1, 2005, 0.5, 0.95), " +
                "(3, 1, 2006, 0.05, 0.5)",
        )
        add(
            "INSERT INTO ayah_marker VALUES " +
                "(2001, 2, 3, 0.77, 0.55), " +
                "(2002, 2, 3, 0.03, 0.55), " +
                "(2005, 3, 1, 0.52, 0.55)",
        )
    }
