@file:OptIn(ExperimentalJsExport::class)

package com.haithamassoli.aywabayan.core.js

import com.haithamassoli.aywabayan.core.practice.TILAWA_ASSET_BASE

/**
 * Where Tilawa's models, its reference and ONNX Runtime are downloaded from. A function, because a `const` reaches
 * JavaScript as an object.
 */
@JsExport
fun tilawaAssetBase(): String = TILAWA_ASSET_BASE
