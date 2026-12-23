/**
 * The sound of one take, so the reader can hear it in the review. It stays in memory: closing the review drops it.
 * Everything here may fail, in a browser without MediaRecorder or with an encoder that gives up, and the take goes on
 * without a recording.
 */
export interface Recording {
  file: Blob;
  /** By our own clock: a file written while it is recorded often does not say how long it is. */
  seconds: number;
}

/** AAC opens everywhere, the reader's other apps included; Opus is what the remaining browsers can write. */
const types = ["audio/mp4;codecs=mp4a.40.2", "audio/mp4", "audio/webm;codecs=opus", "audio/webm"];
/** Clear for a voice, at about half a megabyte a minute. */
const BITS = 64_000;
/** An encoder that never closes its file must not hold the review back. */
const CLOSE_MS = 3000;

/**
 * Starts at once. The caller calls the returned function before it ends the tracks of [stream], or the last words may
 * be missing. It need not wait for the file: the recorder has all the sound as soon as it is told to stop.
 */
export function record(stream: MediaStream) {
  if (typeof MediaRecorder === "undefined") return undefined;
  try {
    const mimeType = types.find((type) => MediaRecorder.isTypeSupported(type));
    const recorder = new MediaRecorder(stream, { mimeType, audioBitsPerSecond: BITS });
    const parts: Blob[] = [];
    recorder.addEventListener("dataavailable", ({ data }) => {
      if (data.size) parts.push(data);
    });
    // Also when the encoder gives up in the middle: what it wrote until then can still be heard.
    let ended: number | undefined;
    const closed = new Promise<void>((resolve) => {
      recorder.addEventListener("stop", () => {
        ended ??= performance.now();
        resolve();
      });
    });
    recorder.start();
    const started = performance.now();
    return async function stop(): Promise<Recording | undefined> {
      ended ??= performance.now();
      const seconds = (ended - started) / 1000;
      try {
        if (recorder.state !== "inactive") recorder.stop();
        await Promise.race([closed, new Promise((resolve) => setTimeout(resolve, CLOSE_MS))]);
      } catch {
        return undefined;
      }
      if (!parts.length) return undefined;
      // Without the codecs: the plain type is what a download and an audio element need.
      const type = (recorder.mimeType || parts[0]?.type || "").split(";")[0];
      return { file: new Blob(parts, { type }), seconds };
    };
  } catch {
    return undefined;
  }
}
