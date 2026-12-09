# Realm export

`build_data.py` takes the page geometry of the Ayah app (1441 AH edition: highlight rects, ayah markers, surah
header frames, topic sections, header and footer titles) from a JSON export of the app's `quran.realm`. Python
cannot read Realm files, so this small Node script makes the export.

The output is the `--realm-dump` input of the builder (`ayah_realm_dump.json`, about 2.8 MB). Its shape:
`verses[]` (`s`, `a`, `section`, and per edition `p…` page, `m…` marker, `h…` highlight rects, with 0-based
lines), `sections[]`, `chapterHeaders{"1441","1405"}`, `pages[]`, `chapters[]`, `quarters[]` and `parts[]`.

## Regenerate

Needs Node.js 18 or newer. `realm` is pinned to 12.14.2, the version that reads this file format (v23).

```sh
cd tools/quran-data/realm
npm install --ignore-scripts                                       # skips realm's analytics postinstall
(cd node_modules/realm && npx prebuild-install --runtime napi)     # fetches the native binding

mkdir -p work
unzip -p /path/to/ayahapp-re/00-original/apk/base.apk assets/realm/quran.realm > work/quran.realm
node dump.cjs work/quran.realm work/ayah_realm_dump.json
```

Never point Realm at the original file inside an extracted APK or research folder: opening a Realm file
upgrades it in place. `dump.cjs` copies its input to a temporary directory and opens only the copy, so the
input stays byte-identical, but keep working on an extracted copy anyway.

`work/` holds proprietary data: it is git-ignored, like `node_modules/`. Never commit either.
