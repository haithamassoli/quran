---
paths:
  - ".github/workflows/deploy-web.yml"
  - "apps/web/vercel.json"
  - "apps/web/next.config.ts"
---

# Deploying the website

## On Vercel

The site runs as the Vercel project `aywabayan`. Vercel cannot build it, because `@aywabayan/core` needs Gradle, a JDK
and the Android SDK. So `.github/workflows/deploy-web.yml` builds it on GitHub Actions and uploads the result
(`vercel deploy --prebuilt`), and Git deployments are off in `apps/web/vercel.json`. A push to `main` that touches the
site deploys production; a pull request from this repository gets a preview, where nobody can sign in
([accounts-server.md](accounts-server.md)).

The workflow needs the secret `VERCEL_TOKEN` and the variables `VERCEL_ORG_ID` and `VERCEL_PROJECT_ID`. The Vercel
project has `QURAN_ASSETS_URL`, `NEXT_PUBLIC_CONVEX_URL`, `NEXT_PUBLIC_CONVEX_SITE_URL` and
`NEXT_PUBLIC_VAPID_PUBLIC_KEY` in its environment.

### Where the pack is

A function has no pack mounted and a limit on its size, so the pack is split:

- **The two databases go into the functions** that read them (`outputFileTracingIncludes` in `next.config.ts`). The
  workflow takes them from the release named by `PACK_RELEASE`, writes the index of the tafsirs beside them and builds
  with `QURAN_PACK_BUNDLE=1`.
- **What every visit waits for is written at the build**: the catalog, the data of the 604 pages, their addresses, the
  painted frames of «السمة» and the texts that need the whole mushaf. None of it depends on a function having started.
- **The line images, ornaments and fonts are in the R2 bucket `aywabayan-pack`**, a folder for each release of the
  pack. `QURAN_ASSETS_URL` names that folder, and `next.config.ts` rewrites the addresses of `/api/mushaf` to it, so
  the pages and the offline copy keep addresses of the same origin.

### A new release of the pack

Upload its images with an R2 token limited to the bucket (an rclone remote `r2` of type `s3`, provider `Cloudflare`),
then name the folder in both environments:

```sh
rclone copy build/quran-pack/quran-data r2:aywabayan-pack/<release> \
  --include '/lines/**' --include '/ornaments/**' --include '/fonts/**' \
  --header-upload 'Cache-Control: public, max-age=86400, s-maxage=604800, stale-while-revalidate=3600'
vercel env add QURAN_ASSETS_URL --environment production --value <public URL>/<release> --no-sensitive --force
vercel env add QURAN_ASSETS_URL --environment preview --value <public URL>/<release> --no-sensitive --force
```

Then set `PACK_RELEASE` and `PACK_SHA256` in `deploy-web.yml`; it stops when they and `QURAN_ASSETS_URL` name
different releases. `ci.yml` has the same two, `android-release.yml` the address and checksum of the pack, and both
READMEs and [android-release.md](android-release.md) a link to it.

## On a server of your own

`pnpm build`, then `pnpm --filter @aywabayan/web start`, with the Node.js of `.node-version` (it needs `node:sqlite`).

- Mount the pack read-only, outside the public folder, and name it in `QURAN_PACK_DIR`: an absolute path to
  `quran-data` or to the folder that holds it. Write the index of the tafsirs once
  ([DEVELOPMENT.md](../../DEVELOPMENT.md#web)). Restart the process after a change of either.
- Serve it over HTTPS: the microphone, the wake lock and the offline copy need it.
- Without the pack the site says so and still has its index of the surahs. Keep the pack out of pull requests and out
  of the build, except for the Vercel build above.
