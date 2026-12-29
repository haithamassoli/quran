---
paths:
  - "shared/ui/src/commonMain/kotlin/reader/{AutoScroll,TextPagesScroll,TextColumnScroll,VoiceFollow}.kt"
  - "shared/ui/src/commonMain/kotlin/{reader/rendering/FollowedBox,study/tafsir/FollowedWord}.kt"
  - "apps/web/src/reader/{auto-scroll,voice-follow,voice-position}*"
---

# Automatic scroll and following the voice

Two ways to read with both hands free: the page scrolls at a set pace, or it follows the reader's own recitation. Both
start from the reader's tools («الأدوات» in the bottom bar, the left rail in a wide window) in the mushaf, the tajweed
mushaf and the text mushaf. The tafsir mode and the memorization offer neither.

## One thing moves the page at a time

The scroll, the voice and a recitation each keep a row at the foot of the page until its ✕.

- Starting the scroll or the voice ends the other and pauses the recitation, which the microphone would hear. The page
  no longer goes to its ayah either, not even to one it was on the way to. A recitation that starts, also from a
  headset or the lock screen, ends both.
- Nothing starts or resumes by itself. After a pause, a restored screen or a return to the app, only a tap does.

## «التمرير التلقائي»

- At 1× a page takes a minute, whatever the size of the screen and of the text. The next session keeps the pace; on
  the web so does the next visit.
- Horizontal pages turn vertical for the session, and horizontal again on the page reached.
- A drag, anything that opens over the page and the end of page 604 pause it. A tap only shows or hides the bars.
- In the text mushaf the last lines of a page get their share of the minute, then the next page opens at its top. With
  «عمودية» the text goes on without a stop.
- It is no sign of a reader: after a long while without a touch «وردي» stops counting.

## «تتبّع قراءتي»

- The reader recites from anywhere. The model of the memorization finds the place in the whole Quran, tints the word
  and turns to its page.
- It is not a test: nothing is hidden, no mistake is shown, and nothing is recorded or kept.
- The last word of a page opens the next one, so that its first words are in sight before they are due. The two pages
  of a pair turn together, after the last word of the left one.
- While similar passages are told apart the page waits.
- A finger on the page wins; the next word turns to its page again.
- Another mode, a locked phone and leaving the app or the tab end it.

## Check

- Recite 78:30, the last ayah of page 582: page 583 opens before 78:31.
- Start each of the three while another runs, and resume a paused recitation from the lock screen.
- An emulator hears a voice only when the host's microphone is passed through to it.
