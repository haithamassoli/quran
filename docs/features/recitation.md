---
paths:
  - "shared/ui/src/commonMain/kotlin/reader/{Recitation*,Reciter,Take*,Teacher,Suspicions,HeardWords}.kt"
  - "shared/ui/src/commonMain/kotlin/reader/{ReportSheet,ReviewNote,NoteText,SlipSection}.kt"
  - "shared/ui/src/{androidMain,iosMain}/kotlin/reader/{Reciter*,RecitationService*,VoiceWriter*,MistakeAlert*}.kt"
  - "shared/ui/src/{androidMain,iosMain}/kotlin/reader/{TakeMicrophone*,TakePlayer*,Vibration*}.kt"
  - "shared/data/src/commonMain/kotlin/recitation/TilawaModel.kt"
  - "shared/core/src/commonMain/kotlin/practice/{CheckGroup,Slip,Madd,SimilarSlips,TilawaAssets}.kt"
  - "apps/ios/iosApp/{TilawaReciter,TakeMicrophone,MistakeAlert}.swift"
  - "apps/web/src/reader/practice/{recitation,reciter,engine,engine.worker,recorder,teacher,suspicions,chime,guided}.{ts,tsx}"
  - "apps/web/src/reader/practice/{metrics,results,hero,player,outcome}.{ts,tsx}"
---

# Reciting to the microphone

«سمّع», in the bar of [the memorization mode](memorization.md), listens to a recitation from memory, uncovers the
words it hears and lists the mistakes at the end. Without it the mode hears nothing. [«حفظي»](hifz.md) is the record
of what is memorized, and takes grades from here. «تتبّع قراءتي» only follows a reading and judges nothing ([automatic
scroll](automatic-scroll.md)).

## A take

- **Phones:** it starts at once and finds the voice anywhere in the Quran, turning pages with the same take. «الأدوات»
  › «تسميع مقطع» limits it to a passage.
- **Web:** it asks for the passage first and stays on the page shown. A longer passage, from the weak spots or
  «استمع وردّد», opens in a sheet that turns its own pages.
- The first take explains the download and privacy. The model comes from the project's own address, which installed
  apps keep asking for ([recitation-models.md](../operations/recitation-models.md)). The sound is processed on the
  device and never sent.
- A download of the model that was cut, cancelled or ended with the app goes on with the next take. «إلغاء» and
  leaving the app stop it. The smaller files begin again; on the phones they go on without the reader.
- **Web:** after a short cut the download goes on within the same take. It ends with the error when nothing has come for
  about a minute.
- Listening covers the page, or only the passage. If the microphone or the model fails, what was uncovered before
  stays.
- Only what was heard is uncovered; a gap that was skipped stays hidden. While several similar places fit, the page
  waits and does not turn.
- A dashed underline may still be taken back, a solid one is confirmed. A word left out is noted about two words
  later.
- A hint during a take counts as help.

## What it checks

- «مستوى التحقّق» starts at «سهل», the words alone. The higher levels add notes on pronunciation. They are
  experimental: they never vibrate, never stop a take and never lower a grade.
- **«وضع المعلّم»** (off at first) stops at a word left out or changed, not at one added. The microphone stays open:
  reading the word again goes on, and so do «تجاوز» and reciting on past it. A word it stopped at is in the review
  even when put right, but not when the app takes its doubt back before the reader has gone back.
- **«الاهتزاز عند الخطأ»** (on at first) is not offered where the device cannot vibrate: an iPad, Safari. On Android
  it vibrates on a silent phone too. Off, the teacher keeps its sound.
- The rules of the teacher and of the early notes exist twice, in Kotlin and in the web's TypeScript. Change both.

## Leaving the app

- Leaving the app, the tab or the mode cancels a take. A permission dialog does not.
- **«متابعة الاستماع والشاشة مقفلة»** (phones, off at first, stays on the device) lets it go on behind the lock screen
  and in other apps, until «إنهاء» or five minutes without recitation. A take that is still loading ends all the same.
- Android shows a notification with «إنهاء»; without that permission the take still goes on. On iOS a call that keeps
  the microphone ends the take, and what was heard is reviewed.

## «مراجعة التسميع»

- «ليس خطأً» dismisses a note everywhere at once: the counts, the underline, a saved result and the grade in «حفظي».
  «تراجع» brings it back.
- **What is memorized is graded without being asked**, when the take covered it from end to end: a page, or the part
  of one that the reader knows or learns today. The reader can change the grade under «في حفظي», and their choice then
  stands whatever they dismiss. Closing the review keeps it. The rest is only offered.
- «المتشابهات في تلاوتك» names a place left for its twin. It is not in a saved result; where one of the two is
  memorized, «حفظي» asks about the pair again ([similar passages](similar-passages.md)).
- **The recording** lasts as long as the review. Closing asks first unless «حفظ التسجيل» was used, and the next start
  of the app deletes what was left behind. «إعادة المقطع» and «تسميع جديد» do not ask.

## Check

- An emulator hears a voice only when the host's microphone is passed through to it.
- Leave out a word in the middle of an ayah, with the teacher on and off. One left out before the place is found goes
  unnoticed.
- Say nothing, then end the take: the review says so and has nothing to save.
- Recite two similar ayahs one after the other, both whole: «المتشابهات في تلاوتك» should not appear. The model still
  gets a few of these wrong.
- Dismiss the only note on the words of a memorized page: its grade in «في حفظي» improves, unless the reader had
  chosen one.
- Turn or fold the phone, and lock it, in the middle of a take.
