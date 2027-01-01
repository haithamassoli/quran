import { createHash } from "node:crypto";
import { readFileSync } from "node:fs";
import { createRequire } from "node:module";
import { MODEL_REGISTRY, REFERENCE } from "@tilawa/core";
import { env } from "onnxruntime-web/all";
import { expect, test } from "vitest";
import { runtime } from "./speech-files";

/**
 * What a first recitation downloads from our own copy (`tilawaAssetBase`). A new version of either package can ask
 * for other files, and then nobody without the models can recite. When this fails, upload them first
 * (docs/operations/recitation-models.md).
 */
test("asks for the files that were uploaded", () => {
  const lite = MODEL_REGISTRY.tiers.find(({ tier }) => tier === "lite");
  const { verifier } = MODEL_REGISTRY;
  expect([
    `${lite?.base}${lite?.manifest.file} ${lite?.sha256}`,
    `${verifier?.base}${verifier?.file} ${verifier?.sha256}`,
    `${REFERENCE?.path} ${REFERENCE?.sha256}`,
    `runtime/ort/${env.versions.web}/`,
  ]).toEqual([
    "models/tilawa-v3-lite-c16-l256-int8/1/model.onnx 532f6195f75e4801ce4f99797de891debc5dc6bde27d9cfc4d9a8ab87409533a",
    "models/tilawa-v5-word-microscope-int8/1/model.onnx 419d9d508b8898e015043e64611961d63cbcee956f963f965b62f63827058013",
    "reference/ref-v3.json 9e9cdfa8e6cf394306b0980d9a0db33040aa187fbb1ad2c797271eaf555ed077",
    "runtime/ort/1.30.0/",
  ]);
});

// The copy that Safari keeps is checked against these, and a wrong one would be downloaded on every visit again.
test("knows the runtime that is installed", () => {
  const name = "ort-wasm-simd-threaded.jsep.wasm";
  const file = readFileSync(createRequire(import.meta.url).resolve(`onnxruntime-web/${name}`));
  expect(runtime).toEqual({
    path: `runtime/ort/${env.versions.web}/${name}`,
    bytes: file.length,
    sha256: createHash("sha256").update(file).digest("hex"),
  });
});
