package com.haithamassoli.aywabayan.core.settings

/**
 * What the search of Settings can lead to: a whole [SettingsSection] or one [SettingId] in it.
 *
 * [keywords] are other words readers use for the same thing, foreign ones and dialect included. They are matched,
 * never shown. They live here so that «دارك» finds the theme on the phones and on the web alike; the titles, summaries
 * and options are the strings each platform shows, so they come from there ([SettingsEntry]).
 */
sealed interface SettingsTarget {
    val name: String
    val keywords: List<String>
}

/** The sections of Settings, in the order every platform lists them. The web has no [PRAYER] and no [DOWNLOADS]. */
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
    MEMORIZATION("تحفيظ", "حفظ", "مراجعة", "اختبار"),
    PRAYER("تنبيهات", "إشعارات", "مواقيت", "أدعية", "تذكيرات"),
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
        "ثيم",
        "ثيمات",
        "theme",
        "color",
    ),
    CREAM_BACKGROUND(SettingsSection.APPEARANCE, "كريمي", "بيج", "لون الصفحة", "لون الخلفية", "cream", "beige"),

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

    MARK_COLOR(SettingsSection.MEMORIZATION, "ألوان", "لون العلامة", "تعليم الكلمات"),
    WORD_BY_WORD(SettingsSection.MEMORIZATION, "كلمة بكلمة", "خطوة الإظهار", "آية آية"),
    HIDE_GUIDES(SettingsSection.MEMORIZATION, "سطور", "أسطر", "خط"),
    HIDE_NUMBERS(SettingsSection.MEMORIZATION, "رقم الآية", "ترقيم"),
    TEACHER(SettingsSection.MEMORIZATION, "تصحيح", "أخطاء", "تنبيه عند الخطأ", "محفظ", "شيخ"),
    VIBRATION(SettingsSection.MEMORIZATION, "هزاز", "هزة", "رجاج", "تنبيه عند الخطأ", "أخطاء", "haptic", "vibrate"),
    BACKGROUND_LISTENING(SettingsSection.MEMORIZATION, "ميكروفون", "مايك", "خلفية", "قفل الشاشة", "تسميع"),
    CHECKING(SettingsSection.MEMORIZATION, "تجويد", "تصحيح", "أخطاء", "نطق", "تدقيق", "مخارج الحروف", "تشكيل"),

    PRAYER_ALERTS(SettingsSection.PRAYER, "إشعارات", "إشعار", "تنبيه", "تذكير", "أذان"),
    BEFORE_ADHAN(SettingsSection.PRAYER, "تنبيه", "إشعار", "مبكر"),
    IQAMA_ALERT(SettingsSection.PRAYER, "تنبيه", "إشعار"),
    ADHAN_SOUND(SettingsSection.PRAYER, "مؤذن", "نغمة", "رنة"),
    ADHAN_OVER_SILENT(SettingsSection.PRAYER, "أذان", "صامت", "عدم الإزعاج", "منبه"),
    LOCATION(SettingsSection.PRAYER, "مدينة", "دولة", "بلد", "مكان", "موقعي", "gps"),
    METHOD(SettingsSection.PRAYER, "حساب المواقيت", "أم القرى", "رابطة العالم الإسلامي", "زاوية", "تقويم"),
    HANAFI(SettingsSection.PRAYER, "حنفي", "شافعي", "مذهب"),
    ADJUST(SettingsSection.PRAYER, "تعديل المواقيت", "تقديم", "تأخير", "دقائق", "فرق التوقيت"),
    IQAMA_TIMES(SettingsSection.PRAYER, "دقائق"),
    SHOW_IQAMA(SettingsSection.PRAYER),
    IQAMA_COUNTDOWN(SettingsSection.PRAYER, "عداد"),
    ELAPSED(SettingsSection.PRAYER, "مضى"),
    JUMUAH(SettingsSection.PRAYER),
    SECONDS(SettingsSection.PRAYER, "ثانية", "عداد"),
    DIGITS(SettingsSection.PRAYER, "أرقام عربية", "أرقام هندية", "أرقام إنجليزية"),

    MORNING(SettingsSection.PRAYER, "ذكر", "تذكير", "تنبيه"),
    EVENING(SettingsSection.PRAYER, "ذكر", "تذكير", "تنبيه"),
    AFTER_PRAYER(SettingsSection.PRAYER, "ذكر", "دبر الصلاة"),
    THROUGH_DAY(SettingsSection.PRAYER, "ذكر", "تسبيح", "تكرار", "صل على محمد"),
    NIGHT(SettingsSection.PRAYER, "ذكر", "قبل النوم", "ليل"),
    FRIDAY(SettingsSection.PRAYER, "سورة الكهف", "تذكير"),
    DHIKR_SOUND(SettingsSection.PRAYER, "نغمة", "رنة", "أذكار"),
    DHIKR_OVER_SILENT(SettingsSection.PRAYER, "صامت", "عدم الإزعاج", "أذكار", "تركيز"),

    WIDGETS(SettingsSection.PRAYER, "ويدجت", "ودجت", "widget", "الشاشة الرئيسية", "تطبيقات مصغرة"),
    READING_WIDGETS(SettingsSection.PRAYER, "ويدجت", "ودجت", "widget", "الشاشة الرئيسية"),
    PLAYER_WIDGETS(SettingsSection.PRAYER, "ويدجت", "ودجت", "widget", "مشغل", "الشاشة الرئيسية"),
    LIVE_ACTIVITIES(SettingsSection.PRAYER, "نشاط مباشر", "أنشطة مباشرة", "live activity", "dynamic island"),
    PERMISSIONS(SettingsSection.PRAYER, "إذن", "صلاحيات", "سماح", "بطارية"),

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
