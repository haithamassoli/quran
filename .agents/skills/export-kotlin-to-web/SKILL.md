---
name: export-kotlin-to-web
description: Expose Kotlin domain logic from shared/core to the Next.js web app through the generated @aywabayan/core package. Use when the web app needs a function or type that exists (or should exist) in shared/core, instead of rewriting the logic in TypeScript.
---

# Export Kotlin to the web app

Domain logic (surahs, ayah keys, Arabic normalisation, search) is written once in `shared/core` and reaches the
web app as the generated package `@aywabayan/core`. Do not reimplement it in TypeScript.

## Steps

1. **Write the logic in common code**: `shared/core/src/commonMain/kotlin/`, package
   `com.haithamassoli.aywabayan.core` (the folder leaves the root package out). Add a test in `commonTest`. Android
   and iOS can call it from there.

2. **Expose it in the facade**, `shared/core/src/jsMain/kotlin/js`, in the file of its topic (`Wird.kt`, `Practice.kt`,
   `Share.kt` …) or a new one. Each Kotlin file is a JavaScript module, and a page that uses one function of it
   downloads the whole file with all that it imports, so do not add to a file what needs other code than the rest of
   it. Only `@JsExport` declarations reach JavaScript. Keep signatures to `Int`, `Double`, `Boolean`, `String`, arrays,
   nullable versions of these and other exported classes: convert `List` to arrays and enums to strings in the facade,
   not in common code. Give it a KDoc comment; it is copied into the `.d.mts` file.

   ```kotlin
   /** The juz that contains the ayah, or `null` when there is no such ayah. */
   @JsExport
   fun getJuzOf(surah: Int, ayah: Int): Int? = juzOf(surah, ayah)
   ```

3. **Add the name to the package entry.** `@aywabayan/core` resolves to the hand-written files
   `shared/core/src/jsMain/entry/aywabayan-core.mjs` and `aywabayan-core.d.mts`, which re-export a fixed list of names
   from the compiled module `aywabayan-core-kotlin.mjs`. Add the new name to the `export { ... }` list of both
   files; without it the web app cannot import it. A top-level `const` comes out as a `{ get() }` object and is
   unwrapped there too (see `TOTAL_SURAHS`).

4. **Rebuild the package** and read the generated declaration to see what TypeScript gets:

   ```sh
   pnpm --filter @aywabayan/core build
   # shared/core/build/dist/js/productionLibrary/aywabayan-core-kotlin.d.mts
   ```

5. **Import it in one place only**: `apps/web/src/lib/quran.ts` and the files of `apps/web/src/lib/quran/`. Add a plain
   re-export to `quran.ts`; put a function that wraps one into the file of its topic in `quran/`, never into
   `quran.ts`. The rest of the web app imports from `@/lib/quran`, except a dynamic `import()`, which names the topic's
   file. Biome's `noRestrictedImports` rejects the package anywhere else, and `src/first-load.test.ts` the rest.

6. **Verify**: `pnpm check:changed` (Kotlin tests, the Kotlin/JS tests through `pnpm test`, typecheck and knip,
   which flags an export nothing uses).

Nothing generated is committed. Why it is set up this way is in
[docs/internals/kotlin-to-web.md](../../../docs/internals/kotlin-to-web.md).
