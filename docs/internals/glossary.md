---
paths:
  - "shared/ui/src/commonMain/composeResources/values/*.xml"
  - "apps/web/messages/ar.json"
---

# Glossary

What the screens call a thing and what the code calls it. The labels are Arabic and the code is English, and they are
not translations of each other: «وردي» is `wird`, but «حفظي» is `hifz` and «وضع الحفظ» is `practice`. The packages of
`shared/*` and the folders of `apps/web/src/reader` mostly share their names.

| On the screen | In the code | What it is |
| --- | --- | --- |
| «المصحف» | `PageMode.READING`, `reading` | the printed pages, drawn from line images |
| «المصحف المجوّد» | `tajweed` | the same pages in fonts that colour the rules of recitation |
| «المصحف النصي» | `study.tafsir` on the phones, `study/text-*` on the web | the Quran as text whose size can change |
| «التفسير» | `study.tafsir`, `study/` | a commentary beside or in place of the page |
| «وضع الحفظ» | `practice` | hides the words of the page and shows them step by step |
| «التسميع» | recitation, take, `reciter` | the app listens to the reader; one run is a *take* |
| «تتبّع قراءتي» | voice follow | the page follows the reader's voice and judges nothing |
| «حفظي» | `hifz` | the record of what is memorized, its plan, today's portion and the tests |
| «وردي» | `wird` | the daily reading, the khatma, the daily tafsir and the surahs on days of their own |
| «تقدّمي» in «الإعدادات» | `progress` | what «وردي» and «حفظي» come to; each has a section of that name for itself |
| «وضع الاستماع» | `listening` | plays a recitation without the page |
| «تلاوات مختارة» | `Excerpt`, `excerpts` | single recordings, listened to beside the reciters |
| «استمع وردّد» | `ListenSession`, `practice/listen` | repeats a passage over the page, to learn it |
| «المتشابهات» | `similar` | passages that are easily mixed, from the scholars' table |
| «الفواصل» | `bookmarks` | named, coloured bookmarks, each on one ayah at most |
| «المفضلة», «الملاحظات» | `saved` | starred ayahs and notes on ayahs |
| «المفضلة» in «القارئ» | `ListeningFavorites`, `listening/favorites.ts` | starred reciters and selected recitations |
| «الإذاعة» | `radio` | live stations and channels, the read tafsir and videos, over the listening mode |
| «التظليلات» | `annotations` | highlights and notes inside the tafsirs |
| «آخر القراءات» | `history` | where the reader was |
| «الفهرس» | `index`, `navigation/` on the web | the list of surahs and what the reader saved |
| «السمة» | `ornaments` | the frame, the surah headers and the colours around the page |
| «إدارة التنزيلات» | `downloads` | recitations, tafsirs and the tajweed mushaf kept on the device |

Words of the code that no screen shows:

- **unit** (`MushafUnit`): the part of one page that belongs to one surah, 668 in all. It is what `hifz` schedules.
- **pack**: the read-only databases, line images, ornaments and fonts that `tools/quran-data` builds.
- **line mask**: the image of one printed line without a colour; the theme gives it one.
- **place** of an ayah: its number among the 6,236. A recitation of another riwaya may count otherwise
  (`AyahNumbering`), and several riwayat share a count (`Riwaya`).
- **note**: in a recitation, a remark on a word, never a thing the reader wrote (those are `saved` or `annotations`).
- **slip**: one changed sound in a word (`Slip`), or a jump from a passage to its twin (`SimilarSlip`).
- **reciter**: «القارئ» in `listening` and `practice/Reciters.kt`, but the engine that hears the *reader* in
  `reader/Reciter.kt` and `practice/reciter.ts`.
- **spine, rails, tabletop**: the line two pages or panes meet at, the bars at the left and right edges of a wide or
  low window, and a screen bent over a table (`WindowShape.kt`).
- **Tilawa**: the engine that recognises a recitation on the device. **Quranpedia** and **Wahy**: where most
  tafsirs that can be downloaded come from.
