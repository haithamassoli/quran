/**
 * Moves the list of ayahs for the voice, and leaves it to the reader (native `AyahFollow.kt`). The rule is the
 * mushaf's: scrolling away never stops the recitation and the recitation never pulls the reader back; the way back is
 * offered instead, and where the voice comes into the reader's sight again the list follows once more.
 *
 * It works on the element itself: where an ayah belongs is asked again in every frame, as the texts of the ayahs come
 * page by page and the list grows and shrinks with the controls while it moves.
 */

/** What the screen draws of it. Each surah or excerpt has a scroller of its own, which starts at the voice. */
export interface Browsing {
  /** The reader has the list in hand: the controls make room for it and the screen does not rest. */
  browsing: boolean;
  /** The recited ayah was left out of sight. */
  away: boolean;
  /** It is further up. */
  above: boolean;
}

export const following: Browsing = { browsing: false, away: false, above: false };

/** How long the list has to stand still for a scroll to be over: not every browser has `scrollend`. */
const STILL_MS = 160;
/** After the last scroll near the recited ayah, before the controls come back. */
const QUIET_MS = 4000;
const GLIDE_MS = 520;
/** Where an ayah longer than the list starts: under the fade of its edge (listening.css `--fade`). */
const EDGE = 32;
/** The share of an ayah, or of the list it fills, that has to show. */
const SEEN = 0.5;

const eased = (x: number) => (x < 0.5 ? 4 * x ** 3 : 1 - (-2 * x + 2) ** 3 / 2);

export class AyahScroller {
  /** How far a recited ayah longer than the list was scrolled, from 0 to 1: at rest the screen shows the same part. */
  part = 0;
  private state = following;
  private scrolling = false;
  private frame = 0;
  private stopped = 0;
  private quiet = 0;
  /** Where this put the list last. Any other position is the reader's: a finger's, a wheel's, the keyboard's. */
  private own: number;
  /** The sizes it had there: with others, the browser may have moved it ([scrolled]). */
  private size: string;
  /** The ayah at the top of the list, and how far below that top it starts: it stays there while others get a text. */
  private anchor = { place: 1, top: 0 };
  private readonly sized: ResizeObserver;

  constructor(
    private readonly list: HTMLElement,
    private readonly rows: HTMLElement,
    /** The place of the voice now, from 1. */
    private readonly voice: () => number,
    private readonly show: (state: Browsing) => void,
  ) {
    this.own = list.scrollTop;
    this.size = this.sizes();
    list.addEventListener("scroll", this.scrolled, { passive: true });
    this.sized = new ResizeObserver(this.resized);
    this.sized.observe(list);
    this.sized.observe(rows);
    show(following);
    this.put();
  }

  /** The voice moved to another ayah. While the reader scrolls the list never goes along: where they stop decides. */
  moved() {
    this.part = 0;
    if (this.scrolling) return;
    if (this.state.away && this.inSight()) {
      this.update({ ...this.state, away: false });
      this.settleLater();
    }
    if (this.state.away) this.update({ ...this.state, above: this.isAbove() });
    else this.glide();
  }

  /** The reader asks for the recited ayah: by the way back, by an ayah they pressed or by a step. */
  ask() {
    this.stop();
    this.update(following);
    this.glide();
  }

  close() {
    this.stop();
    this.sized.disconnect();
    this.list.removeEventListener("scroll", this.scrolled);
  }

  private stop() {
    cancelAnimationFrame(this.frame);
    this.frame = 0;
    clearTimeout(this.stopped);
    clearTimeout(this.quiet);
    this.scrolling = false;
  }

  private update(state: Browsing) {
    const { browsing, away, above } = this.state;
    if (browsing === state.browsing && away === state.away && above === state.above) return;
    this.state = state;
    this.show(state);
  }

  private row(place = this.voice()) {
    return this.rows.children[place - 1] as HTMLElement | undefined;
  }

  /** How much of [row] is more than the list can show at once. */
  private beyond(row: HTMLElement) {
    return row.offsetHeight - (this.list.clientHeight - 2 * EDGE);
  }

  /** The scroll position that puts the recited ayah in the middle, or the part of a long one it was scrolled to. */
  private goal() {
    const row = this.row();
    if (!row) return this.list.scrollTop;
    const beyond = this.beyond(row);
    if (beyond > 0) return row.offsetTop - EDGE + this.part * beyond;
    return row.offsetTop + (row.offsetHeight - this.list.clientHeight) / 2;
  }

  private inSight() {
    const row = this.row();
    if (!row) return false;
    const top = row.offsetTop - this.list.scrollTop;
    const height = this.list.clientHeight;
    const shown = Math.min(top + row.offsetHeight, height) - Math.max(top, 0);
    return shown >= Math.min(row.offsetHeight, height) * SEEN;
  }

  private isAbove() {
    const row = this.row();
    return row !== undefined && row.offsetTop < this.list.scrollTop;
  }

  private moveTo(top: number) {
    this.list.scrollTop = top;
    // As the browser took it: whole pixels in some, and never past the ends.
    this.own = this.list.scrollTop;
    this.size = this.sizes();
  }

  private sizes() {
    return `${this.list.clientHeight} ${this.list.scrollHeight}`;
  }

  private put() {
    this.moveTo(this.goal());
  }

  private glide() {
    cancelAnimationFrame(this.frame);
    this.frame = 0;
    if (matchMedia("(prefers-reduced-motion: reduce)").matches) return this.put();
    this.bringNear();
    const start = performance.now();
    let done = 0;
    const step = (now: number) => {
      const share = eased(Math.min(1, Math.max(0, (now - start) / GLIDE_MS)));
      const from = this.list.scrollTop;
      if (share < 1) this.moveTo(from + ((this.goal() - from) * (share - done)) / (1 - done));
      else this.put();
      done = share;
      this.frame = share < 1 ? requestAnimationFrame(step) : 0;
    };
    this.frame = requestAnimationFrame(step);
  }

  /** From further away the ayah comes in from the edge it is behind: hundreds of ayahs would only rush past. */
  private bringNear() {
    const row = this.row();
    if (!row) return;
    const { scrollTop, clientHeight } = this.list;
    const before = row.offsetTop - clientHeight;
    const after = row.offsetTop + row.offsetHeight;
    if (scrollTop < before) this.moveTo(before);
    else if (scrollTop > after) this.moveTo(after);
  }

  private readonly scrolled = () => {
    if (Math.abs(this.list.scrollTop - this.own) < 1.5) return;
    // Not the reader's either: a list that is taller for a moment has less to scroll, and the browser moves it to what
    // is left. A pressed control that goes has the browser lay the screen out while the others are only half replaced,
    // as «تكرار» does for the picker of the passage. This event comes before the observer of the sizes.
    if (!this.state.browsing && this.sizes() !== this.size) return this.resized();
    this.own = Number.NaN;
    this.stop();
    this.scrolling = true;
    this.hold();
    this.update({ ...this.state, browsing: true });
    this.stopped = window.setTimeout(this.rests, STILL_MS);
  };

  private readonly rests = () => {
    this.scrolling = false;
    this.own = this.list.scrollTop;
    const row = this.row();
    const away = !this.inSight();
    if (row && !away) {
      const beyond = this.beyond(row);
      const past = this.list.scrollTop + EDGE - row.offsetTop;
      this.part = beyond > 0 ? Math.min(1, Math.max(0, past / beyond)) : 0;
    }
    this.update({ browsing: true, away, above: this.isAbove() });
    if (!away) this.settleLater();
  };

  /** Left alone near the recited ayah, it goes back to the middle and the controls to their place. */
  private settleLater() {
    clearTimeout(this.quiet);
    this.quiet = window.setTimeout(() => {
      this.update(following);
      this.glide();
    }, QUIET_MS);
  }

  /** The window turned, the controls took or gave room, a text or the font came. Before the paint. */
  private readonly resized = () => {
    if (this.frame) return;
    if (!this.state.browsing) return this.put();
    const row = this.row(this.anchor.place);
    if (!row) return;
    const by = row.offsetTop - this.list.scrollTop - this.anchor.top;
    // Not otherwise: setting the position ends the momentum of a finger's scroll.
    if (Math.abs(by) >= 1) this.moveTo(this.list.scrollTop + by);
    // More room may bring the recited ayah into sight, without a scroll.
    if (this.state.away && !this.scrolling && this.inSight()) this.rests();
  };

  private hold() {
    const top = this.list.scrollTop;
    let [low, high] = [1, this.rows.children.length];
    while (low < high) {
      const middle = Math.floor((low + high) / 2);
      const row = this.row(middle);
      if (row && row.offsetTop + row.offsetHeight <= top) low = middle + 1;
      else high = middle;
    }
    this.anchor = { place: low, top: (this.row(low)?.offsetTop ?? 0) - top };
  }
}
