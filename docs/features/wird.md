---
paths:
  - "shared/core/src/commonMain/kotlin/wird/*.kt"
  - "shared/core/src/commonMain/kotlin/sync/WirdMerges.kt"
  - "shared/core/src/jsMain/kotlin/js/Wird.kt"
  - "shared/data/src/commonMain/kotlin/wird/*.kt"
  - "shared/ui/src/commonMain/kotlin/wird/*.kt"
  - "shared/ui/src/commonMain/kotlin/reader/ReaderWird.kt"
  - "shared/ui/src/commonMain/kotlin/settings/PlanRows.kt"
  - "apps/android/src/main/kotlin/**/{WirdWidgets,WirdWidgetStore,WirdWidgetViews,WirdNotifications}.kt"
  - "apps/ios/**/{WirdActions,WirdCards,WirdWidgets,DailyWirdWidget}.swift"
  - "apps/web/src/reader/wird/*"
  - "apps/web/src/reader/{plans,plan-days,record,days}.{ts,tsx}"
---

# «وردي», the daily reading

A daily portion of reading, of a khatma or of tafsir, or a surah on days of its own, counted while the reader reads.
On the phones it opens from the menu of the modes (⋯ on a phone on its side), on the web from «الأدوات» or the rail.
Once there is a wird, a small ring in the reader's bars opens it too.

## Beginning one

- The first screen is a list of ready wirds, and «أضف وردًا» opens the same list later, under the wirds of the day and
  in «تعديل الأوراد». It is in words because the + beside a wird adds what was read. Each shows what it
  comes to before it begins, and what it changes of the wirds there are. «ورد مخصص» makes one by hand, on the page that
  also changes it afterwards.
- There is one khatma, one reading and one tafsir at a time, and any number of surahs. A ready wird of a kind the
  reader has takes the place of its amount; a khatma under way keeps its page.
- On the web a new khatma can start at the page being read; the beginning of the mushaf is chosen at first.
- What a wird comes to a prayer is a hint. A day has one portion of it and one reminder, not five.
- A new khatma begins on page 1. On the phones its preview offers the page being read as well, unless that is page 1.
- «ختمة رمضان» is offered from two months before until too few of its days are left, and not to who is in the middle
  of another khatma: it would throw away their place.
- «الحفظ» in the list leads to [«حفظي»](hifz.md), which has a portion of its own.
- The ready wirds are in the shared code (`WirdTemplates.kt`) and only set what a reader could set by hand.

## What counts

- Nothing is counted or kept before there is a wird.
- The mushaf in any of its views counts as reading, the tafsir as tafsir. It has to be in plain sight: a sheet over
  it, a recitation that plays, the memorization and the listening mode stop the count.
- The count goes on for some minutes after the last touch, longest during automatic scroll, which is itself no sign of
  a reader.
- A page is read after some seconds on it, fewer for a fast reader. Two facing pages share the time.
- One reading serves both the khatma and the reading. Pages added by hand also count as minutes, at the reader's own
  pace.
- Reading during a pause still counts, and can complete the day.

## The khatma

- It takes pages from where it stands up to a juz ahead. For a reader on page 100, Al-Kahf on a Friday is reading and
  not khatma. A page or two turned too fast is filled in once the reader has gone on.
- With a day to finish by, what was missed is spread over the days left, up to twice the planned amount; beyond that
  the end moves. With pages a day, only the end moves.
- A new khatma begun on a day the last one was read starts tomorrow.
- Ramadan is calculated and can be a day off. A new khatma waits for it; one under way goes on until the end of
  Ramadan.
- Giving a khatma up forgets its place, not what was read.
- It can be a part of the mushaf, some juz or some surahs. Another part is another khatma, so changing it asks first
  when a place would be lost. The old one asks for nothing more that day, unless its portion was read.
- Only khatmas of the whole mushaf are counted as such, or called one when they end.

## A surah on its days

- Only the days it is asked for show it. On a day that asks for nothing, the screen names the next one.
- It is done once all its pages were read in the app that day, in any order. A page or two of a long surah turned too
  fast are forgiven once its last page was read.
- Its check mark says it was read elsewhere: it adds no pages and no minutes. «أتممت الورد» and the answer of the
  reminder mark the surahs of the day too.
- Which of its pages were read is only known of the latest day, so an earlier one is done or missed, never a part.

## How a day is judged

- The first wird there is leads: khatma, then reading, then tafsir, then the surahs of the day, one still to read
  before one that is done. Its ring is the one in the bars and on the widget.
- A changed amount holds from today; the days before are judged by the old one.
- A day of rest, a pause and an open wird are never missed. Neither is the day a wird began, and today counts only
  once it is done.
- The commitment is a count of days until seven can be judged, then a percentage.
- «إيقاف مؤقت» stops every wird and silences the reminder of «حفظي» too. The ring leaves the bars.
- «أتممت وردك اليوم» comes when reading in the app completes the day, not an amount added by hand.

## Reminder and widget

- On the phones «تذكير بوردي» is off at first and offered with each ready wird while it is («ذكّرني به», and «ذكّرني بأورادي» beside
  others, which it turns on for as well), and on the screen during the first week. It is also in «تعديل الأوراد» and in
  [«الإشعارات والأذان»](reminders.md), on the web in «الإشعارات» alone.
- All the wirds share one reminder. Only a surah can have a time of its own, and what falls on one time comes as one
  notification. «الكهف» comes after Fajr unless the reader chose otherwise: after Isha its day would be over. «الملك»
  comes after Isha, whenever the others do. These times stay on the device, as the other reminders do.
- Its text gives the whole portion, not what is left. What is done, paused or free has none. An answer to one
  that came before a pause still counts.
- Its buttons (phones only) work with the app closed, and the reply takes its place without a sound. «قرأت من مصحفي» adds what the
  mushaf's wirds the notification is about still lack, and is missing when it is about tafsir alone. «إيقاف مؤقت»
  is for three days, and the reply can make it a week. «تراجع» takes the answer back and removes the notification.
- After midnight «قرأت من مصحفي» still counts for the day of the reminder, and «إيقاف مؤقت» starts on the new day.
- The + of the [widget](widgets.md) adds a page or five minutes with the app closed, also after the day is done. It is
  missing while a surah leads, of which a page more says nothing. Android writes to the record at once. iOS counts
  apart, and the app takes in the last seven days when it opens or refreshes in the background. The khatma, reading or
  tafsir completed there drops that day's reminder, unless it asks for something else too.
- The widget and the reminder know 40 days ahead. After that they wait for the app.

## Where the web differs

- It has no widget, and hides the ring in a very narrow window.
- Reading by hand is added to today only; on the phones a tap on an earlier day adds to that one too.

The record is in the backup and [synced](../internals/sync.md): what two devices read on one day adds up.

## Check

- A ready wird over one there is: the note in its preview, and the page a khatma goes on from.
- «الكهف» alone: on a Friday, on another day, marked and taken back, and what the widget and the reminder say.
- Complete the day by reading, then by hand, then from the widget with the app closed: ring, week and reminder agree.
- Pause, and look at the ring in the bars, the widget and the row of «حفظي».
- A khatma that starts later, a finished one, a day of rest, and a wird of tafsir alone (no «من مصحفي»).
- Leave a page open without touching it: the count stops after some minutes. Open a sheet over it: at once.
- A phone on its side: the ring, the week and the button are seen without scrolling, down to the 310 points Chrome
  leaves on Android. Turn the phone with a form open, or a question over it: what was chosen stays.
- Answer the reminder with the app killed, then take the answer back.
- «الملك» beside a khatma, with the reminder after Asr: two notifications, and an answer to one leaves the other.
