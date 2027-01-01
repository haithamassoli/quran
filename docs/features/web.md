---
paths:
  - "apps/web/public/sw.js"
  - "apps/web/next.config.ts"
  - "apps/web/src/app/{app,privacy,offline,account,og}/**"
  - "apps/web/src/app/{error,global-error,not-found,manifest,page}.{ts,tsx}"
  - "apps/web/src/lib/{service-worker,metadata,policy}.ts"
  - "apps/web/src/components/{status-page,server-error,ipad-to-store,service-worker}.tsx"
  - "apps/web/src/components/{surah-index,surah-index-later,surah-article}.tsx"
  - "apps/web/src/reader/{offline,lasting,opening,outdated,next-deployment,boot,data,features,recover,pager,pages}.{ts,tsx}"
  - "apps/web/src/reader/share/{card,card-text,card-title}.ts"
---

# The web app alone

What only the site has: reading offline and installing it, the pages around the reader, the previews of its links, and
what it shows without a data pack. The reader itself is in [reader.md](reader.md), its addresses in
[links.md](links.md), and what it tells search engines in [search-engines.md](search-engines.md).

## Offline

There are two layers, and only a production build has either. The same service worker shows the
[reminders](reminders.md#on-the-web).

- **Every visitor** gets the service worker, which keeps one page: «لا يوجد اتصال بالإنترنت», shown at the address
  that failed. It has to work without its scripts.
- **«تنزيل المصحف للقراءة دون اتصال»** in the settings keeps the pages, the search and the reader's code. Then every
  address of a place opens offline. Downloading a recitation brings this download with it.
- The worker asks the network first for a page, and its cache only when that fails or is slow (below). It never keeps
  searches or anything the reader typed.
- A connection that is up may never answer, and the browser gives up on it after half a minute. The download opens after
  a few seconds of that silence, longer than a connection that is merely slow needs: the download may be of an older
  deployment, and brings its own code. A reload waits for the network, but Safari does not tell the worker of one.
- Offline, a reader who left the text mushaf or the tafsir mode open finds «المصحف». Tafsirs, word audio and tajweed
  fonts not seen yet need the network unless they were kept on their own.
- A download that loses its connection says so, and goes on by itself when it is back. After some minutes without one it
  stops, and a tap goes on where it was. A cancelled first one leaves nothing behind; a cancelled update leaves the
  older copy working.
- Two tabs may download at the same time: each skips what the other has kept, and a cancel in one leaves the files to the
  other.
- Removing it leaves the worker in place.
- When the reader needs something new to work offline, add it to the list in
  [offline.tsx](../../apps/web/src/reader/offline.tsx) and raise the version of the shell there. Without that, older
  downloads go on without it and nobody is told. The worker hands out only the paths it names (`sw.js`); anything else
  is taken from the cache by the code that needs it (`data.ts`).
- Safari's own cache does not answer a request that the worker sees and lets pass. An address whose answer a reader needs
  again on the next visit has to be named in `browserKeeps` of `sw.js`, or Safari loads it every time.
- The cache keeps its name, so that an older download still opens. Only a change of the pages' own format needs
  another name, in `sw.js`, `data.ts` and `boot.tsx` together.

## A slow network, for a reader who comes back

A return visit has all it needs on the device but the word of the network that the page has not changed. When that takes
longer than a moment, the worker opens the home page as the last visit left it, at the address asked for.

- **An older deployment is shown once at the most.** A new one comes several times a day, and takes the files of the one
  before it away. So every visit of the reader uses the copy up, shown or not, and has another kept once its page runs.
- **The copy is always of a deployment that has run in this browser**: the page says what code it has. What its
  first screen takes later is then here as well.
- **The changed code of a newer deployment comes ahead**, while the reader rests on a page and does not save data. The
  next visit then waits for its page alone.
- An ayah's link, an address with a query and a reload wait for the network. Safari does not tell the worker of a
  reload: there the second one is sure to be new.

## While something is on its way

The page answers before the code of its sheets and modes has come. What is tapped in the meantime shows a thin line at
the top of the window and opens by itself. Another choice drops it, and so does scrolling its page out of sight. If it
cannot come, a short message says so and the page stays in use.

A turn itself never waits. With «أفقية» a page that has not come stands blank with its number. The other views keep the
page they have, to read and press, and show the number of the one on its way over it.

A connection that drops while the page itself is loading leaves it without its code. A script in the HTML then waits
for the site to answer and loads the page again ([recover.tsx](../../apps/web/src/reader/recover.tsx)). It stops after
a few reloads or some minutes without success, and it never reloads a reader that has started, nor a page that is not
the reader. Where the browser blocks storage it cannot count its reloads, so it does nothing.

After a deployment a tab left open, or a page that the worker kept, cannot get what it had not opened before. The message
then has «تحديث», which loads the page again at the same place. A reader that has started is not reloaded without that
press: a note being written or a recitation would go with it.

«يوجد تحديث جديد للموقع» offers the same press once the new code is here. A page left open asks again when its reader
comes back after an hour. The offer comes once a day at the most, and never while the reader has something open, listens,
recites, scrolls automatically or downloads.

## Pages around the reader

- **`/app`** is the one link that is shared. The server sends an iPhone to the App Store and an Android device to
  Google Play. An iPad calls itself a Mac, so it goes on only once the page has loaded. Everyone else gets the page,
  the crawlers that make a chat's preview too, although they call themselves phones.
- **`/privacy`** is [privacy.md](../privacy.md) as it was at the build. It reads only headings, paragraphs, flat
  lists, bold and links. The apps, both stores and Google's sign-in screen link to it.
- **`/account/delete`** is for the stores and for a reader without the app. It leads to «الحساب والمزامنة»
  ([account.md](account.md)) and is a 404 in a build without accounts.
- **A page that is not there, or fails.** «افتح فهرس السور» on both leads to `/`, which is the reader. When the root
  layout itself fails, the error page brings its own theme and texts.

## Previews of links

- A link to a place has a title and a card of its own, at `/og` and the same path with `.jpg`. Ayahs that do not fit
  at a readable size are never cut: the card then names the place alone. Without a pack it is the site's card.
- The address in a preview has no query, because the pages are static. A tap on the card that Facebook or LinkedIn
  draws opens the ayah in the reader's own mode.

## Without a data pack

`/` shows «لا تتضمن هذه النسخة بيانات المصحف» above an index of the 114 surahs with a search of its own. A surah's
page shows its facts and the links to its neighbours. Fresh checkouts and CI run like this, so it has to keep working.

## Check

- Offline needs a production server on localhost or HTTPS. Download, disconnect, then reload, turn pages, search and
  open `/surah/2/255`. The same with a server that takes the request and never answers: the page opens after a moment.
- Disconnect for a few seconds in the middle of the download: it goes on without a tap.
- Offline without the download: the page is at the address asked for, and «أعد المحاولة» loads that one.
- A slow connection: tap a word, then a mode, in the first seconds.
- A slow connection with «أفقية»: swipe many times in a row. Every page shows or says its number, and the last one comes
  soon after you stop. The same with the left arrow held down, there and in every other mode.
- A slow connection on a second visit, with a deployment between the two: the page opens at once, and the visit after it
  has the new one.
- A first visit on a slow connection that drops for a moment before the page is there: it opens by itself.
- `/app` as an iPhone, an Android phone, an iPad, a computer and `facebookexternalhit`.
- Without a pack: the first surah has no link before it and the last none after it.
