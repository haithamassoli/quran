---
paths:
  - "shared/core/src/*/kotlin/hifz/**"
  - "shared/core/src/commonMain/kotlin/practice/{Review,PageStanding}.kt"
---

# Why «حفظي» works as it does

The reasons behind the record of memorization, its daily portion and its tests. What the reader sees is in
[hifz.md](../features/hifz.md). The plan this came from, in Arabic, is in the Git history as
`docs/memorization-plan.md`.

The question it answers every day: *I have twenty minutes. What do I review now, and why?*

## Decisions

**One record, fed by everything.** Every recitation and test goes into one `HifzRecord`, and the portion, the advice
and the results are worked out from it. Before, a recitation changed no plan, a test was forgotten when it closed, and
a page missed on the calendar counted as memorized.

**The unit is the part of a page in one surah** (`MushafUnit`). A page alone is too coarse: the last page has three
surahs, and a beginner memorizes them one by one. An ayah is too fine to schedule.

**The portion comes from the time the reader has, and never from what was missed.** A backlog is what makes people
stop. Days away are worked in again from today, and nobody is shown a debt, a broken streak or a judgement. The plan
advises to slow new memorization and leaves the decision to the reader.

**A fixed round, not flashcards.** An algorithm like FSRS gives each card a date of its own. The pages of the Quran
are not independent cards: each one calls up the next. In our simulation such dates also left some pages of a reader
who knows it all unseen for 55 to 119 days at 20 pages a day. So everything memorized comes round in order, and a
share of the time goes first to what is recent and what is weak:

| Two simulated years | Method | Longest a page waited | Recall |
| --- | --- | --- | --- |
| 10 ajza', a new page a day, 20 to review | round with shares | 43 days | 97.7% |
| | round alone | 56 days | 97.5% |
| The whole Quran, 20 pages a day | round with shares | 38 days | 98.2% |
| | round alone | **31 days** | 98.2% |

A reader who knows the whole Quran gains nothing from the shares. Theirs is a round of a fixed length, and the weak
pages come on top of it, not out of it. *This is a model of forgetting that we assumed, not a measurement of people.*

**A page for the round is kept back every day**, or every second day when the time is short. Without it the recent
pages of a slow reader take all the time and the old ones never come.

**The voice proposes and the reader decides.** The recognition can miss a mistake or invent one. A grade can always be
changed, what is only suspected lowers nothing, the notes on pronunciation do not count against memorization, and
every part of it works with buttons and no microphone.

**A right answer proves little, a wrong one something.** One question answered well does not make a page firmer. One
answered badly brings its review closer. What nobody has heard is «لم يُختبر» and not a percentage.

**The ready tests are read off the record, not learned.** Each is a rule about it (`HifzSuggestions.kt`), so its card can
say why it is there, two devices offer the same ones, and nothing about the reader leaves the app. They ask only about
what is memorized: a test the reader cannot pass teaches nothing.

**A test is kept as what it asks, not as a new kind.** Older versions cannot read a record with a kind they do not know,
so a test of the reader's own is one of practice or an exam with a name and a scope.

**Help is counted, not forbidden.** A reader who is stuck otherwise uncovers the whole answer or leaves. A word shown
limits the grade instead (`hintedGrade`), whatever the microphone or the reader makes of the rest.

**The text of the Quran is never altered**, not even to test someone. A wrong choice is a real ayah from another
place, and the answer says where it is from.

**The record is one JSON string** beside the other settings, not a table: it is small, the web and the phones store
the same text, and an import writes everything at once. A unit keeps its last few recitations and folds the older ones
into its state, so there is no history of every event. A record that cannot be read is set aside before anything is
written in its place.

## Estimates

No trial with people who know the Quran by heart has been held. The limits of the grades (`HifzGrades.kt`) and of an
answer the microphone heard (`HifzHeard.kt`), the gaps after a new lesson and after a weak recitation, the shares of the
time (`Picker.kt`) and the length from which a round is too long (`HifzPace.kt`), and the days after which something
counts as long unrecited or as lately missed (`HifzSuggestions.kt`) are our estimates, and may change once there is one.

The test that places a reader asks five questions about a juz, and five more when the result is not clear. By our
calculation, a juz known at 90% passes 94 times in 100, one at 80% 70 times and one at 60% 19 times. That is enough to
name a level and too little for a percentage, so the app shows none.

## Sources

- Reviewing before new pages: a [survey of 308
  students](https://repository.najah.edu/bitstreams/8b9f8b17-040d-40c4-b2ef-3bc8aa70bbca/download)
- Methods of teachers: [الحصون الخمسة](https://archive.org/download/ozkorallh_20181101_2203/14080.pdf),
  [رسوخ](https://archive.org/download/adel-0033/Quraan03208.pdf), [the Turkish
  curriculum](https://dergipark.org.tr/en/download/article-file/4723558)
- Judging in contests, for the marks taken off in a test: [Sheikh Jassim's
  contest](https://islam.gov.qa/jassim/pdf/Guide-Full-Quran.pdf), [اقرأ ورتل](https://quranschools.net/)
- Memory: [the effect of testing](https://pubmed.ncbi.nlm.nih.gov/25150680/),
  [spacing](https://pubmed.ncbi.nlm.nih.gov/19076480/), [recall of long
  texts](https://dukespace.lib.duke.edu/items/7641a8ef-d3d7-4e45-aeef-0989c6c5e69c/full)
- Altering the text to teach it: [a fatwa](https://islamqa.info/ar/answers/315473). That it covers the choices of a
  test is our reading, and worth asking a scholar about.
