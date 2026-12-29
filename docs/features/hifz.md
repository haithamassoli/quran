---
paths:
  - "shared/ui/src/{commonMain,androidMain,iosMain}/kotlin/hifz/*.kt"
  - "shared/ui/src/commonMain/kotlin/reader/PortionControls.kt"
  - "shared/core/src/commonMain/kotlin/{hifz/*,practice/QuizPartners}.kt"
  - "shared/core/src/commonMain/kotlin/sync/HifzMerges.kt"
  - "shared/data/src/commonMain/kotlin/hifz/*.kt"
  - "apps/web/src/reader/hifz/*"
  - "apps/web/src/reader/{plans,plan-days,record,days}.{ts,tsx}"
---

# The record of memorization

«حفظي» knows what the reader has memorized and how firm each page is, and gives a portion to review each day. Hiding
the words of a page is [the memorization mode](memorization.md), and [«سمّع»](recitation.md) listens through the
microphone, for a page of the portion and for the answer of a test. [Its design](../internals/memorization.md) has the
reasons: the unit, the grades, the round, why nothing is ever overdue.

It opens from «الأدوات», in «وضع الحفظ» too, or the rail, and from the settings; on the phones also from the widget,
the app icon's shortcut and its reminder.

## Reaching each state

- **First run:** «أين أنت من الحفظ؟» and the questions after it. «ابدأ من جديد» in «إعدادات الخطة» asks them again;
  what is memorized, its results and the tests stay. Pages recited whole before there was a record are chosen already.
- **Day of rest:** take today off «أيام الورد». «أريد أن أسمّع» gives a portion all the same.
- **Paused:** «إيقاف الخطة مؤقتًا». The portion, what «اليوم» suggests and the reminder stop.
- **Goal:** «هدفي»: [something to memorize](goal.md), an exam or the nights of taraweeh. Until the last day of an exam
  or the taraweeh the round goes over its pages only.
- **Short day:** «يوم خفيف» leaves out the new lesson. «أكمل بقية الورد» then brings back the rest.
- **Finished day:** grade every item. A take that covers an item ticks it off, wherever it began.
- **Return:** «أهلًا بعودتك» shows after 30 days without a recitation, until something is recited.

## The portion

- It is worked out from today and never from what was missed. Everything memorized comes round, however firm.
- It does not change while it is recited. A change of the plan works out only what is left.
- The day turns at local midnight, also on an open screen.
- A lesson shows its words until «حفظته، أخفِه». After «لم أستحضرها» it is not memorized, and stays for the day.
- Correcting the last grade replaces it: it is no second recitation, and it stays on its own day.
- Leaving in the middle keeps what was graded. The phones come back to the same item even after the system ended the
  app; on the web a reload leaves the portion.

## Suggestions

- One at a time, and never a decision made for the reader: the return, advice to slow new memorization,
  «هل تريد أن نتأكد من حفظك؟», a test of a finished juz.
- «ثبّت ما تخلط فيه», under «إن أحببت», brings back at most three mixed pairs a day. It is not part of the portion or
  its ring, and is absent on a short day, a day of rest, a pause and a return. «متشابهات محفوظي» in «اختبارات» lists
  all of them ([similar passages](similar-passages.md)).

## «اختبارات»

«اختبرني» begins a short test at one tap; the button beside it, «خصّص الاختبار», makes one. The rest of the page is
«مقترح لك», «اختباراتي», «أنواع أخرى» and «آخر النتائج».

- **«مقترح لك»** is worked out from the record and the day: what went wrong lately, the pairs that are mixed up, a juz
  just finished, what is weak, long unrecited or never tested, the goal. The cards stay the same all day unless a
  recitation or a test changes what they are about. A reader the record says nothing of sees none.
- **A test of one's own** is from any ajza', surahs and pages together, for a number of questions, a time, or «بلا حد».
  Only what is memorized is offered and asked about. Pages written and not added yet count as chosen, and a test
  without a part chosen does not begin. Kept in «اختباراتي» it is one tap away on every device.
- **The clock** runs only while the test is in front, and never cuts an answer off: the question on the screen is still
  graded. «إنهاء» ends a test by the clock or without limit at the last answer, and what was answered counts.
- **«تجربة لا تُسجَّل»** writes nothing at all: no result, no weak spot, no change of the plan. A test
  kept with it on stays so each time.
- **Help in a question.** «أين هذه الآية؟» costs nothing. Where another ayah begins with the same words its place is
  there from the start. «كلمة» gives the next word and limits the grade, also the one the microphone proposes; an exam
  does not have it.

What holds in every test:

- Every ayah shown is the Quran's own: a wrong choice is a real ayah from elsewhere.
- «سمّع الجواب» listens to an answer said from memory. The words come out of their bars as they are heard, and one that
  was passed over stays covered without a word about it. The take ends by itself once the end of what was asked was
  read and the voice is silent. Only then is what went wrong marked and a grade proposed; going on accepts it, «تعديل»
  gives another. Nothing heard is another attempt, never a mistake. «أظهر الجواب» needs no microphone, and the reader
  grades themselves.
- The card follows the voice until the reader scrolls away; «عُد إلى موضعي» goes back. A screen reader is never told a
  covered word.
- A question whose text stands in several places, or that goes on from what two ayahs share, offers no microphone.
- In an answer of several ayahs the mistake is kept for the ayah it was in, not for the one the answer begins with.
- A result stands beside the last one that asked the same kinds about the same parts, whatever its name. A quick test
  stands beside none.
- «أعد ما فاتك» asks the questions missed once more. It is practice: the record keeps nothing of it.
- «أجّل السؤال», or a swipe of the card to the right, asks a question again after the others, once. It is no
  answer: the record hears nothing of it, and the result only says how many were not come back to. An exam, «تحديد
  المستوى» and a question a word was given in do not have it.
- In «محاكاة اختبار رسمي» either «التطبيق» listens, stops the reader at a mistake as «وضع المعلّم» does and counts, and
  colours the bars without showing a word, or «شخص معي» holds the device, sees the answer from the start and counts. The counts can be corrected either way.
- One right answer never makes a page firmer. A wrong one can lower it, and adds the ayah to «راجع أخطائي», the same
  drill as «راجع مواضع ضعفي» of the memorization tools.
- «تحديد المستوى» changes only pages that were never recited.
- A test left in the middle records nothing. The phones ask first and keep the test when the system ends the app; the
  web does neither.
- Without the text pack the tests say so, and the rest of «حفظي» works.

## Across the apps

- The rules and the record's format are written once, in
  [`shared/core`](../../shared/core/src/commonMain/kotlin/hifz), and the web runs the same code.
- The record is in the backup and in the account. What is done on one device is done on the other
  ([sync](../internals/sync.md)). A record that cannot be read is set aside, not overwritten.
- «تذكير بورد الحفظ» is off at first ([reminders](reminders.md)). «سمّعها», which recites a page
  from the map of «تقدّمي», is on the web alone.
- «إخفاء الأعداد والدرجات» hides the counts of the portion and of what is memorized, and the scores, also in
  «أدوات الحفظ», in [«تقدّمي» of the settings](progress.md) and during the portion. The minutes left and the reasons
  keep their numbers.

## Check

- Grade an item, then correct it: the page keeps its size when the button for it appears, and the items left stay.
- Recite one take over two items: both are done. One over half of a page known whole counts for nothing.
- In «تقدّمي» each strength has a sign besides its colour.
- Memorize nothing and choose no new lesson: «اليوم» says what to do next.
- Turn the phone in the middle of a question, after a word was shown and while an exam is counted: nothing is lost.
- Leave a timed test for another app and come back: the clock stood still. Let it run out during an answer.
- Answer a test with the microphone: rightly, leaving an ayah out, and in silence. Scroll away during a long answer and
  come back. In an exam leave a word out, then press «افتح عليّ».
- Put a question off, take it back, put it off again and answer it at the end.
- End the app in the middle of the first questions, of a portion and of a test.
