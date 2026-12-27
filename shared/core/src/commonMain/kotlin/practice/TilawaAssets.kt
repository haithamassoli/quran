package com.haithamassoli.aywabayan.core.practice

/**
 * Where the three apps download what Tilawa needs to follow a recitation: the two models, the reference, and for the
 * web ONNX Runtime. It is our own copy, on Cloudflare R2: tilawa.dev, the address the SDK has built in, no longer
 * serves the v3 models. The SDK checks the size and hash of every file, and names its cache by the model, so a
 * reader who already has the files downloads nothing for a new address.
 *
 * An installed app keeps asking for this address: do not move or delete what it serves.
 * docs/operations/recitation-models.md says what has to be there and how to upload it, before a new version of the SDK
 * is used.
 */
const val TILAWA_ASSET_BASE: String = "https://models.assoli.site/tilawa/v3/"
