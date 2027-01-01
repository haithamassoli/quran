---
paths:
  - "shared/core/src/*/kotlin/sync/**"
  - "shared/core/src/jsMain/kotlin/js/Sync.kt"
  - "shared/data/src/*/kotlin/account/**"
  - "shared/data/src/commonMain/kotlin/db/{SyncDao,Migrations}.kt"
  - "apps/web/src/account/**"
  - "packages/backend/convex/*.ts"
---

# The sync

How the devices of one account keep the same data. What the reader sees of it is in
[account.md](../features/account.md), the server's deployments in
[accounts-server.md](../operations/accounts-server.md).

| Part | Where |
| --- | --- |
| What a row is, the comparison, the merges | `shared/core/src/commonMain/kotlin/sync` |
| The server: sign-in, exchange, deletion | `packages/backend/convex` |
| Android and iOS: the stores, the requests, when to sync | `shared/data/src/commonMain/kotlin/account` |
| The web's | `apps/web/src/account` |

## How a device keeps up

**The data stays where it was.** Each app reads and writes its own stores, and none of that code knows of the account.
For the sync the data is seen as rows: a key such as `star/2:255` and a small JSON value (`SyncDocs.kt`).

**Changes are found, not recorded.** Beside its data a device keeps a `SyncState`: for each row, the revision and the
fingerprint it last agreed on with the server. A row that differs was changed here, a row that is gone was deleted
here. So no write can be forgotten, whichever screen, widget or import made it.

**The server never merges and never reads a value.** A change names the revision it began from. If the row has moved
on, the server sends it back as it is there, and the device merges the two (`SyncMerges.kt`) and sends the result. An
older server therefore cannot lose what a newer app writes.

1. In one transaction of the store: read the rows and the state, put the changes into the state as its `pending` push
   (`preparing`), and write the state.
2. Send it, with the last revision the device knows (`cursor`), to `sync:exchange`.
3. In one transaction again: read the rows anew, for the reader may have gone on; apply the answer (`received`); write
   what it changes; read the rows back and write the state (`settled`).
4. Again, while the answer says there is `more` or something here still waits.

**A push is sent again exactly as it was until it is answered.** The server remembers the last one of each device
(`receipts`) and takes it only once: when it comes again, the answer names what was accepted the first time and gives
the refused rows as they are now. So minutes of reading are never counted twice when an answer is lost. On the phones
a device is an install (`Sessions.install`, kept out of the system's backup): a phone set up from another's backup
finds a state that is not its own, and meets the account anew.

**A request of the sync ends when the line is silent, not after a fixed time.** An answer has up to about a megabyte and
is never gone on with where it was cut: with a fixed time a slow line would begin the same one again for ever. The web
and the phones each have the limits (`reachSlowly`, `takesItsTime`), and every other request keeps a fixed one. So a sync
can take many minutes, and nothing a reader waits for may wait for its end: signing out and deleting the account
give its request up, and erasing before all is sent is refused after a while.

**The answer names the data it is of** (`epoch`). After an account's data was deleted, revisions begin anew, and a
device that names the old epoch is told to `restart`: it forgets its state and meets the account again.

**One refusal stops nothing else.** A push over a limit is dropped with the reason, the other spaces go on, and the
sync ends as failed. A very long row goes alone, after the rest.

## Three spaces

Data and state must change together or not at all, so there are three spaces, each within one store:

| Space | What | Phones | Web |
| --- | --- | --- | --- |
| `library` | bookmarks, stars, notes | Room | localStorage |
| `passages` | highlights and notes on tafsirs | Room | IndexedDB |
| `record` | memorization, daily portions, practice, place, starred voices | the settings file | localStorage |

`localStorage` has no transaction. There a step is one synchronous block, which nothing else in the tab can come
between, and only one tab syncs at a time (`navigator.locks`).

**On the web a tab does not read a space again that is as it was** (`agreed.ts`), for most syncs find nothing. It keeps
the texts step 1 found nothing in; while they are the same to the letter, step 1 is skipped, and step 3 too when the
answer is empty. Each visit begins with reading all of it. What a space reads has to come through the `get` it is given:
a change that was read past it would wait for the next visit.

**A tab that is closed sends what waits, and nobody reads the answer** (`sendLast`; not in a large account). The push
stays in the state as one whose answer was lost: without that, a day read further would count twice. Its device has a
name of its own, or a late arrival would replace a newer push in `receipts`.

## What two changes to one row leave

Nothing a reader wrote or did is lost, and of two choices that cannot both stand, the later one does.

- What was written survives what was deleted on another device: a reader can delete again, and cannot write again.
- Two texts of one note are joined, one after the other.
- A day read on two devices is the sum of what each added. **On the first meeting** of a device and an account
  (`SyncState.met` is false) it is the larger of the two: both may come from one backup file. The meeting ends when
  neither side has anything left to send, not with the first answer.
- A page read on both is one page, and so is one marked by hand on one and read in the app on the other.
- Every install begins with the same four bookmarks, so a bookmark's id comes from its colour and name
  (`bookmarkIds`). Placed on two devices before they met, the second place becomes a bookmark of its own.
- What is to be memorized and the lines a day are one choice, taken from one device: a target without lines would never
  be reached. The lesson of the day is then worked out from the plan that stays, by a rule that gives the same on every
  device: a row that is changed as it comes in is not sent back.
- The later place in the mushaf counts. Opening the app is not reading: the page it opens on is no place until the
  reader turns to another.
- **A record this version cannot read** is set aside, and the `SyncState` of its space is forgotten with it, so the
  device meets the account as a new one does. Keeping the state would delete the record from the account. Every write
  that takes the place of such a record has to do this, signed in or not: the sync may come to it only months later.

## Adding something to what is synced

- Raise `SYNC_VERSION` with every field or kind of row. The server remembers the newest version that wrote to an
  account and refuses an older app, which then asks its reader to update; it would otherwise write rows back without
  the new field.
- A **tafsir** added to the apps needs it as well: an older web app shows a bookmark on a book it does not know
  without its place, and renaming it there would send it back so.
- Not synced: the look, the downloads, the location, permissions, reminders, the history of reading, and the options
  of an exercise. They belong to a device.

## Traps

- **Signing out with «الخروج وحذفها من هذا الجهاز»** looks again, in the transaction that erases a store, whether the
  account has all of it. What the iOS widget counted and the record already took in stays: the widget goes on from its
  own totals, which would otherwise count once more after the next sign-in.
- **On the web the session token is a Bearer token in `localStorage`**: the server is on another site, whose cookies
  browsers refuse. Only the tab that began a sign-in takes the token it comes back with, or a link could put a reader
  into someone else's account.
- **A second provider never comes in through the address Better Auth gives for it**, which adds whoever signs in at
  the end of it. `join.ts` says how it is done instead. `/link-social` is left for the token of a phone's own sheet.
  `phone.ts` says why a phone comes back from the browser with a code and not with the token.
- **A rule changed in `sync.ts` changes in four places**: the server and its three doubles in the tests
  (`AccountServerDouble.kt`, `fake-server.ts`, `SyncEngineTest.kt`).
