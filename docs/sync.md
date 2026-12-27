# The account and the sync

A reader may sign in with Apple or Google, and their devices then keep the same bookmarks, stars, notes, highlights,
memorization, daily portions and place in the mushaf. Signing in is optional: without an account nothing leaves the
device, and the app works whole without a connection either way.

| Part | Where |
| --- | --- |
| What a row is, the comparison, the merges | `shared/core/src/commonMain/kotlin/sync` |
| The server: sign-in, exchange, deletion | `packages/backend/convex` |
| Android and iOS: the stores, the requests, when to sync | `shared/data/src/commonMain/kotlin/account` |
| The web's | `apps/web/src/account` |

## How a device keeps up

**The data stays where it was.** Each app reads and writes its own stores as before, and none of that code knows of the
account. For the sync the data is seen as rows: a key such as `star/2:255` and a small JSON value (`SyncDocs.kt`).

**Changes are found, not recorded.** Beside its data a device keeps a `SyncState`: for each row, the revision and the
fingerprint it last agreed on with the server. A row that differs was changed here, a row that is gone was deleted here.
No write can be forgotten, whichever screen, widget or import made it.

**The server never merges.** A change names the revision it began from. The server takes it only when the row is still at
that revision; otherwise it sends back the row as it is there, and the device merges the two (`SyncMerges.kt`) and sends
the result. The server does not read the values, so an older one cannot lose what a newer app writes.

1. In one transaction of the store: read the rows and the state, put the changes into the state as its `pending` push
   (`preparing`), and write the state.
2. Send it, with the last revision the device knows (`cursor`), to `sync:exchange`.
3. In one transaction again: read the rows anew, for the reader may have gone on; apply the answer (`received`); write
   what it changes; read the rows back and write the state (`settled`).
4. Again, while the answer says there is `more` or something here still waits.

A push goes by an id and is sent again exactly as it was until it is answered. The server remembers the last one of each
device (`receipts`) and answers the same, so minutes of reading are never counted twice when an answer is lost, however
long the device was away and whatever the others sent meanwhile. On the phones a device is an install (`Sessions.install`,
kept out of the system's backup): one set up from another's backup finds a state that is not its own and meets the account
anew.

The answer names the data it is of (`epoch`). Once an account's data was deleted, revisions begin anew, and a device that
still names the old one is told to `restart`: it forgets its state and meets the account again.

One space over its limit does not stop the others: the server takes nothing of that push and says why (`limit`), and the
device drops the push, goes on, and ends the sync as failed. A push holds 200 rows and 524,288 characters at most, and a row
longer than half of that goes alone, after the rest: a note the server refuses for its length keeps nothing else back.

Data and state must change together or not at all. That is why there are three **spaces**, each within one store:

| Space | What | Phones | Web |
| --- | --- | --- | --- |
| `library` | bookmarks, stars, notes | Room | localStorage |
| `passages` | highlights and notes on tafsirs | Room | IndexedDB |
| `record` | memorization, daily portions, practice, place | the settings file | localStorage |

## What two changes to one row leave

Nothing a reader wrote or did is lost, and of two choices that cannot both stand, the later one does.

- What was written survives what was deleted on another device: a reader can delete again, and cannot write again.
- Two texts of one note are joined, one after the other.
- A day read on two devices is the sum of what each added. **On the first meeting** of a device and an account
  (`SyncState.met` is false) it is the larger of the two: both may come from one backup file. The meeting ends when neither
  side has anything left to send, not with the first answer: two devices may be sending one backup at the same time.
- A page read on both is one page, and so is one marked by hand on one and read in the app on the other.
- Every install begins with the same four bookmarks, and a backup may have carried others, so a bookmark's id comes from
  its colour and name (`bookmarkIds`). Placed on two devices before they met, the second place becomes a bookmark of its
  own.
- The later place in the mushaf counts. Opening the app is not reading: neither the page it opens on nor, in a new
  install, the first page becomes a place until the reader turns to another.
- A record this version cannot read is set aside, and the `SyncState` of its space is forgotten with it. The device then
  meets the account as a new one does. Keeping the state would delete the record from the account. **Every write that takes
  the place of such a record does this**, signed in or not: the sync may come to it only months later.

## When a phone syncs

Seconds after a change to `library` or `passages`, minutes after one to `record`, which changes with every page and half
minute; when the app opens, if the last sync is over a minute old, something is still to be sent, or the data was half
erased when the app was ended; when it goes to the back with something still to send; and at «المزامنة الآن». One that
failed is tried again while the app is in front: every minute without a connection, and ever more rarely, up to half an
hour, when the server or a store refused.

«الخروج وحذفها من هذا الجهاز» erases only what the account has: each store looks again in the transaction that erases it.
What no store of the sync has goes too: the copy an import can be undone with, the history of reading, and the records set
aside. Of the daily portions one thing stays, what the iOS widget counted and the record already took in: the widget goes on
from its own totals, which would otherwise count once more after the next sign-in.

## What differs on the web

- `localStorage` has no transaction. A step of `library` or `record` is one synchronous block, which nothing else in the
  tab can come between, and only one tab syncs at a time (`navigator.locks`). A write the browser refuses for lack of
  room takes back the others of its step.
- The session token is in `localStorage` and goes as a Bearer token: the server is on another site, whose cookies browsers
  refuse. Only the tab that began a sign-in takes the token it comes back with, or a link could put a reader into someone
  else's account.
- Nothing runs while the page is closed. It syncs when it opens, comes back into view or online, some seconds after a mark
  or a note, some minutes after what is read or memorized, and as it is hidden with something still to send.
- The place in the mushaf is written for the next visit: the open page does not turn by itself.
- A highlight on a book the web does not have, and a bookmark's place there, stay in the account and do not show.

## Adding something to what is synced

Raise `SYNC_VERSION` with every field or kind of row. The server remembers the newest version that wrote to an account
and refuses an older app, which then asks its reader to update; it would otherwise write rows back without the new field.
A **tafsir** added to the apps needs it as well: an older web app shows a bookmark on a book it does not know without its
place, and renaming it there would send it back so.

Not synced: the look, the downloads, the location, permissions, reminders, the history of reading, and the options of an
exercise. They belong to a device.

## Requests

All go to the deployment named in the build; without one, the apps show no account at all.

| Request | For |
| --- | --- |
| `POST {site}/api/auth/sign-in/social` | An identity token from the system (`idToken`), or the address of the provider's page |
| `POST {site}/api/auth/cross-domain/one-time-token/verify` | The web, back from that page with `?ott=` |
| `GET {site}/phone/return`, `POST {site}/phone/session` | A phone, back from it (`phone.ts` says why it differs) |
| `GET {site}/api/auth/convex/token` | An hour's JWT for the session token |
| `POST {cloud}/api/mutation`, path `sync:exchange` | The sync, all spaces at once |
| `POST {site}/api/auth/link-social` | A second provider, with a token from the system. Without one it is refused (`join.ts`) |
| `POST {site}/api/auth/join-account` | A second provider by its page: a sign-in like any other, whose session is then brought here |
| `GET {site}/api/auth/list-accounts` | The providers of the account |
| `POST {site}/phone/apple-code` | An iPhone's code from Apple, kept to revoke Apple's access with the account |
| `POST {site}/api/auth/sign-out`, `/delete-user` | Leaving |

`sync:exchange` answers with JSON as text, or fails with `errorData`: `signed-out` or `outdated` (the app has to be
updated).

Better Auth's own way to add a provider in a browser gives an address that adds whoever signs in at the end of it. Someone
could send theirs to a reader, whose notes would go to them from then on. So the app signs in with the second provider as
anyone does, and the server joins the two accounts only for who has the sessions of both, and only when the second has no
data; otherwise it answers 409 and leaves both as they are. The app joins only for the account that asked, which may no
longer be the one signed in to when the browser comes back.

## The server

`pnpm --filter @aywabayan/backend test` runs the real functions over a database in memory. The apps are tested against
doubles of the server (`AccountServerDouble.kt`, `fake-server.ts`, `SyncEngineTest.kt`): a rule changed in `sync.ts` has to
change in the three of them.

**The development deployment holds readers' data**: the site and the store builds use it until there is a production one.
Never clear its tables or a reader's rows to get past an error, and push only what still serves the released apps: a
function or a field they use stays. Try other changes on a deployment of your own.

`packages/backend/.env.local` (git-ignored; `npx convex dev` writes it) names the deployment. Its variables:

| Variable | |
| --- | --- |
| `SITE_URL` | The web app's origin, and by commas any other it may be opened on, such as `http://localhost:3000` |
| `BETTER_AUTH_SECRET` | 32 random bytes |
| `GOOGLE_CLIENT_IDS`, `GOOGLE_CLIENT_SECRET` | The web client first, then Android's and iOS's |
| `APPLE_SERVICE_ID`, `APPLE_CLIENT_SECRET`, `APPLE_BUNDLE_IDS` | The Services ID, its secret, the apps' bundle ids |
| `APPLE_BUNDLE_SECRETS` | `bundle=secret`, by commas: to revoke Apple's access when an iPhone's account is deleted |
| `SIGN_IN_TEST` | `1` on a development deployment only: lets `testing:session` make a session |

Apple's secrets last six months at most: `scripts/apple-client-secret.mjs` makes the next ones.

To try the sync without a Google or Apple account, make a session for an invented reader:
`npx convex run testing:session '{"name":"someone"}'`. `testing:oneTimeToken` turns it into the token a provider's page would
return with (`?ott=`), for the way back into an app.

On an iOS simulator the Keychain needs a signed app: a build with `CODE_SIGNING_ALLOWED=NO` cannot keep a session, and every
sign-in ends in an error. Build with `CODE_SIGN_IDENTITY=-` instead.
