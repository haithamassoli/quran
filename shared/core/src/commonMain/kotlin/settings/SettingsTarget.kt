package com.haithamassoli.aywabayan.core.settings

/**
 * What the search of Settings can lead to: a whole [SettingsSection], one [SettingId] in it, or a [SettingsPlace], a
 * screen elsewhere in the app that readers look for in Settings.
 *
 * [keywords] are other words readers use for the same thing, foreign ones and dialect included. They are matched,
 * never shown. They live here so that «دارك» finds the theme on the phones and on the web alike; the titles, summaries
 * and options are the strings each platform shows, so they come from there ([SettingsEntry]).
 */
sealed interface SettingsTarget {
    val name: String
    val keywords: List<String>
}

/**
 * The sections of Settings, in the order every platform lists them. The web has no [WIDGETS] and no [DOWNLOADS].
 */
enum class SettingsSection(
    vararg keywords: String,
) : SettingsTarget {
    ACCOUNT(
        "تسجيل الدخول",
        "سجل دخول",
        "حسابي",
        "أجهزتي",
        "سحابة",
        "كلاود",
        "sync",
        "login",
        "google",
        "apple",
        "جوجل",
        "قوقل",
        "آبل",
    ),
    APPEARANCE("الواجهة", "الشكل", "ألوان", "لون", "ثيم"),
    READING("قراءة", "صفحات", "عرض", "مظهر الخط"),
    MEMORIZATION("تحفيظ", "حفظ", "تسميع", "مراجعة", "أوراد"),
    NOTIFICATIONS("تنبيهات", "الصلاة", "أذكار", "مواقيت", "أدعية", "تذكيرات"),
    WIDGETS("الأدوات", "ويدجت", "ودجت", "widget", "widgets", "تطبيقات مصغرة", "تخصيص الأدوات", "لون الأدوات", "شفافية"),
    DOWNLOADS("تحميل", "تنزيل", "تحميلات", "مساحة", "تخزين", "ذاكرة", "حذف", "دون اتصال", "بدون إنترنت", "أوفلاين"),
    BACKUP("باك أب", "باكاب", "backup", "استعادة", "مزامنة", "جهاز جديد", "نقل البيانات"),
    HELP("مساعدة", "دعم", "أخرى"),
    ;

    override val keywords: List<String> = keywords.asList()
}

/** Every setting the search finds by itself, in the order of its [section]. */
enum class SettingId(
    val section: SettingsSection,
    vararg keywords: String,
) : SettingsTarget {
    SYNC_NOW(SettingsSection.ACCOUNT, "تحديث البيانات", "sync"),
    SIGN_OUT(SettingsSection.ACCOUNT, "خروج", "logout", "sign out"),
    DELETE_ACCOUNT(SettingsSection.ACCOUNT, "إلغاء الحساب", "مسح الحساب", "إزالة بياناتي", "delete account"),

    THEME(
        SettingsSection.APPEARANCE,
        "الوضع الليلي",
        "ليلي",
        "نهاري",
        "مظلم",
        "غامق",
        "دارك مود",
        "ثيم",
        "dark mode",
        "light theme",
    ),
    WHITE_BACKGROUND(SettingsSection.APPEARANCE, "أبيض", "لون الصفحة", "لون الخلفية", "white"),
    BLACK_BACKGROUND(
        SettingsSection.APPEARANCE,
        "أسود",
        "لون الصفحة",
        "لون الخلفية",
        "أموليد",
        "amoled",
        "oled",
        "black",
    ),
    ORNAMENTS(
        SettingsSection.APPEARANCE,
        "زخارف",
        "زخرفة",
        "إطار",
        "إطارات",
        "ألوان",
        "لون",
        "أخضر",
        "أزرق",
        "ذهبي",
        "كحلي",
        "بني",
        "بنفسجي",
        "زهري",
        "وردي",
        "أحمر",
        "فيروزي",
        "تركواز",
        "ثيم",
        "ثيمات",
        "theme",
        "color",
    ),
    CREAM_BACKGROUND(SettingsSection.APPEARANCE, "كريمي", "بيج", "لون الصفحة", "لون الخلفية", "cream", "beige"),
    APP_ICON(
        SettingsSection.APPEARANCE,
        "أيقونات",
        "آيكون",
        "شعار",
        "لوجو",
        "رمز التطبيق",
        "شكل التطبيق",
        "icon",
        "logo",
    ),

    VERTICAL_SCROLL(SettingsSection.READING, "سكرول", "سحب", "تقليب", "حركة الصفحات", "أفقي", "scroll"),
    COMPACT_SPREAD(SettingsSection.READING, "صفحتين", "صفحة مزدوجة", "أفقي", "عرضي", "landscape"),
    VOLUME_BUTTONS(SettingsSection.READING, "مفاتيح الصوت", "زر", "تقليب", "volume"),
    KEEP_AWAKE(SettingsSection.READING, "قفل الشاشة", "انطفاء", "إطفاء", "إغلاق الشاشة", "سكون", "إضاءة"),
    DO_NOT_DISTURB(
        SettingsSection.READING,
        "إشعارات",
        "إشعار",
        "كتم",
        "صامت",
        "إزعاج",
        "هدوء",
        "تركيز",
        "dnd",
        "do not disturb",
    ),
    TOPIC_SECTIONS(SettingsSection.READING, "موضوعات", "مواضيع", "تلوين", "تقسيم", "مظهر الخط"),
    SIMILAR_MARKS(SettingsSection.READING, "متشابه", "تشابه", "ضابط", "ضوابط", "خط تحت الكلمات", "تسطير"),
    OFFLINE(SettingsSection.READING, "تحميل", "تنزيل", "بدون إنترنت", "أوفلاين", "نت", "offline"),
    TEXT_SIZE(SettingsSection.READING, "حجم الخط", "تكبير", "تصغير", "خط كبير", "كبر الخط", "zoom", "font size"),

    WIRD(SettingsSection.MEMORIZATION, "ورد", "أوراد", "ختمة", "ختم القرآن", "ورد يومي", "تعديل الأوراد"),
    HIFZ_PLAN(SettingsSection.MEMORIZATION, "حفظي", "إعدادات الخطة", "خطتي", "مراجعة", "حفظ جديد"),
    MARK_COLOR(SettingsSection.MEMORIZATION, "ألوان", "لون العلامة", "تعليم الكلمات"),
    WORD_BY_WORD(SettingsSection.MEMORIZATION, "كلمة بكلمة", "خطوة الإظهار", "آية آية"),
    HIDE_GUIDES(SettingsSection.MEMORIZATION, "سطور", "أسطر", "خط"),
    HIDE_NUMBERS(SettingsSection.MEMORIZATION, "رقم الآية", "ترقيم"),
    TEACHER(SettingsSection.MEMORIZATION, "تصحيح", "أخطاء", "تنبيه عند الخطأ", "محفظ", "شيخ"),
    VIBRATION(SettingsSection.MEMORIZATION, "هزاز", "هزة", "رجاج", "تنبيه عند الخطأ", "أخطاء", "haptic", "vibrate"),
    BACKGROUND_LISTENING(SettingsSection.MEMORIZATION, "ميكروفون", "مايك", "خلفية", "قفل الشاشة", "تسميع"),
    CHECKING(SettingsSection.MEMORIZATION, "تجويد", "تصحيح", "أخطاء", "نطق", "تدقيق", "مخارج الحروف", "تشكيل"),

    PRAYER_ALERTS(SettingsSection.NOTIFICATIONS, "إشعارات", "إشعار", "تنبيه", "تذكير", "أذان"),
    BEFORE_ADHAN(SettingsSection.NOTIFICATIONS, "تنبيه", "إشعار", "مبكر"),
    IQAMA_ALERT(SettingsSection.NOTIFICATIONS, "تنبيه", "إشعار"),
    ADHAN_SOUND(SettingsSection.NOTIFICATIONS, "مؤذن", "نغمة", "رنة"),
    ADHAN_OVER_SILENT(SettingsSection.NOTIFICATIONS, "أذان", "صامت", "عدم الإزعاج", "منبه"),

    MORNING(SettingsSection.NOTIFICATIONS, "ذكر", "تذكير", "تنبيه"),
    EVENING(SettingsSection.NOTIFICATIONS, "ذكر", "تذكير", "تنبيه"),
    AFTER_PRAYER(SettingsSection.NOTIFICATIONS, "ذكر", "دبر الصلاة"),
    THROUGH_DAY(SettingsSection.NOTIFICATIONS, "ذكر", "تسبيح", "تكرار", "صل على محمد"),
    NIGHT(SettingsSection.NOTIFICATIONS, "ذكر", "قبل النوم", "ليل"),
    FRIDAY(SettingsSection.NOTIFICATIONS, "سورة الكهف", "تذكير"),
    DHIKR_SOUND(SettingsSection.NOTIFICATIONS, "نغمة", "رنة", "أذكار"),
    DHIKR_OVER_SILENT(SettingsSection.NOTIFICATIONS, "صامت", "عدم الإزعاج", "أذكار", "تركيز"),

    WIRD_REMINDER(SettingsSection.NOTIFICATIONS, "الورد", "ذكرني", "تنبيه", "إشعار", "ختمة"),
    PORTION_REMINDER(SettingsSection.NOTIFICATIONS, "الورد", "ذكرني", "تنبيه", "إشعار", "حفظي", "مراجعة"),

    LOCATION(SettingsSection.NOTIFICATIONS, "مدينة", "دولة", "بلد", "مكان", "موقعي", "gps"),
    METHOD(SettingsSection.NOTIFICATIONS, "حساب المواقيت", "أم القرى", "رابطة العالم الإسلامي", "زاوية", "تقويم"),
    HANAFI(SettingsSection.NOTIFICATIONS, "حنفي", "شافعي", "مذهب"),
    ADJUST(SettingsSection.NOTIFICATIONS, "تعديل المواقيت", "تقديم", "تأخير", "دقائق", "فرق التوقيت"),
    IQAMA_TIMES(SettingsSection.NOTIFICATIONS, "دقائق"),
    JUMUAH(SettingsSection.NOTIFICATIONS),
    PERMISSIONS(SettingsSection.NOTIFICATIONS, "إذن", "صلاحيات", "سماح", "بطارية"),

    READING_WIDGETS(SettingsSection.WIDGETS, "ويدجت", "ودجت", "widget"),
    PRAYER_WIDGETS(SettingsSection.WIDGETS, "ويدجت", "ودجت", "widget"),
    PLAYER_WIDGETS(SettingsSection.WIDGETS, "ويدجت", "ودجت", "widget", "مشغل"),
    DIGITS(SettingsSection.WIDGETS, "أرقام عربية", "أرقام هندية", "أرقام إنجليزية"),
    LIVE_WIDGET(SettingsSection.WIDGETS, "التحديث المباشر", "عد تنازلي", "ساعة", "ثواني"),
    LIVE_ACTIVITIES(SettingsSection.WIDGETS, "نشاط مباشر", "أنشطة مباشرة", "live activity", "dynamic island"),

    RECITATION_DOWNLOADS(SettingsSection.DOWNLOADS, "تحميل", "تنزيل", "قارئ", "قراء", "صوت"),
    TAFSIR_DOWNLOADS(SettingsSection.DOWNLOADS, "تحميل", "تنزيل", "تفسير", "كتب"),
    TAJWEED_DOWNLOAD(SettingsSection.DOWNLOADS, "تحميل", "تنزيل", "تجويد", "ألوان", "أحكام", "خطوط"),

    BACKUP_EXPORT(SettingsSection.BACKUP, "حفظ البيانات", "نسخة", "نقل", "backup", "export"),
    BACKUP_IMPORT(SettingsSection.BACKUP, "استعادة", "استرجاع", "نقل", "restore", "import"),
    BACKUP_UNDO(SettingsSection.BACKUP, "استرجاع"),

    TOUR(SettingsSection.HELP, "شرح", "تعليم", "كيفية الاستخدام", "دليل", "مساعدة"),
    SHARE(SettingsSection.HELP, "مشاركة", "أرسل", "رابط"),
    RATE(SettingsSection.HELP, "تقييم", "نجوم", "مراجعة", "رأي"),
    FEEDBACK(SettingsSection.HELP, "تواصل", "اتصل بنا", "مشكلة", "بلاغ", "شكوى", "دعم", "إيميل", "email"),
    ABOUT(SettingsSection.HELP, "إصدار", "نسخة", "مصادر", "حقوق", "version"),
    ;

    override val keywords: List<String> = keywords.asList()
}

/**
 * A screen outside Settings that readers look for there: what belongs to a task stays with the task, and the search of
 * Settings knows the way.
 */
enum class SettingsPlace(
    vararg keywords: String,
) : SettingsTarget {
    /** «اختبارات», in «حفظي». */
    TESTS("اختبار", "اختبارات", "امتحان", "فحص", "اختبر نفسي", "اختبار الحفظ", "test"),

    /** The reciters, the selected recitations and the starred ones of both, in the listening mode. */
    RECITER("شيخ", "قراء", "صوت", "تلاوة", "تلاوات مختارة", "reciter"),

    /** The speed of the recitation, in the listening mode. */
    SPEED("سرعة الصوت", "تسريع", "إبطاء", "speed"),

    /** The tafsirs to read, and what is downloaded of them. */
    TAFSIRS("تفسير", "كتب التفسير", "ابن كثير", "السعدي", "tafsir"),

    /** «تقدّمي», over the sections of Settings. */
    PROGRESS(
        "إحصائيات",
        "إحصاءات",
        "نشاط",
        "إنجازات",
        "محطات",
        "التزام",
        "تقدم",
        "ختمات",
        "stats",
        "progress",
    ),
    ;

    override val keywords: List<String> = keywords.asList()
}

/** Everything the search can lead to; the web names them by [SettingsTarget.name], so no two share one. */
val settingsTargets: List<SettingsTarget> = SettingsSection.entries + SettingId.entries + SettingsPlace.entries
