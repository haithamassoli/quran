/**
 * The files of the speech engine, 32 MB on the way. The SDK takes what its `storage` has and would fetch the rest itself,
 * in one request per file that neither goes on after a cut nor ends when nothing comes any more. So its `storage` here
 * downloads what is missing: the models in pieces that stay on the device (surah-pieces.ts), and the two files that the
 * host compresses, which it then sends only whole, in one answer.
 *
 * ONNX Runtime, 5.5 MB on the way and 28 MB unpacked, is left to the browser's own cache where that keeps it. WebKit,
 * so Safari and every browser on an iPhone, does not (measured on macOS 27.3): each visit downloaded it again, and
 * without the host no recitation started although the models were on the device. So there it lies beside the models.
 *
 * Nothing here needs a page: it does the same in a worker.
 */
import type { ModelStorage } from "@tilawa/core";
import type { WebTilawaOptions } from "@tilawa/core/web";
import { fetchUntilStall } from "@/lib/stall";
import {
  downloadInPieces,
  filePieces,
  type Kind,
  pause,
  removePieces,
  speechCache,
  sweepPieces,
  Unwritten,
  waits,
} from "../listening/surah-pieces";
import type { Sdk } from "./reciter";

interface SpeechFile {
  /** Its name in the cache, the SDK's own. */
  key: string;
  /** What the names of its other versions begin with. */
  family: string;
  /** Where the host has it. */
  path: string;
  bytes: number;
  sha256: string;
  /** What it weighs on the way, when the host compresses it. */
  compressed?: number;
}

/** The files that the SDK asks its `storage` for. tilawa-assets.test.ts holds them against the versions installed. */
export const model: SpeechFile = {
  key: "tilawa-v3-lite-c16-l256-int8@1/model.onnx",
  family: "tilawa-v3-lite-c16-l256-int8@",
  path: "models/tilawa-v3-lite-c16-l256-int8/1/model.onnx",
  bytes: 24_869_045,
  sha256: "532f6195f75e4801ce4f99797de891debc5dc6bde27d9cfc4d9a8ab87409533a",
};
export const verifier: SpeechFile = {
  key: "tilawa-v5-word-microscope-int8@1/model.onnx",
  family: "tilawa-v5-word-microscope-int8@",
  path: "models/tilawa-v5-word-microscope-int8/1/model.onnx",
  bytes: 2_293_351,
  sha256: "419d9d508b8898e015043e64611961d63cbcee956f963f965b62f63827058013",
};
export const reference: SpeechFile = {
  key: "reference/ref-v3.json",
  family: "reference/",
  path: "reference/ref-v3.json",
  bytes: 8_517_268,
  sha256: "9e9cdfa8e6cf394306b0980d9a0db33040aa187fbb1ad2c797271eaf555ed077",
  compressed: 1_400_000,
};
/** What ONNX Runtime loads when it starts. */
export const runtime: SpeechFile = {
  key: "runtime/ort/1.30.0/ort-wasm-simd-threaded.jsep.wasm",
  family: "runtime/",
  path: "runtime/ort/1.30.0/ort-wasm-simd-threaded.jsep.wasm",
  bytes: 28_312_028,
  sha256: "3ad23231b5bd6d9dda55a7f84606315e0bf35b6750c28ee993c987c54cacab0f",
  compressed: 5_500_000,
};

/** How the SDK names what is in its cache. */
const urlOf = (key: string) => `https://tilawa.models/${key}`;

/** Two attempts that bring nothing in half a minute each: the reader looks at the percent and waits. */
const patience = 30_000;
const pieces: Kind = { type: "", everywhere: true, staysStopped: true, patience };

/** A worker has no `navigator.vendor`, which would say it in a word. */
const isWebKit = () => /AppleWebKit\/(?!.*Chrom)/.test(navigator.userAgent);

/** ONNX Runtime starts once in a page or a worker, and asks for nothing after that. */
let started = false;
/** The downloads of the load before: one that was cancelled still writes what it holds. */
let before: Promise<unknown> = Promise.resolve();

/** The host sent something else than the file. */
class WrongFile extends Error {}

/** What the downloads of one load share. */
interface Load {
  cache?: Cache;
  base: string;
  signal: AbortSignal;
  /** Something came: without that a reader without a connection hears of it at once. */
  arrived: boolean;
}

/**
 * `createTilawa` of [sdk] with the files from the device, and what is missing from the host. `onProgress` hears of the
 * stage `model` only when something is downloaded, and then how much of all the files is there.
 */
export async function loadTilawa(
  sdk: Pick<Sdk, "createTilawa">,
  { signal, onProgress, ...options }: WebTilawaOptions & { assetBase: string },
) {
  await before;
  // One controller that every reason to stop is told to, not `AbortSignal.any`: see fetchUntilStall.
  const controller = new AbortController();
  const stop = () => controller.abort(signal?.reason);
  signal?.addEventListener("abort", stop);
  if (signal?.aborted) stop();
  const base = options.assetBase;
  // ONNX Runtime also takes an object, and reads it when it starts. The module beside the .wasm is in the app's own code,
  // and is loaded from there when only the .wasm has an address.
  const wasmPaths = { wasm: base + runtime.path };
  let over = false;
  try {
    const cache = await caches.open(speechCache).catch(() => undefined);
    const load: Load = { cache, base, signal: controller.signal, arrived: false };
    const files = [model, reference];
    if (options.wordVerifier !== false) files.push(verifier);
    // A browser that keeps the runtime itself needs it from here only to count it in the first download.
    const keeps = isWebKit();
    if (!started && (keeps || !(await cache?.match(urlOf(model.key))))) files.push(runtime);

    const kept = new Map<SpeechFile, Uint8Array<ArrayBuffer>>();
    await Promise.all(
      files.map(async (file) => {
        const bytes = await keptFile(load, file).catch(() => undefined);
        if (bytes) kept.set(file, bytes);
      }),
    );
    const report = counter(files, kept, (fraction) =>
      onProgress?.({ stage: "model", loaded: fraction, total: 1, fraction, fromCache: false }),
    );
    const found = new Map(
      files.map((file) => {
        const bytes = kept.get(file);
        if (bytes) return [file.key, Promise.resolve(bytes)];
        const arriving = download(load, file, file !== runtime || keeps, (fraction) => {
          load.arrived = true;
          report(file, fraction);
        });
        // The engine does without the verifier, and the runtime of another build still has its address.
        arriving.catch((error) => {
          if (file !== verifier && !(error instanceof WrongFile && file === runtime))
            controller.abort(error);
        });
        return [file.key, arriving];
      }),
    );
    kept.clear();
    before = Promise.allSettled(found.values()).then(() => {});
    const runtimeThere = found.get(runtime.key)?.then(
      (bytes) => {
        // After a start that failed or was cancelled meanwhile nobody would let go of these 28 MB.
        if (!over)
          wasmPaths.wasm = URL.createObjectURL(new Blob([bytes], { type: "application/wasm" }));
      },
      (error) => {
        if (!(error instanceof WrongFile)) throw error;
      },
    );
    runtimeThere?.catch(() => {});
    found.delete(runtime.key);
    const storage: ModelStorage = {
      async get(key) {
        const arriving = found.get(key);
        // Each is read once. The engine keeps this storage as long as it lives, and with it would keep the files.
        found.delete(key);
        const bytes = await arriving;
        // The SDK starts the runtime once it has the model.
        if (key === model.key) await runtimeThere;
        return bytes ?? null;
      },
      put: async () => {},
      delete: async () => {},
      keys: async () => [],
    };
    const engine = await sdk.createTilawa({
      ...options,
      signal: controller.signal,
      storage,
      wasmPaths: wasmPaths as unknown as string,
      onProgress: (progress) => {
        if (progress.stage === "warmup") onProgress?.(progress);
      },
    });
    started = true;
    // The pieces of what is whole now, and those of a version that nobody came back for.
    if (cache) void sweepPieces(cache).catch(() => {});
    return engine;
  } catch (error) {
    // What is still coming would go on by itself, and the next start would wait for it.
    controller.abort(error);
    throw error;
  } finally {
    over = true;
    signal?.removeEventListener("abort", stop);
    URL.revokeObjectURL(wasmPaths.wasm);
  }
}

/** Says how much of [files] is there, by what each weighs on the way: a whole percent at a time, and never less. */
function counter(
  files: readonly SpeechFile[],
  kept: ReadonlyMap<SpeechFile, unknown>,
  say: (fraction: number) => void,
) {
  const weight = ({ compressed, bytes }: SpeechFile) => compressed ?? bytes;
  const total = files.reduce((sum, file) => sum + weight(file), 0);
  const there = new Map(files.map((file) => [file, kept.has(file) ? 1 : 0]));
  let said = 0;
  return (file: SpeechFile, fraction: number) => {
    there.set(file, fraction);
    let sum = 0;
    for (const [file, fraction] of there) sum += weight(file) * fraction;
    const percent = Math.floor((100 * sum) / total + 1e-6);
    if (percent <= said) return;
    said = percent;
    say(percent / 100);
  };
}

/** A damaged copy counts as none, and the next one takes its place. */
async function keptFile({ cache }: Load, file: SpeechFile) {
  const answer = await cache?.match(urlOf(file.key));
  if (!answer) return undefined;
  const bytes = new Uint8Array(await answer.arrayBuffer());
  return (await isWhole(file, bytes)) ? bytes : undefined;
}

/**
 * The SDK looks only at the length of what its `storage` gives it, and ONNX Runtime at nothing: one that fails to start
 * does not try again in the same page. `crypto.subtle` is missing only where the microphone and the cache are too.
 */
async function isWhole({ bytes: length, sha256 }: SpeechFile, bytes: Uint8Array<ArrayBuffer>) {
  if (bytes.length !== length) return false;
  const digest = new Uint8Array(await crypto.subtle.digest("SHA-256", bytes));
  return Array.from(digest, (byte) => byte.toString(16).padStart(2, "0")).join("") === sha256;
}

/** Downloads [file], with [report] from 0 to 1, and keeps it on the device if it [stays] there. */
async function download(
  load: Load,
  file: SpeechFile,
  stays: boolean,
  report: (fraction: number) => void,
) {
  let brought = Date.now();
  const heard = (fraction: number) => {
    brought = Date.now();
    report(fraction);
  };
  let bytes = file.compressed ? undefined : await fromPieces(load, file, heard);
  bytes ??= await inOneAnswer(load, file, report, brought);
  if (!(await isWhole(file, bytes))) throw new WrongFile(file.path);
  report(1);
  if (stays) await keep(load, file, bytes);
  return bytes;
}

/** Undefined where the file has to come in one answer: see surah-pieces.ts. */
async function fromPieces(
  { cache, base, signal }: Load,
  file: SpeechFile,
  report: (fraction: number) => void,
) {
  if (!cache) return undefined;
  const url = urlOf(file.key);
  try {
    if (!(await downloadInPieces(cache, url, base + file.path, signal, report, pieces)))
      return undefined;
  } catch (error) {
    // A device without room can still recite this once.
    if (error instanceof Unwritten && !signal.aborted) return undefined;
    throw error;
  }
  const whole = await filePieces(url, (key) => cache.match(key));
  const bytes = whole && new Uint8Array(await whole.arrayBuffer());
  if (bytes && (await isWhole(file, bytes))) return bytes;
  await removePieces(cache, url);
  return undefined;
}

/**
 * What breaks off here begins again, as often as the pieces of a surah. [brought] is when something of the file last
 * came: a host that was silent when asked for pieces does not get the reader's patience a second time.
 */
async function inOneAnswer(
  load: Load,
  file: SpeechFile,
  report: (fraction: number) => void,
  brought: number,
) {
  for (let failures = 0; ; failures++) {
    const bytes = new Uint8Array(file.bytes);
    let size = 0;
    try {
      const response = await fetchUntilStall(load.base + file.path, load.signal);
      const reader = response.ok && response.body?.getReader();
      if (!reader) throw new Error(`No ${file.path}: ${response.status}`);
      for (;;) {
        const { done, value } = await reader.read();
        if (done) return bytes.subarray(0, size);
        if (size + value.length > file.bytes) {
          void reader.cancel().catch(() => {});
          // Longer than the file: the caller finds that it is another.
          return bytes.subarray(0, size);
        }
        bytes.set(value, size);
        size += value.length;
        report(size / file.bytes);
      }
    } catch (error) {
      load.signal.throwIfAborted();
      if (size) brought = Date.now();
      const wait = waits[failures];
      if (!load.arrived || wait === undefined || Date.now() - brought > patience) throw error;
      await pause(wait, load.signal);
    }
  }
}

/** Puts [file] on the device in the place of its other versions. Without room it serves this one time. */
async function keep({ cache }: Load, file: SpeechFile, bytes: Uint8Array<ArrayBuffer>) {
  const url = urlOf(file.key);
  const put = async () => {
    const headers = { "Content-Length": String(bytes.length) };
    await cache?.put(url, new Response(bytes, { headers }));
  };
  try {
    for (const { url: other } of (await cache?.keys()) ?? []) {
      // Pieces are for sweepPieces alone, which knows whether another tab still writes them.
      if (other.startsWith(urlOf(file.family)) && !other.startsWith(url) && !other.includes("?"))
        await cache?.delete(other);
    }
    await put();
  } catch {
    // The runtime is the smaller download of the two: it makes room for the model.
    if (file === runtime || !(await cache?.delete(urlOf(runtime.key)).catch(() => false))) return;
    await put().catch(() => {});
  }
}
