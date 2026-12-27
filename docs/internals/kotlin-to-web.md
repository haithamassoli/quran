---
paths:
  - "shared/core/src/jsMain/**"
  - "shared/core/package.json"
  - "apps/web/src/lib/quran.ts"
  - "apps/web/src/lib/quran/**"
---

# Kotlin for the web

The web app runs the rules of `shared/core` as the pnpm package `@aywabayan/core`: ES modules and TypeScript
declarations that Gradle compiles into `shared/core/build` and nobody commits. The steps to export a function are in
the skill [export-kotlin-to-web](../../.agents/skills/export-kotlin-to-web/SKILL.md); this page says why it is set up
so.

- **A facade, not the whole API.** JavaScript sees only what `shared/core/src/jsMain/kotlin/js` marks with
  `@JsExport`. The facade turns Kotlin types into plain ones (arrays for `List`, strings for enums), so common code
  never bends to what JavaScript can hold.
- **An entry written by hand.** `shared/core/src/jsMain/entry` re-exports a fixed list of names from the compiled
  module. A name missing there does not reach the web app, and the compiler does not say so.
- **One door in the web app.** Only `apps/web/src/lib/quran.ts` and the files of `apps/web/src/lib/quran/` import the
  package. Everything else imports from `@/lib/quran`.
- **Turborepo builds it first.** `apps/web` depends on the package, and its `build` script runs Gradle. A web build
  without a JDK and an Android SDK cannot work.

## Keep what a page downloads small

Every Kotlin file becomes a JavaScript module (`kotlin.js.ir.output.granularity` in `gradle.properties`). A feature
gets the whole file it uses, with all that the file imports, so where a function stands decides what readers download:

- What two features share has a Kotlin file of its own, in common code as in the facade. In the file of one of them it
  brings that feature's code to the other.
- `quran.ts` only re-exports. Code around an exported function goes into the file of its topic in `quran/`.
- A dynamic `import()` names that file. `import("@/lib/quran")` can bring the whole core.

`apps/web/src/first-load.test.ts` checks the last two. It fails, too, when a module that every visit waits for starts
to import a library.
