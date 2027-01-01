---
paths:
  - "shared/ui/src/{commonMain,androidMain,iosMain}/kotlin/account/*.kt"
  - "shared/data/src/{commonMain,androidMain,iosMain}/kotlin/account/*.kt"
  - "apps/android/src/main/kotlin/com/haithamassoli/aywabayan/account/*.kt"
  - "apps/web/src/account/*"
  - "apps/web/src/app/account/**/*.tsx"
---

# The account

A reader may sign in with Apple or Google, and their devices then keep the same marks, notes, highlights, memorization,
daily portions, place in the mushaf and favourite voices. It is optional: without it the app is whole and sends none of
this anywhere. How the devices agree is in [sync.md](../internals/sync.md); this page is what the reader sees.

«الحساب والمزامنة» is the first section of the settings; on the web `/?account=open` leads there too. A build that
names no server has no trace of it and makes no request for it.

## Signing in

- Android offers Google first and iOS Apple, each with the system's own sheet. The other provider, and a device whose
  sheet cannot open, go through the browser. Android may have ended the app meanwhile; the sign-in still completes.
- The web goes to the provider's page. Only the tab that began the sign-in can finish it.
- The first sync joins what is on the device with what is in the account and deletes from neither. The reader can go
  on reading, or sign out before it has ended; the end is announced once.
- «طرق الدخول» adds the other provider to the account. One that already leads to another account with data is refused,
  and both accounts stay as they are.

## Data of another account

When a different account signs in on a device that holds data of an earlier one, **nothing is sent until the reader
has chosen**: to add it to this account, to erase it here and use the account's, or not to sign in. The phones do not
let the question be dismissed; on the web closing it means not signing in.

## While signed in

- Marks, notes and highlights leave within seconds; reading, memorization and favourite voices within minutes or on
  leaving the app. The app asks for changes when it opens. «المزامنة الآن» does both at once.
- Settings, downloads, the location and the reading history stay on the device.
- Without a connection everything works and is sent later. That and a failure show in the section only, never over the
  page, and are tried again by themselves.
- When the session has ended, the data stays and the sync stops until the reader signs in again. The account cannot be
  deleted in that state.
- When a newer version of the app has written to the account, an older one stops and asks for an update (the web for a
  reload). It changes nothing until then.
- Importing a [backup](settings.md) replaces the data on every device of the account, and says so first.

## Signing out

- By default the data stays on the device and still counts as that account's: the same reader comes back without a
  question, another one gets the question above.
- «الخروج وحذفها من هذا الجهاز» also erases the reading history and the copy that undoes an import. The settings,
  the downloads and the stars of the radio stay.
- **What is not in the account yet is not erased unasked.** The phones refuse and stay signed in. The web warns, and a
  second press erases it all the same.

## Deleting the account

- It deletes the account and what the server has, and needs a connection. What is on the devices stays there.
- On the device that deleted it, that data then belongs to no account: the next one to sign in takes it over **without
  the question**. On the others it still counts as the deleted account's, and the question comes.
- The page `/account/delete` is in [web.md](web.md).

## Check

A session without Apple or Google, and what a simulator needs to keep one, are in
[accounts-server.md](../operations/accounts-server.md).

- Sign in with marks on both sides: all of them are there afterwards, on both devices.
- Sign out and keep the data, then sign in as another reader: try each of the three answers.
- Sign out and erase without a connection, just after a change: the phone refuses, the web warns.
- Erase with two tabs of the web app open: neither shows the old data.
- Reinstall the app on an iPhone: it is signed out, although the Keychain outlives the app.
- Cancel a sign-in half way, with each provider: the buttons work again. The phones say nothing, the web
  «لم يكتمل تسجيل الدخول» when the provider sends the reader back.
- A build without a server: no section, no result for it in the search of the settings.
