---
paths:
  - "shared/core/src/commonMain/kotlin/practice/TilawaAssets.kt"
  - "shared/data/src/commonMain/kotlin/recitation/TilawaModel.kt"
  - "shared/ui/src/androidHostTest/kotlin/reader/TilawaSdkTest.kt"
  - "apps/web/src/reader/practice/{speech-files,tilawa-assets.test}.ts"
  - "gradle/libs.versions.toml"
  - "pnpm-workspace.yaml"
  - "apps/ios/iosApp.xcodeproj/project.xcworkspace/xcshareddata/swiftpm/Package.resolved"
---

# The models of the recitation

All three apps download Tilawa's models and its reference, and the web ONNX Runtime too, from our own copy at
`TILAWA_ASSET_BASE` in `shared/core`. That is a folder of the R2 bucket `aywabayan-models`, behind
`models.assoli.site`. The bucket lets every origin read it (CORS), which the web app needs, and answers a request for
the rest of a model with that rest, its length and its `Last-Modified`: without them the web downloads the model from
the start after every cut.

**Never change or delete a file there.** Installed apps keep asking for these addresses. A new version of a file gets
a new path, and a new generation of models a new folder and a new `TILAWA_ASSET_BASE`.

## Raising the version of Tilawa or of ONNX Runtime

Upload what the new version asks for *before* you raise it. Tilawa has its version in three places: `@tilawa/core` in
`pnpm-workspace.yaml`, `tilawa` in the Gradle catalog, and the Swift package in the Xcode project. Keep
`onnxruntime-web` at the version that Tilawa's WASM was built with.

1. `apps/web/src/reader/practice/tilawa-assets.test.ts` lists what the web asks for, the models, the reference and the
   folder of the runtime, and fails when that changes. `speech-files.ts` beside it has the size and the hash of each
   file, and the web uses a model or a reference only when both are right. The test knows nothing of the phones.
   `TilawaSdkTest` fails when the phones' SDK names another model than `TILAWA_MODEL`, which the phones download
   themselves, or keeps its files elsewhere: correct that too, or they download the model twice.
2. Take the models from Tilawa's [releases](https://github.com/yazinsai/tilawa/releases), the reference from `assets/`
   of `@tilawa/core` and the runtime from `dist/` of `onnxruntime-web`. Keep the licence files beside them.
3. Upload each file. `.mjs` files need the type `text/javascript`, `.wasm` files `application/wasm`:

   ```sh
   npx wrangler r2 object put aywabayan-models/<folder>/<path> --remote --file <file> \
     --content-type <type> --cache-control 'public, max-age=31536000, immutable'
   ```

4. Start a recitation in a browser that has no models yet and look at its requests, with «مستوى التحقّق» above «سهل»:
   lower, the web asks for no word verifier, which the notes on the pronunciation need. Without the word verifier the web
   SDK goes on, and says nothing. Do the same in a new install on each platform whose version changed.
