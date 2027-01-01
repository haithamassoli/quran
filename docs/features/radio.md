---
paths:
  - "shared/core/src/*/kotlin/radio/**"
  - "shared/core/src/jsMain/kotlin/js/RadioInfo.kt"
  - "shared/data/src/commonMain/kotlin/radio/**"
  - "shared/ui/src/{commonMain,androidMain,iosMain}/kotlin/radio/**"
  - "shared/ui/src/commonMain/kotlin/listening/PlaybackTurn.kt"
  - "apps/web/src/reader/radio/**"
  - "apps/web/src/lib/quran/radio.ts"
---

# Radio

«الإذاعة», behind its button in the header of [the listening mode](listening.md): the stations, channels, read tafsir and
videos of [MP3Quran](https://docs.mp3quran.net). It is heard and not read: no ayah is followed.

## What is heard

- The screen offers what was heard last, and before that the station from Saudi Arabia. Nothing sounds before a press. A
  channel or a video is never offered: it cannot sound from a screen without its picture.
- **A station or a channel is live or nothing.** A pause closes the connection, and playing goes on with what is
  broadcast then. The read tafsir and the videos keep their place and have a slider; the tafsir runs on into its next
  part.
- **A picture stops when nobody sees it**: in another screen, in another app, with the phone locked or behind another tab.
  A station goes on through all of those, as a recitation does.
- **One voice at a time.** The recitation and the radio take the speaker and the system's controls from each other, and
  neither comes back by itself. The audio of a word pauses the radio too, and memorization ends it.
- A lost connection is asked for again for half a minute, also with the phone locked, and then given up with a message. A
  station that refuses says so at once.
- «مؤقّت النوم» goes by the minutes alone and survives a pause and a change of station.
- «الآن: سورة …» is what the station itself announces. Most announce nothing, or the name of their software, which is left
  out (`RadioTitles.kt`). The web has none: a browser does not tell a page.
- The star of a program is in the backup and not in the account.

## The list

It is part of the app, as the reciters are: nothing is asked at the start, and a new station comes with an update. An `id`
is for good, for it names what was starred. MP3Quran streams are played from where they are and never through a server of
ours.

- The host of the Saudi station sends every listener on to an address without HTTPS, which has one all the same. Android's
  player keeps to HTTPS by itself, iOS is given the address already corrected (`RadioLibrary.securely`), and browsers
  correct it themselves.
- Some stations of MP3Quran are down for a time. They stay in the list, for their stars.
- A browser without HLS, such as Firefox, plays no channels and says so. A library for it would weigh more than the rest of
  the radio.

## Not there

Downloads, a picture over other apps, the car's menus, widgets and links.

## Check

- The Saudi station, تلاوات متنوعة (it announces surahs), a channel, a part of التفسير الصوتي and a video.
- Lock the phone for a few minutes, then switch the network off and on again: the station comes back.
- Play the recitation while a station is heard, and the other way round, from the screen and from the system's controls.
- Pause a station: the system shows no more traffic of the app.
- A channel on a phone on its side; then go Home and come back: it waits for a press.
- «الكورية» in «لغات أخرى» while it is down: a message, and the one after it plays.
