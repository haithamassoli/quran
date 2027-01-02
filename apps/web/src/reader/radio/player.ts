import { findProgram, firstProgram, programBeside, type RadioProgram } from "@/lib/quran/radio";
import { recall, remember } from "../settings";
import { coverImage } from "./cover";
import { type Radio, radioTurn } from "./turn";

/** What became of a program that cannot be heard. `unsupported`: the browser plays no channels (HLS). */
export type RadioFailure = "connection" | "unavailable" | "unsupported";

export interface RadioState {
  /** What is heard, or what the play button begins. */
  program: RadioProgram;
  /** It was played in this visit, and there is something to go back to. */
  begun: boolean;
  /** Asked to play: it is heard, or [loading]. */
  playing: boolean;
  loading: boolean;
  /** A recording or a video that is paused and still there, with the last frame of its picture. */
  held: boolean;
  failure: RadioFailure | undefined;
  /** When the voice stops by itself. */
  timer: number | "off";
  /** The width of the picture for a height of one, once there is a picture. */
  ratio: number | undefined;
}

const lastKey = "radio-last";
/** What is lost is asked for again for this long: a tunnel or a change of network is over by then. */
const PATIENCE_MS = 30_000;
/** One that comes back for less and breaks off again was never found. */
const STEADY_MS = 30_000;
const LONGEST_WAIT_MS = 8000;
/** A connection that brings nothing for this long is lost, though no browser says so. */
const SILENT_MS = 15_000;
/** A station whose clock stands still for this long is not heard, though the browser says that it plays. */
const STILL_MS = 3000;

const hls = "application/vnd.apple.mpegurl";

/**
 * «الإذاعة» (native `radio/RadioController.kt` with its players), for as long as the page is open: it goes on behind the
 * other screens.
 *
 * A station is heard live or not at all: a pause closes its connection, and playing goes on with what is broadcast then.
 * A recording or a video keeps its place. What is lost on the way is asked for again for [PATIENCE_MS].
 *
 * The browser streams from where the stations are, without the app's server and without the service worker, which
 * leaves other origins alone.
 */
export class RadioPlayer implements Radio {
  private state: RadioState = {
    program: findProgram(recall(lastKey)) ?? firstProgram(),
    begun: false,
    playing: false,
    loading: false,
    held: false,
    failure: undefined,
    timer: "off",
    ratio: undefined,
  };
  private readonly listeners = new Set<() => void>();

  // Each is made once and used again: a browser lets an element that the listener started go on to another address in
  // the background, and a new one not.
  private sound: HTMLAudioElement | undefined;
  private film: HTMLVideoElement | undefined;
  /** The one of the two with an address. */
  private element: HTMLMediaElement | undefined;
  /** Ends what is listened for on [element]: a program opened before the last one has no say in it. */
  private opening = new AbortController();

  /** Where a recording or a video goes on, in seconds. */
  private kept = 0;
  private lostAt: number | undefined;
  private tries = 0;
  private heardAt: number | undefined;
  private retry: number | undefined;
  private silence: number | undefined;
  private still: number | undefined;
  /** Runs while it is asked to play and nothing is heard. */
  private patience: number | undefined;
  private timing: number | undefined;

  snapshot = () => this.state;
  subscribe = (listener: () => void) => {
    this.listeners.add(listener);
    return () => {
      this.listeners.delete(listener);
    };
  };

  /** How far into a recording or a video it is, and how long that is once known. Asked for, as few screens show it. */
  get place() {
    return this.element?.currentTime || this.kept;
  }
  get length() {
    const length = this.element?.duration;
    return length && Number.isFinite(length) ? length : undefined;
  }

  /** The element with the picture, for the screen that shows it. */
  get picture() {
    this.film ??= Object.assign(document.createElement("video"), { playsInline: true });
    return this.film;
  }

  /** Heard from now on, unless it is already. */
  play = (program: RadioProgram = this.state.program) => {
    if (program !== this.state.program) {
      this.kept = 0;
      this.begin(program);
    } else if (this.state.held && this.element) {
      radioTurn.take(this);
      this.update({ playing: true, held: false, failure: undefined });
      this.start(this.element, this.opening.signal);
    } else if (!this.state.playing) this.begin(program);
  };

  pause = () => {
    const { playing, loading, program } = this.state;
    if (!playing) return;
    if (!loading && !program.live) {
      // Before the element says that it is paused, which would be taken for the system's doing.
      this.update({ playing: false, held: true });
      this.element?.pause();
    } else this.close({ playing: false, loading: false });
  };

  toggle = () => (this.state.playing ? this.pause() : this.play());

  giveWay() {
    this.close({ playing: false, loading: false });
  }

  /**
   * Its picture is out of sight: it would be fetched and paid for without anybody watching. The system's controls go
   * too, which would play it there.
   */
  leavePicture = () => {
    if (this.state.program.picture) radioTurn.end();
  };

  step = (by: 1 | -1) => {
    const next = programBeside(this.state.program, by);
    if (next) this.play(next);
  };

  seekTo = (seconds: number) => {
    if (this.state.program.live) return;
    this.kept = seconds;
    if (this.element) this.element.currentTime = seconds;
  };

  /** The voice stops after [minutes], through a pause and a change of station; 0 lets it go on. */
  setTimer = (minutes: number) => {
    window.clearTimeout(this.timing);
    const length = minutes * 60_000;
    this.update({ timer: minutes ? Date.now() + length : "off" });
    if (!minutes) return;
    this.timing = window.setTimeout(() => {
      this.update({ timer: "off" });
      this.pause();
    }, length);
  };

  connect = () => {
    const session = navigator.mediaSession;
    if (!session) return () => {};
    const act = (action: MediaSessionAction, handler: MediaSessionActionHandler | null) => {
      try {
        session.setActionHandler(action, handler);
      } catch {
        // A browser may have play and pause and lack the others.
      }
    };
    let shown: RadioProgram | undefined;
    const describe = () => {
      const { program, playing } = this.state;
      session.playbackState = playing ? "playing" : "paused";
      if (program === shown || typeof MediaMetadata === "undefined") return;
      shown = program;
      const beside = (by: 1 | -1) => (programBeside(program, by) ? () => this.step(by) : null);
      act("previoustrack", beside(-1));
      act("nexttrack", beside(1));
      act("seekto", program.live ? null : ({ seekTime }) => this.seekTo(seekTime ?? 0));
      session.metadata = new MediaMetadata({
        title: program.name,
        artist: program.detail,
        artwork: [{ src: coverImage(program.section), sizes: "512x512", type: "image/png" }],
      });
    };
    act("play", () => this.play());
    act("pause", this.pause);
    describe();
    const unsubscribe = this.subscribe(describe);
    return () => {
      unsubscribe();
      for (const action of ["play", "pause", "previoustrack", "nexttrack", "seekto"] as const)
        act(action, null);
      session.metadata = null;
      session.playbackState = "none";
    };
  };

  private update(patch: Partial<RadioState>) {
    this.state = { ...this.state, ...patch };
    for (const listener of this.listeners) listener();
  }

  private begin(program: RadioProgram) {
    radioTurn.take(this);
    this.lostAt = undefined;
    this.update({
      program,
      begun: true,
      playing: true,
      loading: true,
      held: false,
      failure: undefined,
      ratio: undefined,
    });
    this.stopWaiting();
    this.expectSound();
    this.open();
  }

  private open() {
    this.leave();
    const { program } = this.state;
    this.sound ??= program.picture ? undefined : new Audio();
    const element = (program.picture ? this.picture : this.sound) as HTMLMediaElement;
    if (program.picture && program.live && !element.canPlayType(hls))
      return this.fail("unsupported");
    this.element = element;
    const { signal } = this.opening;
    const on = (event: string, heard: () => void) =>
      element.addEventListener(event, heard, { signal });
    on("playing", () => this.heard());
    on("waiting", () => {
      window.clearTimeout(this.still);
      if (!this.state.playing) return;
      this.update({ loading: true });
      this.expectSound();
      this.listen();
    });
    on("progress", () => this.state.loading && this.listen());
    on("timeupdate", () => this.follow(element));
    on("ended", () => this.ended());
    on("error", () => this.failed());
    // Not by [pause]: the headphones are gone, or another app took the speaker. The event of a pause that was taken back
    // at once comes when it plays again.
    on("pause", () => this.state.playing && element.paused && !element.ended && this.pause());
    on("resize", () => {
      const { videoWidth, videoHeight } = this.picture;
      if (videoWidth && videoHeight) this.update({ ratio: videoWidth / videoHeight });
    });
    element.src = program.url;
    if (this.kept) element.currentTime = this.kept;
    this.listen();
    this.start(element, signal);
  }

  private start(element: HTMLMediaElement, signal: AbortSignal) {
    element.play().catch((error: unknown) => {
      // The browser wants a press first. Every other reason comes as an event, or is another program's turn.
      if (!signal.aborted && error instanceof DOMException && error.name === "NotAllowedError")
        this.pause();
    });
  }

  /** Waits for a sign of life from the connection. */
  private listen() {
    window.clearTimeout(this.silence);
    this.silence = window.setTimeout(() => this.recover(), SILENT_MS);
  }

  /**
   * Takes a station for lost once its clock stands still. Safari on the Mac says nothing of a connection that broke off:
   * what had come is heard to its end, and then the element goes on as if it played. A station that is only slow says
   * `waiting`, and [listen] has more patience with it: asked for again, it would have to start over.
   */
  private follow(element: HTMLMediaElement, again = false) {
    window.clearTimeout(this.still);
    const { program, playing, loading } = this.state;
    if (!program.live || program.picture || !playing || loading) return;
    const place = element.currentTime;
    const since = Date.now();
    this.still = window.setTimeout(() => {
      // A pause of the system's, whose event is on its way.
      if (element.paused) return;
      // A page in the background, or of a computer that slept, may be told late that the clock moved, or look at it
      // before it can have moved.
      const late = Date.now() - since > 2 * STILL_MS;
      if (element.currentTime !== place) this.follow(element);
      else if (late && !again) this.follow(element, true);
      else this.recover();
    }, STILL_MS);
  }

  /**
   * Gives it up once nothing was heard for [PATIENCE_MS]. Not left to the next failure: a connection that brings a little
   * now and then never fails, and never sounds.
   */
  private expectSound() {
    this.patience ??= window.setTimeout(() => this.fail("connection"), PATIENCE_MS);
  }

  private stopWaiting() {
    window.clearTimeout(this.patience);
    this.patience = undefined;
  }

  private heard() {
    this.stopWaiting();
    window.clearTimeout(this.silence);
    this.heardAt ??= Date.now();
    this.update({ loading: false });
    // What is offered next time has to sound from the screen that offers it.
    const { id, picture } = this.state.program;
    if (!picture && id !== recall(lastKey)) remember(lastKey, id);
  }

  private ended() {
    const { program, playing } = this.state;
    if (program.live) return this.recover();
    this.close({ playing: false, loading: false });
    this.kept = 0;
    const next = playing && !program.picture ? programBeside(program, 1) : undefined;
    if (next) this.begin(next);
  }

  private failed() {
    // What is held goes on loading. It is asked for again once the listener plays it, and not by itself.
    if (!this.state.playing) return this.close({});
    // A browser gives one code for an answer that is no sound and for no answer at all. What has sounded before, or
    // fails without a network, is worth another try.
    const refused = this.element?.error?.code === MediaError.MEDIA_ERR_SRC_NOT_SUPPORTED;
    const found = this.heardAt !== undefined || this.lostAt !== undefined;
    if (refused && !found && navigator.onLine) this.fail("unavailable");
    else this.recover();
  }

  private fail(failure: RadioFailure) {
    this.close({ playing: false, loading: false, failure });
  }

  /** Asks for it again, each time after a longer wait, until it has been gone for [PATIENCE_MS]. */
  private recover() {
    const now = Date.now();
    const steady = this.heardAt !== undefined && now - this.heardAt > STEADY_MS;
    if (steady || this.lostAt === undefined) {
      this.lostAt = now;
      this.tries = 0;
    }
    if (now - this.lostAt > PATIENCE_MS) return this.fail("connection");
    this.close({ loading: true });
    this.expectSound();
    const wait = Math.min(1000 * 2 ** this.tries++, LONGEST_WAIT_MS);
    this.retry = window.setTimeout(() => this.open(), wait);
  }

  /** Ends the connection, after which the state is [patch]; the place in a recording stays. */
  private close(patch: Partial<RadioState>) {
    if (!this.state.program.live) this.kept = this.place;
    if (!patch.loading) this.stopWaiting();
    this.leave();
    this.update({ held: false, ...patch });
  }

  private leave() {
    window.clearTimeout(this.retry);
    window.clearTimeout(this.silence);
    window.clearTimeout(this.still);
    this.opening.abort();
    this.opening = new AbortController();
    this.heardAt = undefined;
    // Without an address nothing more is fetched, which a paused stream goes on with.
    this.element?.removeAttribute("src");
    this.element?.load();
    this.element = undefined;
  }
}

let made: RadioPlayer | undefined;

/** The one of this page, made by the screen that first shows it. */
export const radioPlayer = () => {
  made ??= new RadioPlayer();
  return made;
};
