---
paths:
  - "shared/ui/src/commonMain/kotlin/settings/{Settings*,SectionRows,AboutCard,AppLinks}.kt"
  - "shared/ui/src/{commonMain,androidMain,iosMain}/kotlin/settings/{AppIcons,Feedback,ReviewPrompt,ReviewMoments}*.kt"
  - "shared/ui/src/{commonMain,androidMain,iosMain}/kotlin/{downloads,backup}/**"
  - "shared/core/src/commonMain/kotlin/backup/**"
  - "shared/data/src/{commonMain,androidMain,iosMain}/kotlin/backup/**"
  - "shared/core/src/commonMain/kotlin/settings/**"
  - "shared/data/src/commonMain/kotlin/settings/{ReviewPrompt,SettingsRepository,DataStoreSettingsRepository}.kt"
  - "apps/android/src/main/kotlin/com/haithamassoli/aywabayan/icons/**"
  - "apps/web/src/reader/{settings*,backup/**}"
  - "apps/web/src/lib/feedback.ts"
---

# Settings, downloads and the backup

«الإعدادات» in the top bar is a short directory of sections under a search. This page has the directory and what
belongs to no other feature: the app's icon, the store review, the mail to the developer, the downloads and the
backup.

## The directory and its search

- Over the sections stands the card of [«تقدّمي»](progress.md), except in the settings of the memorization on the web.
- A window with room for two panes shows the sections and, beside them, the rows of one. Elsewhere a section is a
  page, and Back returns to the directory as it was.
- «الإشعارات والأذان», «أدوات الشاشة الرئيسية» and «إدارة التنزيلات» are screens of their own in every window. The web
  has the first as a section, «الإشعارات», and neither the others nor «أيقونة التطبيق» and «قيّم التطبيق».
- A build that names no server for accounts shows no trace of «الحساب والمزامنة», nor on the web of «الإشعارات».
- From the memorization it opens on «الحفظ والورد»; on the web that section is then all there is.
- «ابحث في الإعدادات» only leads to a place: it opens the section and lights the row, and never changes a setting. It
  also finds a few screens outside the settings, such as «تقدّمي» and the tests of «حفظي».
- It must not find a row this device does not show. A new setting goes into the Kotlin list that all share, with the
  other words readers use for it, then into the catalogs of the phones and of the web.

## «أيقونة التطبيق»

- Chosen apart from «السمة». The system keeps the choice: neither the backup nor the account carries it.
- iOS changes it at once and says so in an alert of its own.
- Android changes it when the reader leaves, because the system closes an app whose icon goes. Not when they leave for
  a screen the app opened, during a take of «سمّع» in the background or by locking the phone: then the next time.
- On Android each icon is an entry of the manifest whose name is for good: renaming the one in use takes the app off
  the home screen. Everything but the launcher must open the activity itself, since a disabled entry opens nothing.
- A debug build has another colour in the place of «الخضراء».

## The store review and the mail

- «قيّم التطبيق» opens the store, and the app then never asks by itself.
- By itself it asks at most once in 60 days, only a reader who came on 3 different days over at least 5, and only
  after some quiet reading or a finished wird or portion. It waits for a rest and never interrupts a recitation or a
  take. Over the page it comes only after a finished wird, once the notice has gone. The system may show nothing, and
  the app is not told; on Android it needs an install from Google Play.
- «ملاحظات واقتراحات» opens the reader's mail app with the version, the system and the model written under a line, on
  the web the system and the browser, and nothing that names the reader. Without a mail app the phones show the
  address; the web, which cannot know, always does.

## «إدارة التنزيلات»

- The recitations, the tafsirs and the tajweed mushaf, with the space they take. A download is the same one wherever
  it was started, and goes on when the screen closes.
- Every deletion asks first. «حذف الكل» covers one tab, never the tajweed mushaf, leaves a tafsir still on its way,
  and hides during a search.

## «النسخ الاحتياطي والنقل»

- One file for Android, iOS and the web. It holds the reader's notes, so the export warns first.
- An import **replaces** the data, whole or not at all. The reader sees the source, the date and the counts before
  they agree. For a signed-in reader it reaches every device, deletions included.
- «التراجع عن الاستيراد» puts the data back once, also after a restart; the next import takes its place.
- Not in the file: downloads (only their names, to offer them again), alerts and the location, and what belongs to the
  device, such as the volume buttons, Do Not Disturb and the icon.
- A file without a wird, of an older app or a reader who has none, leaves the device's own, and so does one of an app
  without the favourites of «القارئ»: an emptied list would go from every device. Any other new field must be optional
  as well: files of older versions still have to open.
- After an import the phones open a new reader and the web reloads every tab, or an open screen would write the old
  data back. A recitation stops.

## Check

- Carry a file from a phone to the web and back: bookmarks, notes, highlights, «حفظي» and «وردي» arrive. Then undo.
- Import a cut file, another JSON file and one whose `version` is higher: each is refused with its own reason, and
  nothing changes.
- On Android change the icon and go Home: the shortcuts, a pinned one, a widget and the notification of a recitation
  still open the app. Update from the version before: the icon stays where it was.
- Open a search result on a phone and on a wide window, turn or fold it, and go Back: section and query are still
  there.
