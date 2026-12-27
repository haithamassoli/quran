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

A daily portion of reading, of a khatma or of tafsir, counted while the reader reads. On the phones it opens from the
menu of the modes (⋯ on a phone on its side), on the web from «الأدوات» or the rail. Once there is a wird, a small
ring in the reader's bars opens it too. «الحفظ» among the first choices leads to [«حفظي»](hifz.md), which has a
portion of its own.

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

## How a day is judged

- The first wird there is leads: khatma, then reading, then tafsir. Its ring is the one in the bars and on the widget.
- A changed amount holds from today; the days before are judged by the old one.
- A day of rest, a pause and an open wird are never missed. Neither is the day a wird began, and today counts only
  once it is done.
- The commitment is a count of days until seven can be judged, then a percentage.
- «إيقاف مؤقت» stops every wird and silences the reminder of «حفظي» too. The ring leaves the bars.
- «أتممت وردك اليوم، تقبّل الله» comes when reading in the app completes the day, not when an amount added by hand
  does.

## Reminder and widget (phones only)

- «تذكير بوردي» is off at first and offered on the screen during the first week. It is also in «تعديل الأوراد» and in
  [«الإشعارات والأذان»](reminders.md).
- Its text gives the whole portion, not what is left. A day that is done, paused or free has none.
- Its buttons work with the app closed, and the reply takes its place without a sound. «قرأت من مصحفي» adds what the
  mushaf's wirds still lack, and is missing when only tafsir is left. «إيقاف مؤقت» is for three days, and the reply
  can make it a week. «تراجع» takes the answer back and removes the notification.
- After midnight «قرأت من مصحفي» still counts for the day of the reminder, and «إيقاف مؤقت» starts on the new day.
- The + of the [widget](widgets.md) adds a page or five minutes with the app closed, also after the day is done.
  Android writes to the record at once. iOS counts apart, and the app takes in the last seven days when it opens or
  refreshes in the background. A day completed there drops that day's reminder.
- The widget and the reminder know 40 days ahead. After that they wait for the app.

## Where the web differs

- It has no reminder and no widget, and hides the ring in a very narrow window.
- Reading by hand is added to today only; on the phones a tap on an earlier day adds to that one too.
- «ابدأ ختمة جديدة» begins one of thirty days at once; on the phones it opens the plan.

The record is in the backup and [synced](../internals/sync.md): what two devices read on one day adds up.

## Check

- Complete the day by reading, then by hand, then from the widget with the app closed: ring, week and reminder agree.
- Pause, and look at the ring in the bars, the widget and the row of «حفظي».
- A khatma that starts later, a finished one, a day of rest, and a wird of tafsir alone (no «من مصحفي»).
- Leave a page open without touching it: the count stops after some minutes. Open a sheet over it: at once.
- Answer the reminder with the app killed, then take the answer back.
