---
name: export-kotlin-to-web
description: Expose Kotlin domain logic from shared/core to the Next.js web app through the generated @mathani/core package. Use when the web app needs a function or type that exists (or should exist) in shared/core, instead of rewriting the logic in TypeScript.
---

# Export Kotlin to the web app

Domain logic (surahs, ayah keys, Arabic normalisation, search) is written once in `shared/core` and reaches the
web app as the generated package `@mathani/core`. Do not reimplement it in TypeScript.

## Steps

1. **Write the logic in common code**: `shared/core/src/commonMain/kotlin/`, package
   `com.haithamassoli.mathani.core` (the folder leaves the root package out). Add a test in `commonTest`. Android
   and iOS can call it from there.

2. **Expose it in the facade**, `shared/core/src/jsMain/kotlin/js/MathaniCore.kt`. Only `@JsExport` declarations
   reach JavaScript. Keep signatures to `Int`, `Double`, `Boolean`, `String`, arrays, nullable versions of these
   and other exported classes: convert `List` to arrays and enums to strings in the facade, not in common code.
   Give it a KDoc comment; it is copied into the `.d.mts` file.

   ```kotlin
   /** The juz that contains the ayah, or `null` when there is no such ayah. */
   @JsExport
   fun getJuzOf(surah: Int, ayah: Int): Int? = juzOf(surah, ayah)
   ```

3. **Rebuild the package** and read the generated declaration to see what TypeScript gets:

   ```sh
   pnpm --filter @mathani/core build
   # shared/core/build/dist/js/productionLibrary/mathani-core.d.mts
   ```

4. **Import it in one place only**: `apps/web/src/lib/quran.ts` is the only module that imports `@mathani/core`.
   Wrap or re-export there, and have the rest of the web app import from `@/lib/quran`.

5. **Verify**: `pnpm check:changed` (Kotlin tests, the Kotlin/JS tests through `pnpm test`, typecheck and knip,
   which flags an export nothing uses).

Nothing generated is committed. The full background is in the README section "The Kotlin to TypeScript package".
