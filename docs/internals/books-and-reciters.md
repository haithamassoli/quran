---
paths:
  - "shared/core/src/*/kotlin/study/{DownloadableTafsir,HostedTafsir}*.kt"
  - "shared/core/src/*/kotlin/study/quranpedia/**"
  - "shared/core/src/*/kotlin/practice/{Reciters,Reciter,Riwaya,AyahNumbering}*.kt"
  - "shared/core/src/*/kotlin/listening/Excerpt*.kt"
  - "shared/data/src/*/kotlin/study/{Wahy,Quranpedia,Hosted,DownloadedTafsir,TafsirSource}*.kt"
  - "shared/data/src/*/kotlin/study/{AssetTafsirSource,DownloadResuming,TafsirFiles}*.kt"
  - "shared/data/src/commonMain/kotlin/listening/**"
  - "shared/data/src/commonMain/kotlin/network/SideBySide.kt"
  - "apps/web/src/reader/study/{wahy,quranpedia,hosted,unpack,downloads,tafsir-db}*"
  - "apps/web/src/reader/listening/{sources,timing,reciters}*"
  - "apps/web/src/app/api/{tafsir,recitation}/**"
  - "apps/web/src/app/api/relay.ts"
  - "tools/quran-data/muharrar.py"
---

# Books and reciters from elsewhere

The data pack holds six tafsirs. The web serves them all; the phones carry المختصر alone (`mobile_pack.py`) and
download the other five like any further book. Those, and every recitation, come from someone else's server, without
an account and without saying where the reader is; two books come from ours ("Our own copy" below). The phones ask it
directly. The browser does so where the host allows it, and otherwise through our own server (`/api/tafsir`,
`/api/recitation`).

The catalogs are written into `shared/core` (`DownloadableTafsirs`, `Reciters`, `Excerpts`): they change with an update of the
app, and nothing is asked at the start.

**An id is for good.** It names the reader's choice, the folder or the file of a download and the backup. Append
books, put a new reciter in the order of the names, and never remove, rename or reuse an id. A new book raises
`SYNC_VERSION` as well ([sync.md](sync.md#adding-something-to-what-is-synced)).

## Tafsirs

- **Wahy** answers surah by surah. Its catalog has the source ids.
- **Quranpedia** gives one file for each book, with the printed pages every ayah is on; the device turns them into
  passages (`study/quranpedia`). Its licence lets apps include its books and asks for a link where possible.
- **To add a book of Quranpedia**, download its dump, describe the edition in a `QuranpediaBook` (where the text
  starts and ends, how it marks footnotes and passages) and compare the passages with the printed book. The editions
  differ more than their format suggests. Introductions, indexes and running heads stay out; footnotes stay, at the
  end of their passage.
- **Our own copy** (`HostedTafsir`) is for a book whose publisher lets the apps carry it and offers no file of it,
  or only a far larger one. It lies in the folder `tafsirs` of the R2 bucket `aywabayan-models`, beside the
  [models](../operations/recitation-models.md), and the same rule holds: never change or delete a file there. A
  corrected book gets a new name and is uploaded before the catalog names it, with its new size. The apps never
  fall back on the publisher's file: it would cost many times the data the list promised.
- **«البحر المحيط»** is one of them because Quranpedia's dump repeats a passage for every ayah that shares it, which
  makes it five times the installed book. Our file holds what the import makes of the dump, with the credit and the
  version that the licence asks of whoever publishes the data as a file. The licence also asks for a current copy, and
  corrections do not reach ours by themselves:
  [tools/quran-data](../../tools/quran-data/README.md#البحر-المحيط) says how to make a new one.
- **«التفسير المحرر»** is the other, with the permission of مؤسسة الدرر السنية, given because the app is free. It
  explains a section of ayahs at a time, so all of them open the same passage, which begins with the numbers of the
  ayahs it is about. Its footnotes, which are its references, are missing, and its author line says so.
  [tools/quran-data](../../tools/quran-data/README.md#التفسير-المحرر) says how the file is made.
- **Installed whole or not at all.** A book is written to a temporary file, checked, then moved into place. One that
  covers less than the catalog says never replaces an installed one. Quranpedia keeps correcting its books, so 95% of
  the recorded coverage is enough there. Some books cover chosen ayahs only: that is not a failure.
- **For development**, a folder of `<slug>.db` files replaces the network: `-Paywabayan.tafsirsDir=<folder>` on
  Android, `QURAN_TAFSIRS_DIR` for Xcode and the JVM. Tests need no network and no book.

## Recitations

- **Timings fit only the file they were made for.** Never pair one source's times with another's file. Where a source
  has no surah file with good timings, a file for each ayah is used instead.
- **Before you add a reciter**, compare the length of each file with the end of its timings, and its ayahs with the
  time other reciters take for them: a source may serve another recording than the one it timed. Every ayah
  of a surah has to be there. A reciter without all 114 is listed with the surahs that pass (`Reciter.partial`), not
  with those the source has files of. At most three ayahs of a surah may lack a time of their own; they are heard with the
  ayah before. `Reciters.kt` says who was left out and why, so nobody checks them again.
- **Only files of constant bitrate, with padded frames.** The players seek a stream by its bitrate, or by a table too
  coarse for ayahs: in a file whose bitrate varies, the ayah heard is seconds away from the one marked. Look for a
  `Xing` tag, and compare the bitrate of frames from several places. At 44.1 kHz a frame also needs a padding byte now
  and then to reach its bitrate. Some encoders leave it out, and the error grows with the surah: compare the length the
  bitrate gives with that of the frames. A surah more than a second off is left out of the voice, also where the phone
  would seek a downloaded copy exactly.
- **MP3Quran** (v4) names a recitation by the folder of its files, and lists the ayahs as they are heard, with the
  opening and repetitions. A few surahs are timed by its former API (v3) alone, and are still asked there
  (`SurahTiming.Mp3Quran.former`): compare both before you drop that. Browsers keep the timings under their address, so
  the former one has to be known for every voice released with it.
- **Itqan** freezes each version it publishes. The catalog names the version that was checked, and a newer one is
  checked again before it is named. Where a recitation has a second encoding with padded frames and timings, that one
  is used.
- **Selected recitations** (`Excerpts`) are files without timings. Theirs were made once, offline, by the model that
  hears the reader, and are kept in the catalog: `Excerpts.kt` says how far they were checked. An ayah may have
  several marks, so code that follows one keeps the number of the mark. The files stay at TvQuran: it offers them for
  download, which is no permission to serve them from elsewhere.
- **Other riwayat may count the ayahs otherwise** than the mushaf: Warsh has 6,214, not 6,236. `AyahNumbering` moves
  their timings: an ayah that begins inside one of theirs is heard with the one before. A shared count is not a shared
  riwaya, so whatever keeps the reader in one asks `Riwaya`.
- **What arrived of a surah before the connection was lost** stays on the phone, and asking for the surah again goes on
  from there. It is never counted or weighed as a download, and never joined to another version of the file: a new
  host has to answer `Range` and `If-Range`, or a cut download starts over. It goes when the reader stops the download
  or deletes the recitation, when the disk is full, and after a week.
- **iOS stops the app about half a minute after the reader leaves it**, and a download with it. It goes on from there
  when they are back. A simulator stops nothing: check this on an iPhone.
- **Android freezes the app about a minute after the reader leaves it.** From Android 14 on, a job of the system keeps
  every download going, tafsirs and the tajweed mushaf included, and shows a notification. On an older Android it waits
  for the reader, as on iOS.
- **A surah with a file per ayah** is downloaded two ayahs at a time, by the same `SideBySide` as the pages of the
  [tajweed mushaf](../features/tajweed.md). After an outage it goes back to that a few times only, and after a refusal
  (429, 5xx) not at all: the hosts are other people's. An ayah to be heard goes before those of a download.
- **Sizes** are measured from the files, because the reader sees them before a download.
- **A file per ayah is heard while it arrives from iOS 27 on**, if that takes longer than a moment, and kept once it is
  whole: a part of one is never on the disk. If nothing is heard of it by then, the player gets the file, as on Android
  and an older iOS, which wait for all of it: Android's MediaPlayer reads the end of most of these files before it plays
  their start, and says of one that broke off that it was heard to its end; the older iOS has not been tried. A cut ayah
  goes on where it stopped if the connection returns: within half a minute where what came is heard meanwhile, and
  within ten seconds of silence elsewhere. If not, the reader is told, and the next ayah never starts instead.
- **The browser** plays any host, but can only save a file whose host allows it. The files of a host that does not,
  and all timings, go through `/api/recitation` on our server.
