# Documentation

A page covers one subject and names in its `paths` the code it belongs to. `node tools/docs.mjs for <path>` lists the
pages of a file or a folder. What goes into a page, and what does not, is in
[AGENTS.md](../AGENTS.md#documentation).

To set up a machine and build the apps, read [DEVELOPMENT.md](../DEVELOPMENT.md).

## Features

What a feature is for, how to get to it, which rules must hold, where the platforms differ, and what to check after a
change.

| Reading | |
| --- | --- |
| [reader.md](features/reader.md) | The mushaf page: windows, bars, two pages, turning, the rails of the web |
| [getting-around.md](features/getting-around.md) | The first start, the last place, shortcuts, Siri and Spotlight, the shortest way to a page |
| [text-mushaf.md](features/text-mushaf.md) | The ayahs as text that wraps, and its size |
| [tajweed.md](features/tajweed.md) | The letters coloured by rule |
| [automatic-scroll.md](features/automatic-scroll.md) | The page that scrolls by itself or follows the reader's voice |
| [index-and-marks.md](features/index-and-marks.md) | The index, bookmarks, favorites, notes, the last places |
| [search.md](features/search.md) | Pages, ayahs, subjects and what the tafsirs say |
| [listening.md](features/listening.md) | A recitation in the mushaf and in its own mode |
| [radio.md](features/radio.md) | «الإذاعة»: stations, channels, the read tafsir and videos |
| [car.md](features/car.md) | A recitation in Android Auto and CarPlay |

| One ayah | |
| --- | --- |
| [ayah.md](features/ayah.md) | Its sheet, the study of a word, sharing |
| [tafsir.md](features/tafsir.md) | The tafsirs, their mode and the highlights in them |
| [similar-passages.md](features/similar-passages.md) | Ayahs that are easily confused |
| [links.md](features/links.md) | The addresses of places, on the web and in the apps |

| Memorizing and every day | |
| --- | --- |
| [memorization.md](features/memorization.md) | The mode that hides the words |
| [recitation.md](features/recitation.md) | «سمّع»: reciting to the microphone |
| [hifz.md](features/hifz.md) | «حفظي»: what is memorized and what to review today |
| [goal.md](features/goal.md) | «هدفي»: something to memorize, by a day or at an amount, and the ways out of being late |
| [wird.md](features/wird.md) | «وردي»: the daily reading |
| [progress.md](features/progress.md) | «تقدّمي»: what the two come to, the days of a year, what was finished |
| [reminders.md](features/reminders.md) | Prayer times, adhan, adhkar and reminders |
| [widgets.md](features/widgets.md) | Widgets and Live Activities |

| The app | |
| --- | --- |
| [settings.md](features/settings.md) | The settings, downloads and the backup |
| [themes.md](features/themes.md) | The backgrounds and «السمة» |
| [account.md](features/account.md) | Signing in, and what an account keeps |
| [web.md](features/web.md) | Only the site: offline, the pages around the reader, previews of links |
| [search-engines.md](features/search-engines.md) | What the site tells search engines and assistants: `/about`, the words beside the mushaf |

## Internals

Why something is as it is, and what spans several parts of the code.

| Page | |
| --- | --- |
| [architecture.md](internals/architecture.md) | The modules, the data pack, where code goes |
| [glossary.md](internals/glossary.md) | What the screens call a thing and what the code calls it |
| [rtl.md](internals/rtl.md) | Rules for every layout, text style and icon |
| [testing.md](internals/testing.md) | Which test to run, and which to write |
| [kotlin-to-web.md](internals/kotlin-to-web.md) | How `shared/core` reaches the web app |
| [sync.md](internals/sync.md) | How the devices of one account agree |
| [memorization.md](internals/memorization.md) | Why «حفظي» counts and plans as it does |
| [tafsir-search.md](internals/tafsir-search.md) | How the tafsirs are searched, and what the search never does |
| [books-and-reciters.md](internals/books-and-reciters.md) | Where the other tafsirs and the recitations come from |
| [reminder-audio.md](internals/reminder-audio.md) | The bundled sounds: their format, sources and licences |

## Operations

What is run by hand, and what to know before it.

| Page | |
| --- | --- |
| [ci.md](operations/ci.md) | What spans the workflows; dependency updates |
| [web-deployment.md](operations/web-deployment.md) | Publishing the site, and a new data pack |
| [android-release.md](operations/android-release.md) | Building, signing and publishing the Android app |
| [accounts-server.md](operations/accounts-server.md) | The Convex deployments, and an account to test with |
| [recitation-models.md](operations/recitation-models.md) | The speech models the installed apps download |
| [performance.md](operations/performance.md) | What a measurement can prove |

## Elsewhere

| File | |
| --- | --- |
| [privacy.md](privacy.md) | The privacy policy, in Arabic. The site shows it at `/privacy` |
| [store/README.md](store/README.md) | The texts and pictures of the App Store and Google Play |
| [tools/quran-data](../tools/quran-data/README.md) | The builder of the data pack: inputs, checks, layout |
| [tools/perf](../tools/perf/README.md) | The commands that measure |

## Code that many features share

No page can list every screen that such code reaches. Search for the name of what you changed, and look at:

- `designsystem/theme`, `packages/ui`: the backgrounds and colours of [themes.md](features/themes.md), on a sheet and
  on the page.
- `designsystem/components`: two of the screens that use the component.
- `shared/core`, `shared/data`: the feature with the same package name, on every platform that has it.
