---
paths:
  - "packages/backend/**"
  - "apps/web/.env.example"
---

# The server of the accounts

`packages/backend` is a Convex deployment: sign-in with Apple and Google (Better Auth), the exchange of the sync, and
the [pushes of the site’s reminders](#the-reminders-of-the-site), which need no account.
The rules of the sync are in [sync.md](../internals/sync.md).

## The deployment holds readers' data

The site and the store builds use the *development* deployment until there is a production one. So:

- `npx convex dev` pushes to the deployment that `packages/backend/.env.local` names (git-ignored; the command writes
  it). Run it only when that was asked for.
- Never clear its tables or a reader's rows to get past an error.
- Released apps keep calling it: a function or a field they use has to stay.
- Try other changes on a deployment of your own.

`pnpm --filter @aywabayan/backend test` needs no deployment: it runs the real functions over a database in memory.

## Which builds have accounts

A build without the address of a server shows no account and makes no request for one. The web reads
`NEXT_PUBLIC_CONVEX_URL` and `NEXT_PUBLIC_CONVEX_SITE_URL` at build time; in development they go into
`apps/web/.env.local` (`.env.example` shows them), with port 3000, because a sign-in only comes back to the `SITE_URL`
of the deployment. For the same reason nobody can sign in on a preview of the site. Android has the address in
`res/values/account.xml`, iOS in `Config.xcconfig`.

## Variables of the deployment

| Variable | |
| --- | --- |
| `SITE_URL` | The web app's origin, and by commas any other it may be opened on, such as `http://localhost:3000` |
| `BETTER_AUTH_SECRET` | 32 random bytes |
| `GOOGLE_CLIENT_IDS`, `GOOGLE_CLIENT_SECRET` | The web client first, then Android's and iOS's |
| `APPLE_SERVICE_ID`, `APPLE_CLIENT_SECRET`, `APPLE_BUNDLE_IDS` | The Services ID, its secret, the apps' bundle ids |
| `APPLE_BUNDLE_SECRETS` | `bundle=secret`, by commas: to revoke Apple's access when an iPhone's account is deleted |
| `SIGN_IN_TEST` | `1` lets `testing:session` make a session. Only on a deployment of your own, never where readers are |
| `VAPID_PUBLIC_KEY`, `VAPID_PRIVATE_KEY` | The pair that signs the pushes of the site |

**Apple's secrets last six months at most.** `packages/backend/scripts/apple-client-secret.mjs` makes the next ones;
its first lines have the command. Once one has expired, nobody can sign in with Apple on the web.

## The reminders of the site

The table `browsers` has the address of each browser with reminders and the times to wake it at, up to 40 days ahead,
and nothing about whom or what they are for ([reminders.md](../features/reminders.md#on-the-web)). A reminder costs two
function calls.

They need one pair of keys. Make it once: with another pair every reader has to open the site before their next reminder
comes. From `packages/backend`, on the deployment the site uses:

```sh
npx convex deploy                         # or `npx convex dev --once` for a development deployment
node scripts/vapid-keys.mjs > .env.vapid
npx convex env set VAPID_PUBLIC_KEY "$(sed -n 's/^VAPID_PUBLIC_KEY=//p' .env.vapid)"
npx convex env set VAPID_PRIVATE_KEY "$(sed -n 's/^VAPID_PRIVATE_KEY=//p' .env.vapid)"
rm .env.vapid                             # the deployment keeps both
```

Then give the site the public one as `NEXT_PUBLIC_VAPID_PUBLIC_KEY` ([web-deployment.md](web-deployment.md)) and deploy
it. Until then the site has no section for them. Taking the variable away hides the section again, and the plans that
readers have end by themselves.

## Trying the sync without a Google or Apple account

- On a deployment of your own with `SIGN_IN_TEST`, `npx convex run testing:session '{"name":"someone"}'` makes a
  session for an invented reader, and `testing:oneTimeToken` turns it into the token a provider's page would return
  with (`?ott=`).
- On an iOS simulator the Keychain needs a signed app: with `CODE_SIGNING_ALLOWED=NO` every sign-in ends in an error.
  Build with `CODE_SIGN_IDENTITY=-` instead.
