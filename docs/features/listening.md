---
paths:
  - "shared/ui/src/{commonMain,androidMain,iosMain}/kotlin/listening/**"
  - "shared/ui/src/commonMain/kotlin/reader/ReaderListening.kt"
  - "shared/{core,data}/src/commonMain/kotlin/listening/**"
  - "apps/ios/iosApp/CarPlaySceneDelegate.swift"
  - "apps/web/src/reader/listening/**"
---

# Listening

One recitation, heard in two places: «وضع الاستماع», a screen of its own in the menu of modes, and the mushaf, from
«استماع» beside the bottom bar or «استمع من هنا» in the ayah sheet. Elsewhere: [how reciters are
added](../internals/books-and-reciters.md) and the [player widgets](widgets.md).

## What keeps playing

- Leaving the listening mode, locking the phone, going Home and swiping the app away on Android leave the voice alone.
  The mushaf shows its row, also while paused, until «إنهاء التلاوة». On the web, leaving the listening mode in a
  pause brings no row that was not there before.
- The page turns with the ayah. A reader who turns away is never pulled back: the voice goes on, and
  «عُد إلى موضع التلاوة» returns. The tafsir mode and the text mushaf mark the ayah without turning.
- The audio of a word and the sessions of [automatic-scroll.md](automatic-scroll.md) pause it; memorization ends it.
- Lost headphones pause it. After a call it goes on by itself, on iOS only if the system allows it.

## What comes next

- Each surah remembers its ayah. A surah chosen in the listening mode starts there, and so do those after it. A
  recitation begun in the mushaf takes each next surah from its first ayah.
- Another reciter keeps the ayah, and starts nothing when paused. A new speed is heard from the same word and is kept.
  Choosing the surah being heard does not start it over.
- After al-Nas the recitation stops, unless it is shuffled.
- In the system's controls, on headphones and in the car, previous and next skip whole surahs.
- A recitation of Warsh is moved to the ayah count of the mushaf, so two ayahs may be heard as one.

## «التكرار»

An ayah, a passage, the page or the surah, a number of times or until it is stopped: from the row in the mushaf, beside
the speed, or with «تكرار» in the listening mode, which picks a passage of one surah.

- Turning it on goes on from the same word, as the first time. A passage chosen elsewhere is heard from its start.
- After the last time the voice stops at the start of the passage instead of going on. A message offers
  «كرّر مجددًا», and waits for a reader who was away.
- The steps and the slider stay within it, but a single ayah goes along with a step and is counted anew.
- Another reciter who has its surahs keeps it. Another place, a new draw, a selected recitation and a restart end it.
- «مؤقّت النوم» goes before it: the repeat then waits, and goes on with the voice.

## Voices and «تلاوات مختارة»

«القارئ» holds the reciters, single recitations known for their beauty or their rarity, and the reader's favourites.
One search goes through all three, and a list without a match points to the one that has some.

- **A reciter who recorded only some surahs** says how many. His list, the slider of surahs and the shuffle hold those
  alone. When he takes over in a surah he does not have, he starts at the next one he has, and the row says which.
- The mushaf never leaves the reader without a voice: a surah asked for there that the reciter did not record is heard
  in a whole recitation, his own if there is one, which stays the voice until another is chosen. A recitation that runs on by itself in the mushaf stops at the gap.
- **Favourites** are reciters and selected recitations with a star. They are in the backup and synced with the account.
  One that loses its star stays in the list until the reader leaves it, so a slip of the finger can be undone.
- **A selected recitation** is one file, often part of a surah. Its ayahs are followed as elsewhere, also where the
  reciter goes back and repeats some: a step or the slider goes to a place in the recording, not to an ayah.
- They are listed under their reciter, in the order of the mushaf, and play one after the other in that order. They
  are neither shuffled nor downloaded: they are streamed from TvQuran, which is named under the list.
- They are a visit. The reader's surah, ayah and reciter wait unchanged, come back with a choice of a surah or a
  reciter, and are what a restart of the app or a reload finds.

## «الاستماع العشوائي»

- A shuffle draws at once, when a surah ends and when the same choice is tapped again. It is kept across launches.
- It never draws what was just heard, nor a reciter of another riwaya: a listener to Hafs does not get Warsh by lot.
- With «قارئ عشوائي» a surah that ended starts over in another voice.
- Next draws again; previous goes back to what was heard before the draw.
- «استماع» and «استمع من هنا» go back to «بالترتيب».

## «مؤقّت النوم»

- The minutes run during a pause too. When they are over the ayah is finished first, and the next one waits.
- «نهاية السورة» stops before the next surah or draw, and goes back to the start of the surah; the page stays.
- Ending the recitation, a restart of the app and a reload clear the timer.

## Without a connection

- Whole recitations and single surahs are downloaded from «التلاوات المحفوظة» and «قائمة السور», without changing the
  voice being heard. A surah picked by name goes before the rest of a whole recitation.
- A stopped download keeps what is complete and goes on only when asked. If a surah fails, those behind it are
  dropped.
- The last 100 ayahs heard also play offline, for the few reciters with a file per ayah.
- **Web.** A download first checks the browser's free space, then also prepares the reader itself: without that
  nothing opens offline. «تجهيز المصحف دون اتصال» finishes one stopped before that.

## The listening screen

- Left alone while the voice is heard, everything but the ayah fades. The next touch only wakes the screen, even over
  the hidden pause button. It never rests in a pause, under a sheet or with the keyboard on a control, nor, on the
  phones, with a screen reader.
- Folding or turning the device keeps the ayah and an open sheet.
- A link to this screen waits silently on its ayah, and the reader's own place stays saved until they play.

## In the car

Android Auto and CarPlay list the surahs, the reciters and «المنزّلة», which holds only recitations downloaded whole.
A surah plays in the current voice, a reciter takes over the current surah. Selected recitations are not listed there;
one begun on the phone goes on in the car.

- The car says why a voice failed. Only CarPlay can tell a missing connection from a recording that did not load, and
  offers another try.
- Android Auto takes a spoken surah or reciter; words that name neither change nothing. Said to the phone's Assistant,
  the request opens the listening mode.
- **Testing Android Auto:** any install, on a phone with the Desktop Head Unit or on an Android Automotive emulator.
- **Testing CarPlay:** a build signed by the app's team, which has the entitlement. Xcode 27's Simulator has no
  CarPlay: use a car, or an iPhone on USB with Siri on and Device Hub › Device › CarPlay Simulator.

## Check

- A reciter with a file per surah, such as ماهر المعيقلي: starts on the chosen ayah, runs into the next without a gap,
  and steps and the slider land on the exact ayah, at 3× too.
- 2:282: clear of the controls, and whole at rest.
- Repeat the last ayah of a surah twice with the phone locked: it is heard twice, and the next surah does not start.
- Let a surah end in the listening mode, then in the mushaf: the next one starts where it was left, then at ayah 1.
- Shuffle, press next twice, then previous twice: what was heard comes back.
- محمد رفعت (three surahs) after al-Baqara, and a selected recitation in which ayahs return, such as الحاقة
  of مصطفى إسماعيل: the marked ayah is the one heard, also after a step back.
- «القارئ» on a phone, upright and on its side: open a reciter with several selected recitations, star one of them and
  a reciter, restart the app, and play both from «المفضلة».
- Flight mode: a downloaded surah plays, another fails and can be tried again.
- Lock the phone at the end of a streamed surah: the next one starts.
- Search the surahs, the voices and the downloads on a phone and on a tablet, both on their side: the keyboard stays
  open, and matches show above it.
