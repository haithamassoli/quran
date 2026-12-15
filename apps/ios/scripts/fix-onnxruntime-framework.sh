#!/bin/sh
# Tilawa ships ONNX Runtime as a static xcframework whose Info.plist says
# MinimumOSVersion 15.1. Xcode still embeds a placeholder dylib (the real code is
# linked into the app) and stamps that dylib with this target's deployment target.
# App Store validation rejects the mismatch, and the placeholder has no dSYM, so
# symbol upload fails for its UUID. Align the plist with the binary and emit a dSYM.
set -eu

FW="${TARGET_BUILD_DIR}/${FRAMEWORKS_FOLDER_PATH}/onnxruntime.framework"
BIN="${FW}/onnxruntime"
PLIST="${FW}/Info.plist"

if [ ! -f "$BIN" ] || [ ! -f "$PLIST" ]; then
  exit 0
fi

MINOS=$(vtool -show-build "$BIN" | awk '/minos/ { print $2; exit }')
if [ -z "$MINOS" ]; then
  echo "error: onnxruntime.framework has no LC_BUILD_VERSION minos" >&2
  exit 1
fi

if /usr/libexec/PlistBuddy -c "Print :MinimumOSVersion" "$PLIST" >/dev/null 2>&1; then
  /usr/libexec/PlistBuddy -c "Set :MinimumOSVersion $MINOS" "$PLIST"
else
  /usr/libexec/PlistBuddy -c "Add :MinimumOSVersion string $MINOS" "$PLIST"
fi

# Release archives (dwarf-with-dsym) are what App Store Connect checks. Debug builds
# keep symbols in the binary itself, so there is no dSYM folder to fill.
case "${DEBUG_INFORMATION_FORMAT:-}" in
  *dsym*)
    if [ -n "${DWARF_DSYM_FOLDER_PATH:-}" ]; then
      mkdir -p "$DWARF_DSYM_FOLDER_PATH"
      rm -rf "${DWARF_DSYM_FOLDER_PATH}/onnxruntime.framework.dSYM"
      dsymutil "$BIN" -o "${DWARF_DSYM_FOLDER_PATH}/onnxruntime.framework.dSYM"
    fi
    ;;
esac

# The embed step already signed the framework. The plist change invalidates that
# signature, and the app's later codesign only verifies nested code, it does not re-sign it.
if [ "${CODE_SIGNING_ALLOWED:-YES}" != "NO" ] && [ -n "${EXPANDED_CODE_SIGN_IDENTITY:-}" ] && [ "$EXPANDED_CODE_SIGN_IDENTITY" != "-" ]; then
  /usr/bin/codesign --force --sign "$EXPANDED_CODE_SIGN_IDENTITY" --timestamp=none "$FW"
fi
