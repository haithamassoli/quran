/*
 * An ayah clip that is heard while it arrives, for the ayah the reader waits for: 2:282 is 4 MB, which a slow phone link
 * needs 20 seconds for.
 *
 * It is fetched once, here, and handed to the element piece by piece (Media Source Extensions), so the same bytes are
 * kept for the repeats and the recent clips. An element that streams the URL itself would keep nothing, and the clip
 * would have to be fetched a second time.
 *
 * The element is told that the clip is over only when every byte is there: until then it waits at the end of what it
 * has, however long the connection is gone, and never takes that for the end of the ayah.
 */

const type = "audio/mpeg";
/** As long as a whole clip may take without this: a connection that brings nothing for so long is given up. */
const patience = 60_000;
/** A connection that says nothing for so long is asked again: one that died may never say so itself. */
const stall = 15_000;
const retryAfter = 1_000;
/** How much of the voice is there, in seconds of listening, before it starts or goes on after a wait. */
const lead = 2;
/** The rest has to arrive this much faster than it is heard, for a link is never even. */
const margin = 1.25;

/**
 * Whether this browser plays an MP3 as it arrives. Only those built on Chromium do (`userAgentData` is theirs alone),
 * where it was tried: WebKit cannot send such a sound over AirPlay, and an iPhone has rules of its own for it. In the
 * others a clip is heard once it is whole.
 */
export function playsArriving() {
  return (
    "userAgentData" in navigator &&
    typeof MediaSource !== "undefined" &&
    MediaSource.isTypeSupported(type)
  );
}

export class ArrivingClip {
  /** For the element's `src`; whoever takes it releases it. */
  readonly url: string;
  /** The clip once all of it is here. Rejects when it cannot be fetched, or was stopped. */
  readonly whole: Promise<Blob>;
  state: "arriving" | "whole" | "failed" = "arriving";
  private readonly source = new MediaSource();
  private buffer?: SourceBuffer;
  private refused = 0;
  private readonly pieces: Uint8Array<ArrayBuffer>[] = [];
  /** How many of the pieces, and of their bytes, the element was given. */
  private given = 0;
  private givenBytes = 0;
  private bytes = 0;
  private total = 0;
  /** When the connection under way was asked, and what was here then: how fast the rest comes. */
  private asked = 0;
  private before = 0;
  /** The voice ran out of sound: the element gets more once it can go on without stopping again at once. */
  private waiting = false;
  private readonly stopped = new AbortController();
  private readonly audio: HTMLAudioElement;
  private watchers = new Set<() => void>();

  constructor(request: string, audio: HTMLAudioElement) {
    this.audio = audio;
    this.url = URL.createObjectURL(this.source);
    this.source.addEventListener("sourceopen", () => this.open(), { once: true });
    this.whole = this.fetchAll(request).then(
      (blob) => {
        this.state = "whole";
        this.changed();
        return blob;
      },
      (error) => {
        this.state = "failed";
        this.changed();
        throw error;
      },
    );
    // Whoever needs it asks for it; one stopped before that is no error of the page.
    this.whole.catch(() => {});
  }

  stop() {
    this.stopped.abort();
  }

  /** Whether the element can go to [seconds], or will be able to once that part arrives. */
  reaches(seconds: number) {
    const { buffered } = this.audio;
    // Some hundredths may be missing before the first frame.
    return !buffered.length || buffered.start(0) <= seconds + 0.1;
  }

  /** The element has nothing left to play. */
  ranOut() {
    this.waiting = true;
    this.changed();
  }

  /**
   * Settles once the voice can start, or go on, and will not run out if the connection stays as it is: a link slower
   * than the voice waits first, as it would for the whole clip. False when [whole] is to be played instead: it was here
   * before the voice began, or the element cannot play it this way.
   */
  ready(signal: AbortSignal) {
    return new Promise<boolean>((resolve, reject) => {
      const settle = (action: () => void) => {
        this.watchers.delete(look);
        signal.removeEventListener("abort", look);
        action();
      };
      const look = () => {
        if (signal.aborted) settle(() => reject(signal.reason));
        else if (this.state === "failed") settle(() => reject(new Error("Missing recording")));
        else if (this.audio.error || (this.state === "whole" && this.audio.currentTime === 0))
          settle(() => resolve(false));
        else if (this.enough()) settle(() => resolve(true));
      };
      this.watchers.add(look);
      signal.addEventListener("abort", look);
      look();
    });
  }

  /** Whether the element still takes what it is given: not after an error, nor once it plays something else. */
  private get attached() {
    return this.source.readyState !== "closed" && this.source.sourceBuffers.length > 0;
  }

  private changed() {
    this.feed();
    for (const watcher of [...this.watchers]) watcher();
  }

  private open() {
    try {
      this.buffer = this.source.addSourceBuffer(type);
      this.buffer.addEventListener("updateend", () => this.changed());
    } catch {
      // Refused: [ready] waits for the whole of it.
    }
    this.changed();
  }

  /** Gives the element the next piece, and tells it that the clip is over after the last one. */
  private feed() {
    const { buffer } = this;
    if (!buffer || this.source.readyState !== "open" || buffer.updating || this.audio.error) return;
    if (this.waiting) {
      if (!this.enough()) return;
      this.waiting = false;
    }
    const piece = this.pieces[this.given];
    if (piece) {
      try {
        buffer.appendBuffer(piece);
        this.given++;
        this.givenBytes += piece.byteLength;
      } catch {
        // Its room is full, on a small phone after some minutes of sound: there is more once these are heard.
        clearTimeout(this.refused);
        this.refused = window.setTimeout(() => this.changed(), retryAfter);
      }
    } else if (this.state === "whole") this.source.endOfStream();
  }

  /** The sound that is here goes on for a while, and the rest arrives before it is needed. */
  private enough() {
    if (this.state === "whole") return true;
    const { buffer, audio } = this;
    // Without its size nobody knows how long the rest takes.
    if (!this.total || !buffer || !this.attached || !buffer.buffered.length) return false;
    const played = buffer.buffered.end(buffer.buffered.length - 1);
    const bytesASecond = this.givenBytes / played;
    // In seconds of listening: at 3× a second of it takes three of the recording.
    const heard = (bytes: number) =>
      (bytes / bytesASecond - audio.currentTime) / audio.defaultPlaybackRate;
    const rest = this.total - this.bytes;
    const speed = (this.bytes - this.before) / (performance.now() - this.asked);
    if (heard(this.bytes) < Math.min(lead, heard(this.total))) return false;
    return (rest / speed / 1000) * margin <= heard(this.total);
  }

  /** The whole clip, however often the connection is cut on the way. The first answer decides whether there is one. */
  private async fetchAll(url: string) {
    let version: string | null = null;
    let heardFrom = performance.now();
    for (;;) {
      this.asked = performance.now();
      this.before = this.bytes;
      const quiet = new AbortController();
      const started = this.bytes > 0;
      const wait = started ? stall : patience;
      let timer = window.setTimeout(() => quiet.abort(), wait);
      try {
        const response = await fetch(url, {
          signal: AbortSignal.any([this.stopped.signal, quiet.signal]),
          referrerPolicy: "no-referrer",
          headers: started ? { Range: `bytes=${this.bytes}-` } : undefined,
        });
        const size = Number(response.headers.get("content-length"));
        if (!started) {
          if (
            response.status !== 200 ||
            !response.headers.get("content-type")?.startsWith("audio/")
          )
            throw new Error("Missing recording");
          version = response.headers.get("last-modified");
          this.total = size;
        } else if (
          // The rest of the same file, or nothing of it: a voice is never put together from two.
          response.status !== 206 ||
          size !== this.total - this.bytes ||
          response.headers.get("last-modified") !== version
        )
          throw new Error("Not the rest of the recording");
        const reader = response.body?.getReader();
        if (!reader) throw new Error("Empty recording");
        for (;;) {
          const { done, value } = await reader.read();
          if (done) break;
          clearTimeout(timer);
          timer = window.setTimeout(() => quiet.abort(), stall);
          heardFrom = performance.now();
          this.pieces.push(value);
          this.bytes += value.byteLength;
          this.changed();
        }
        if (this.bytes && (!this.total || this.bytes === this.total))
          return new Blob(this.pieces, { type });
        throw new Error("Empty recording");
      } catch (error) {
        // Nothing of it came, as without a connection: said at once. Without its size, what is missing is not known.
        if (this.stopped.signal.aborted || !this.bytes || !this.total) throw error;
        if (performance.now() - heardFrom > patience) throw error;
      } finally {
        clearTimeout(timer);
        // An answer that is not used must not go on arriving.
        quiet.abort();
      }
      await this.pause();
    }
  }

  /** Before the connection is asked again: a moment, or until the browser says that there is one. */
  private pause() {
    return new Promise<void>((resolve) => {
      const go = () => {
        clearTimeout(timer);
        window.removeEventListener("online", go);
        this.stopped.signal.removeEventListener("abort", go);
        resolve();
      };
      const timer = window.setTimeout(go, retryAfter);
      window.addEventListener("online", go);
      this.stopped.signal.addEventListener("abort", go);
    });
  }
}
