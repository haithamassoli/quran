import { describe, expect, it } from "vitest";
import { aside, type Deed, type Happening, type Lead, type Sight, step } from "./lead";

// Six ayahs on three pages, two on each. A drawn page shows both of its own; the text shows one at a time, of one page
// or in a column, which holds the pages it opened at and those that joined since.
const pageOf = (ayah: number) => Math.ceil(ayah / 2);

/** The reader's screen and the requests of the page, which the deeds act on as follow.ts and the text do. */
class Screen {
  lead: Lead = aside(false);
  page = 1;
  /** The ayah in the window of the text. */
  at = 1;
  text = true;
  column = false;
  /** The pages whose rows the column has. */
  rows = new Set([1]);
  /** Where the text is on its way to, by itself; undefined where it gets there at once. */
  glide?: number;
  glides = false;
  /** The one request on its way: whose it is, and where to. */
  way?: { by: "voice" | "jump" | "scroll"; page: number; asked: boolean; at?: number };
  voice?: { ayah: number; takes: boolean };
  hand = false;
  session = false;
  deeds: Deed[] = [];
  /** Hears each deed before it is done. */
  watch = (_deed: Deed) => {};

  sight: Sight = {
    text: true,
    shown: (page) => page === this.page,
    sees: (ayah) => this.text && ayah === this.at,
    holds: (ayah) => this.has(ayah),
  };

  has(ayah: number) {
    return this.text && (this.column ? this.rows.has(pageOf(ayah)) : pageOf(ayah) === this.page);
  }
  get inSight() {
    const { voice } = this;
    return !!voice && (this.text ? this.at === voice.ayah : pageOf(voice.ayah) === this.page);
  }

  tell(happening: Happening) {
    const [lead, deeds] = step(this.lead, happening, { ...this.sight, text: this.text });
    this.lead = lead;
    for (const deed of deeds) {
      this.watch(deed);
      this.deeds.push(deed);
      if (deed.type === "turn") this.way = { by: "voice", page: deed.page, asked: deed.asked };
      else if (deed.type === "reveal") {
        this.glide = deed.ayah;
        if (!this.glides) this.land();
      } else this.way = undefined;
    }
  }
  /** The text has come to where it was sent. */
  land() {
    if (this.glide === undefined) return;
    this.at = this.glide;
    this.glide = undefined;
    this.tell({ type: "rested" });
  }
  say(ayah: number, takes = true) {
    this.voice = { ayah, takes };
    this.tell({ type: "voice", page: pageOf(ayah), ayah, takes });
  }
  start(ayah: number) {
    this.hand = false;
    this.tell({ type: "started" });
    // It takes the place of the automatic scroll and the reader's own voice.
    if (this.session) this.occupy(false);
    this.say(ayah);
  }
  end() {
    this.voice = undefined;
    this.tell({ type: "ended" });
  }
  ask(by: "jump" | "scroll", page: number, at = page * 2 - 1) {
    this.tell({ type: "asked", by });
    this.way = { by, page, asked: by === "jump", at };
  }
  /** The text drawn at another place, as another page or another view does. */
  private redraw(at: number) {
    this.at = at;
    this.rows = new Set([pageOf(at)]);
    this.glide = undefined;
    this.hand = false;
    this.tell({ type: "gone" });
    this.tell({ type: "rows", anew: true });
  }
  arrive() {
    const { way } = this;
    this.way = undefined;
    if (!way) return;
    this.page = way.page;
    // A column that has the page stays, but for a jump (reader.tsx `arrived`).
    const stays = this.column && way.by !== "jump" && this.rows.has(way.page);
    if (this.text && !stays) this.redraw(way.at ?? way.page * 2 - 1);
    this.tell({ type: "settled", page: this.page });
  }
  fail() {
    const { way } = this;
    this.way = undefined;
    if (way)
      this.tell(way.by === "voice" ? { type: "failed" } : { type: "settled", page: this.page });
  }
  /** The column has the rows of another page. */
  join(page: number) {
    this.rows.add(page);
    this.tell({ type: "rows", anew: false });
  }
  take(chose?: number) {
    this.glide = undefined;
    this.hand = true;
    this.tell({ type: "took", chose: chose !== undefined });
    if (chose !== undefined) this.at = chose;
  }
  lift() {
    this.hand = false;
    this.tell({ type: "rested" });
  }
  occupy(on: boolean) {
    this.session = on;
    this.tell({ type: "session", on });
  }
  /** The pages show another way, which another session may begin or end with. */
  lay(text: boolean, column = false, session = this.session) {
    const was = this.text;
    this.text = text;
    this.column = text && column;
    if (text) this.redraw(this.page * 2 - 1);
    else if (was) {
      this.hand = false;
      this.glide = undefined;
      this.tell({ type: "gone" });
    }
    this.session = session;
    this.tell({ type: "laid", on: session });
  }
  done = () => this.deeds.splice(0);
}

const reciting = (ayah = 1) => {
  const screen = new Screen();
  screen.tell({ type: "settled", page: 1 });
  screen.start(ayah);
  screen.arrive();
  screen.done();
  return screen;
};

describe("who leads the page", () => {
  it("takes the text and the page along with the voice", () => {
    const screen = reciting();
    screen.say(2);
    expect(screen.done()).toEqual([{ type: "reveal", ayah: 2 }]);
    screen.say(3);
    expect(screen.done()).toEqual([{ type: "turn", page: 2, asked: false }]);
    screen.arrive();
    expect(screen.at).toBe(3);
  });

  it("goes to an ayah whose row comes late", () => {
    const screen = reciting();
    screen.say(3);
    // A column has the rows of the next page before the page has turned.
    screen.page = 2;
    screen.done();
    screen.tell({ type: "rows", anew: false });
    expect(screen.done()).toEqual([{ type: "reveal", ayah: 3 }]);
  });

  it("asks what is in sight once a page the reader asked for is here", () => {
    const screen = reciting();
    screen.text = false;
    screen.ask("jump", 3);
    screen.say(2);
    screen.arrive();
    expect(screen.lead.along).toBe(false);
    screen.say(3);
    expect(screen.done()).toEqual([]);
  });

  it("leaves the reader at the page they asked for, though the voice was with them there before", () => {
    const screen = reciting();
    screen.take();
    screen.say(3);
    screen.lift();
    expect(screen.done()).toEqual([{ type: "turn", page: 2, asked: false }]);
    screen.ask("jump", 1);
    screen.arrive();
    expect(screen.done()).toEqual([{ type: "abort" }]);
    expect(screen.lead.along).toBe(false);
  });

  it("lets the voice go on where a page asked for did not come", () => {
    const screen = reciting();
    screen.ask("jump", 3);
    screen.fail();
    screen.say(2);
    expect(screen.done()).toEqual([{ type: "reveal", ayah: 2 }]);
  });

  it("waits for the hand, and goes on if it has not left the ayah", () => {
    const screen = reciting();
    screen.take();
    screen.say(2);
    expect(screen.done()).toEqual([]);
    screen.lift();
    expect(screen.done()).toEqual([{ type: "reveal", ayah: 2 }]);
    screen.take();
    screen.at = 1;
    screen.say(3);
    screen.lift();
    expect(screen.done()).toEqual([]);
    expect(screen.lead.along).toBe(false);
  });

  it("drops the page and the ayah on their way when another session has the page", () => {
    const screen = reciting();
    screen.ask("jump", 3);
    screen.arrive();
    screen.done();
    screen.tell({ type: "returned" });
    expect(screen.done()).toEqual([{ type: "turn", page: 1, asked: true }]);
    screen.occupy(true);
    expect(screen.done()).toEqual([{ type: "abort" }]);
    screen.occupy(false);
    screen.tell({ type: "rows", anew: false });
    expect(screen.done()).toEqual([]);
  });

  it("drops them too when the pages show another way with it, but not what is asked for in it", () => {
    const screen = reciting();
    screen.ask("jump", 3);
    screen.arrive();
    screen.tell({ type: "returned" });
    screen.done();
    screen.lay(false, false, true);
    expect(screen.done()).toEqual([{ type: "abort" }]);
    // As in the tafsir, which the voice does not turn but the way back does.
    screen.tell({ type: "returned" });
    screen.lay(false);
    expect(screen.done()).toEqual([{ type: "turn", page: 1, asked: true }]);
  });

  it("leads back to where the voice has gone since, in another session too", () => {
    const screen = reciting();
    screen.ask("jump", 3);
    screen.arrive();
    screen.occupy(true);
    screen.tell({ type: "returned" });
    screen.done();
    screen.say(3);
    expect(screen.done()).toEqual([{ type: "turn", page: 2, asked: true }]);
  });

  it("goes on to the ayah of the way back after a hand that held the text before its page is here", () => {
    const screen = reciting();
    screen.column = true;
    screen.glides = true;
    screen.join(2);
    screen.start(3);
    screen.take();
    screen.done();
    screen.lift();
    expect(screen.done()).toEqual([{ type: "reveal", ayah: 3 }]);
  });

  it("leaves the reader at the ayah they chose while the text was on its way to the voice", () => {
    const screen = reciting();
    screen.glides = true;
    screen.say(2);
    screen.take(1);
    screen.done();
    screen.lift();
    screen.say(3);
    expect(screen.done()).toEqual([]);
    expect(screen.lead.along).toBe(false);
  });

  it("does not go where a sleep timer takes the silent voice", () => {
    const screen = reciting(2);
    screen.say(1, false);
    expect(screen.done()).toEqual([]);
    expect(screen.lead.along).toBe(false);
  });

  it("stays where the reader is when the pages show another way, and goes along where they did", () => {
    const away = reciting(2);
    away.take();
    away.at = 1;
    away.lift();
    away.lay(true);
    expect(away.done()).toEqual([]);
    expect(away.lead.along).toBe(false);
    const along = reciting(2);
    along.lay(true);
    expect(along.at).toBe(2);
  });
});

/** Numbers that are the same each time for one [seed] (mulberry32). */
function chance(seed: number) {
  let a = seed;
  return (below: number) => {
    a = (a + 0x6d2b79f5) | 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return Math.floor((((t ^ (t >>> 14)) >>> 0) / 4294967296) * below);
  };
}

describe("whatever happens, in any order", () => {
  /** One reader's visit of [seed], checked after each step. */
  function visit(seed: number) {
    const roll = chance(seed);
    const screen = new Screen();
    screen.glides = roll(2) > 0;
    const story: string[] = [];
    const check = (what: string, holds: boolean) => {
      if (!holds)
        throw new Error(
          `${what}; seed ${seed}: ${story.join(", ")}\n${JSON.stringify(screen.lead)}`,
        );
    };
    // Told from the screen alone: the last ayah the reader saw being recited, and whether they have left the voice.
    let together: number | undefined;
    let left = false;
    const settles = (jump = false) => {
      if (screen.hand || screen.session || (screen.way && screen.way.by !== "voice")) return;
      if (screen.inSight) left = false;
      else if (jump || !(screen.text && screen.at === together)) left = true;
    };
    screen.watch = (deed) => {
      if (deed.type !== "turn" && deed.type !== "reveal") return;
      const asked = deed.type === "turn" ? deed.asked : false;
      check(`${deed.type} against a reader who left`, !left || asked || screen.inSight);
      check(`${deed.type} under the hand`, !screen.hand || asked);
      check(`${deed.type} in another session`, !screen.session || asked);
      check(
        `${deed.type} in place of the reader's page`,
        asked || !screen.way || screen.way.by === "voice",
      );
    };
    const acts: Record<string, () => void> = {
      start: () => {
        left = false;
        screen.start(1 + roll(6));
      },
      voice: () => {
        if (screen.voice) screen.say(1 + (screen.voice.ayah % 6), roll(5) > 0);
      },
      pause: () => {
        if (screen.voice) screen.say(screen.voice.ayah, roll(2) > 0);
      },
      end: () => roll(4) === 0 && screen.end(),
      back: () => {
        if (!screen.voice || screen.lead.along) return;
        left = false;
        screen.hand = false;
        screen.tell({ type: "returned" });
      },
      jump: () => screen.ask("jump", 1 + roll(3)),
      scroll: () => {
        // One that comes to rest does not take the place of a page the reader asked for (reader.tsx `scrolledTo`).
        if (screen.way?.asked) return;
        // The column tells the page of what it shows.
        if (screen.column) screen.ask("scroll", pageOf(screen.at), screen.at);
        else screen.ask("scroll", 1 + roll(3));
      },
      arrive: () => {
        const by = screen.way?.by;
        if (!by) return;
        screen.arrive();
        if (by !== "voice") settles(by === "jump");
      },
      fail: () => {
        const by = screen.way?.by;
        screen.fail();
        if (by) settles();
      },
      take: () => screen.text && screen.take(),
      choose: () => {
        if (!screen.text) return;
        screen.take(screen.page * 2 - roll(2));
        // They asked for that ayah, and no more for the one of before.
        if (screen.voice) together = undefined;
      },
      move: () => {
        if (!screen.hand) return;
        const pages = screen.column ? [...screen.rows] : [screen.page];
        screen.at = (pages[roll(pages.length)] ?? 1) * 2 - roll(2);
      },
      land: () => screen.land(),
      join: () => screen.column && screen.join(1 + roll(3)),
      lift: () => {
        if (!screen.hand) return;
        // Whether they left is known before the text is told to go anywhere.
        screen.hand = false;
        if (!screen.way?.asked) settles();
        screen.lift();
      },
      session: () => screen.occupy(!screen.session),
      lay: () => {
        // What the hand has left is not known any more: only what is in sight then counts.
        if (screen.hand && !screen.way?.asked) left = true;
        const another = roll(3) === 0;
        screen.lay(roll(3) > 0, roll(2) > 0, screen.session !== another);
      },
    };
    const names = Object.keys(acts);
    for (let i = 0; i < 40; i++) {
      const name = names[roll(names.length)] ?? "";
      story.push(name);
      const busy = screen.session;
      const lands = name === "arrive" && screen.way?.by === "voice";
      acts[name]?.();
      const { lead, way } = screen;
      if (screen.inSight) {
        // What a moving hand only passes is no place where they were together; where they are when the voice
        // moves, its page comes or another session begins is.
        const met = name === "voice" || name === "session" || lands;
        if (!screen.hand || met) together = screen.voice?.ayah;
        // Wherever the two meet the page follows again.
        if (met || (!screen.hand && way?.by !== "jump")) left = false;
      }
      check("the hand is not let go of", lead.hand === screen.hand);
      check("the session is not let go of", lead.session === screen.session);
      check("the reader's page is not let go of", lead.asked === (!!way && way.by !== "voice"));
      check("a page comes that was called off", (way?.by === "voice") === !!lead.turn);
      check(
        "a page comes for the voice in another session",
        !screen.session || !lead.turn || lead.turn.asked,
      );
      if (screen.session && !busy) check("a page comes that another session replaced", !lead.turn);
      check("a page comes that is another", !lead.turn || lead.turn.page === way?.page);
      const idle = !screen.hand && !screen.session && !way && screen.glide === undefined;
      check(
        "the reader goes along with a voice out of sight",
        !screen.voice || !idle || lead.along === screen.inSight,
      );
    }
  }

  it("keeps a reader who left where they are, and every owner lets go", () => {
    for (let seed = 1; seed <= 5000; seed++) visit(seed);
  });
});
