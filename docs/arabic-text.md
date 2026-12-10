---
# Claude Code loads this file by itself when it touches a matching file: .claude/rules/arabic-text.md links here.
paths:
  - "shared/ui/src/commonMain/composeResources/**"
  - "apps/web/messages/**"
---

# Arabic interface text

Read this before writing or changing a string of the apps: `shared/ui/src/commonMain/composeResources/values` (Android
and iOS) and `apps/web/messages/ar.json` (web). The rules describe the strings as they are; a string that breaks one
is either a bug or a reason to change the rule here, in the same change. Direction and mixed Latin text are in
[docs/rtl.md](rtl.md). Examples below are set off by «»; where the guillemets belong to the string itself, the
example is a code span.

## Voice

- Modern Standard Arabic, short and plain. The reader is addressed in the second person singular, the generic form
  Arabic uses for anyone: «اختر»، «اضغط»، «لم تختر».
- **A control that does something names the action with a verbal noun**, also when it offers the next step
  after an error: «تحميل»، «حذف»، «إلغاء»، «مشاركة»، «تحرير»، «إعادة المحاولة»، «مسح البحث». A string with an
  object keeps the noun first: «حذف %1$s»، «تحميل المزيد من التفاسير». The one exception is «تم», which ends an
  edit.
- **A control that goes somewhere names the place**, or the move to it: «الفهرس»، «المكتبة»، «السورة التالية»،
  «السابق»، «الانتقال إلى فهرس السور». A settings row names the setting («المظهر»), and a field its content
  («البحث عن سورة»).
- **Imperatives are only for text that tells the reader what to do**: placeholders, hints and the sentences of a
  message: «ابحث أو أدخل رقم صفحة»، «اضغط مطولًا على آية ثم اختر فاصلًا ليظهر هنا.»، «الملف المحمَّل تالف. حاول
  مرة أخرى.»
- **An action that failed** starts with «تعذّر» and the verbal noun of the action. The verb agrees with that noun:
  «تعذّر تحميل الفهرس.» but «تعذّرت قراءة هذه الصفحة.» A broken state says the state: «ملف %1$s تالف. حمّله مرة
  أخرى.» Either way, add what the reader can do when there is something: «تعذّر حفظ التفسير. تحقق من المساحة
  المتاحة على جهازك.»
- **Progress** is «جارٍ» and the verbal noun. Shown as text it ends in an ellipsis («جارٍ تجهيز المصحف…»); as the
  accessibility label of a progress indicator it does not («جارٍ تحميل %1$s»).
- **Empty states** tell how to fill them, in a sentence («اضغط مطولًا على آية ثم اختر فاصلًا ليظهر هنا.») or with
  a button next to the text («لم تختر أي تفسير بعد.» above «اختيار التفاسير»).

## Punctuation

- Arabic comma «،», question mark «؟» and semicolon «؛», never the Latin ones.
- Text quoted from the reader, such as a search query, goes in guillemets: `لا توجد سورة تطابق «{query}».`
- The ellipsis is the single character «…», for work in progress and for an item that opens a further choice
  («فاصل آخر…»، «فاصل جديد…»).
- A message, hint or row summary that is a sentence ends with a full stop, and every error message is one. Titles
  (the heading «تعذّر تجهيز المصحف» included), labels, buttons and short statuses («لا توجد نتائج») end without
  one.
- Inside one line: « - » between the parts of a row's subtitle («الصفحة %1$s - الجزء %2$s»), « · » in the reader's
  page card («الصفحة %1$s · الجزء %2$s»), and a colon between a surah and an ayah («البقرة: ٦٧»).

## Diacritics

No full vocalisation in interface text. Add a mark only where a word would otherwise be misread, or to write
tanween al-fath: a shadda («تعذّر»، «جرّب»، «المحمَّل»), a final kasra («ابنِ»، «جارٍ»), the damma of a passive
(«بُني»، «لم يُضف»), tanween («مطولًا»، «تفسيرًا»، «تمامًا»).

## Numbers and counts

- No Latin digit is typed into a string. A number that varies comes in through a placeholder and is formatted
  with Arabic-Indic digits by the code: `toArabicIndicDigits()` / `withArabicIndicDigits()` (Kotlin), `formatNumber` (web). Fixed
  numbers in a sentence are written in Arabic-Indic digits too: «من ١ إلى ١١٤».
- The percent sign is «٪».
- A count followed by a noun that agrees with it needs the plural categories of Arabic (one, two, few, many,
  other): ICU `plural` on the web, as `Surah.ayahs` and `Home.summary` do in `ar.json`. The native strings have no `<plurals>`
  yet; add one, read with `pluralStringResource`, before showing such a count there. A unit that does not change
  («%1$s كيلوبايت») needs none.

## Terms

Use these words for these things, everywhere:

| Thing | Term |
| --- | --- |
| The app | آي وبيان |
| Bookmark | فاصل، الفواصل (not «علامة مرجعية») |
| Page, juz, quarter (rub') | الصفحة، الجزء (الأجزاء)، الربع (الأرباع) |
| Surah, ayah | السورة (السور)، الآية (الآيات); a title reads «سورة البقرة» |
| Makki, madani | مكية، مدنية |
| The index drawer | الفهرس |
| Edit mode of a list, changing one item | تحرير (ending with «تم»)، تعديل %1$s |
| Clearing the search, nothing found | مسح البحث، لا توجد نتائج |
| Recent readings | آخر القراءات |
| Theme and its options | المظهر: حسب النظام، فاتح، داكن (web also ورقي) |
| The data pack | بيانات المصحف، حزمة البيانات |
| Tafsir mode, the Quran text alone | وضع التفسير، نص القرآن |
| The study sheets' entry | المكتبة |

## What never goes into a string

- **Quran text, tafsir, translation or any other text of the data pack**, not even as an example or a test
  fixture: it is licensed (AGENTS.md, hard constraint 1) and comes from the pack at run time, drawn in its own font.
- **Latin text that is not Latin in itself.** Only names that are written in Latin stay so: a file path, «iOS»,
  «surahapp.com».
