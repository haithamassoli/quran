/*
 * A long ayah clip that is heard while it arrives, for the ayah the reader waits for: 2:282 is 4 MB, which a slow phone
 * link needs 20 seconds for. Most ayahs are short enough to be waited for, and are.
 *
 * It is fetched once, here, and handed to the element piece by piece (Media Source Extensions), so the same bytes are
 * kept for the repeats and the recent clips. An element that streams the URL itself would keep nothing, and the clip
 * would have to be fetched a second time.
 *
 * The element is told that the clip is over only when every byte is there: until then it waits at the end of what it
 * has, however long the connection is gone, and never takes that for the end of the ayah.
 */

const mp3 = "audio/mpeg";
/** Half a minute of sound. Shorter ones, three in four, are waited for: they are here in seconds on a slow link too. */
const long = 500_000;
/** A second of sound of the fullest of these voices, 128 kbps. Of a lighter one there is more than this says. */
const second = 16_000;
/** Seconds of listening that are here before the voice starts, or goes on after a wait. */
const lead = 2;
/** The next ayah is fetched after this one and must not come later for it: room for nearly the longest one. */
const following = 3_000_000;
/** How long the clip may take before it is heard, as every other one, and a connection may be gone after that. */
const patience = 60_000;
/** A connection that says nothing for so long is asked again: one that died may never say so itself. */
const stall = 15_000;
const retryAfter = 1_000;

/**
 * Whether this browser plays an MP3 as it arrives. Only those built on Chromium do (`userAgentData` is theirs alone),
 * where it was tried: WebKit cannot send such a sound over AirPlay, and an iPhone has rules of its own for it. In the
 * others a clip is heard once it is whole.
 */
export function playsArriving() {
  return (
    "userAgentData" in navigator &&
    typeof MediaSource !== "undefined" &&
    MediaSource.isTypeSupported(mp3)
  );
}

export class ArrivingClip {
  /** The clip once all of it is here. Rejects when it cannot be fetched, or was stopped. */
  readonly whole: Promise<Blob>;
  /** Settles when it can be heard before that ([goesOn]), which most are not. */
  readonly playable: Promise<ArrivingClip>;
  state: "arriving" | "whole" | "failed" = "arriving";
  private readonly audio: HTMLAudioElement;
  private started = false;
  private start: () => void = () => {};
  private source?: MediaSource;
  private buffer?: SourceBuffer;
  private refused = 0;
  private readonly pieces: Uint8Array<ArrayBuffer>[] = [];
  /** How many of the pieces the element was given. */
  private given = 0;
  private type = "";
  private bytes = 0;
  private total = 0;
  /** When the connection under way was asked, and what was here then: how fast the rest comes. */
  private asked = 0;
  private before = 0;
  /** The voice ran out of sound: the element gets more once it can go on without stopping again at once. */
  private waiting = false;
  private readonly stopped = new AbortController();

  /** For [audio], which is silent and has nothing loaded, at the pace it will play. */
  constructor(request: string, audio: HTMLAudioElement) {
    this.audio = audio;
    this.playable = new Promise((resolve) => {
      this.start = () => resolve(this);
    });
    this.whole = this.fetchAll(request).then(
      (blob) => {
        this.state = "whole";
        this.feed();
        return blob;
      },
      (error) => {
        this.state = "failed";
        throw error;
      },
    );
    // Whoever needs it asks for it; one stopped before that is no error of the page.
    this.whole.catch(() => {});
  }

  stop() {
    this.stopped.abort();
  }

  /** The address the element plays it from as it arrives. Whoever asks for it releases it. */
  open() {
    const source = new MediaSource();
    source.addEventListener(
      "sourceopen",
      () => {
        try {
          this.buffer = source.addSourceBuffer(mp3);
          this.buffer.addEventListener("updateend", () => this.feed());
          this.feed();
        } catch {
          // The element fails, as with sound it cannot read, and is given the whole clip instead.
          source.endOfStream("decode");
        }
      },
      { once: true },
    );
    this.source = source;
    return URL.createObjectURL(source);
  }

  /** Whether the element can go to its start: it may have dropped what was heard to make room. */
  get hasStart() {
    const { buffered } = this.audio;
    // Some hundredths may be missing before the first frame.
    return !buffered.length || buffered.start(0) < 0.1;
  }

  /** The element has nothing left to play. */
  ranOut() {
    this.waiting = true;
    this.feed();
  }

  /** Gives the element the next piece, and tells it that the clip is over after the last one. */
  private feed() {
    const { source, buffer } = this;
    if (source?.readyState !== "open" || !buffer || buffer.updating || this.audio.error) return;
    if (this.waiting && this.state !== "whole" && !this.goesOn()) return;
    this.waiting = false;
    const piece = this.pieces[this.given];
    if (piece) {
      try {
        buffer.appendBuffer(piece);
        this.given++;
      } catch {
        // Its room is full, on a small phone after some minutes of sound: there is more once these are heard.
        clearTimeout(this.refused);
        this.refused = window.setTimeout(() => this.feed(), retryAfter);
      }
    } else if (this.state === "whole") source.endOfStream();
  }

  /**
   * The sound that is here goes on for a while, and at the pace of the connection the rest arrives while it is heard, and
   * [more] bytes after it. A slow link, a fast pace and a short ayah do not allow it.
   */
  private goesOn(more = 0) {
    const { currentTime, defaultPlaybackRate } = this.audio;
    const listening = (bytes: number) => (bytes / second - currentTime) / defaultPlaybackRate;
    const pace = ((this.bytes - this.before) * 1000) / (performance.now() - this.asked);
    return (
      listening(this.bytes) >= lead &&
      (this.total - this.bytes + more) / pace <= listening(this.total)
    );
  }

  private arrived(piece: Uint8Array<ArrayBuffer>) {
    this.pieces.push(piece);
    this.bytes += piece.byteLength;
    if (!this.started && this.type === mp3 && this.total >= long && this.goesOn(following)) {
      this.started = true;
      this.start();
    }
    this.feed();
  }

  /**
   * The whole clip. Until it is heard a cut is an error, as for any other; after that the rest is asked for, until no
   * byte came for a minute.
   */
  private async fetchAll(url: string) {
    let version: string | null = null;
    let last = performance.now();
    for (;;) {
      this.asked = performance.now();
      this.before = this.bytes;
      const quiet = new AbortController();
      let timer = window.setTimeout(() => quiet.abort(), this.started ? stall : patience);
      try {
        const response = await fetch(url, {
          signal: AbortSignal.any([this.stopped.signal, quiet.signal]),
          referrerPolicy: "no-referrer",
          headers: this.started ? { Range: `bytes=${this.bytes}-` } : undefined,
        });
        const size = Number(response.headers.get("content-length"));
        const changed = response.headers.get("last-modified");
        if (!this.started) {
          this.type = response.headers.get("content-type") ?? "";
          if (response.status !== 200 || !this.type.startsWith("audio/"))
            throw new Error("Missing recording");
          version = changed;
          this.total = size;
        } else if (
          // The rest of the same file, or nothing of it: a voice is never put together from two.
          response.status !== 206 ||
          size !== this.total - this.bytes ||
          changed !== version
        )
          throw new Error("Not the rest of the recording");
        const reader = response.body?.getReader();
        for (;;) {
          const piece = await reader?.read();
          if (!piece || piece.done) break;
          last = performance.now();
          this.arrived(piece.value);
          if (!this.started) continue;
          clearTimeout(timer);
          timer = window.setTimeout(() => quiet.abort(), stall);
        }
        if (this.bytes && this.bytes >= this.total)
          return new Blob(this.pieces, { type: this.type });
        throw new Error("Empty recording");
      } catch (error) {
        const gone = performance.now() - last > patience;
        if (this.stopped.signal.aborted || !this.started || gone) throw error;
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
