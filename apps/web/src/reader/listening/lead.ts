/**
 * Who leads the page while a recitation runs, as one step: what is known ([Lead]), what happened ([Happening]) and what
 * is on screen then ([Sight]) give what is known next and what is to be done ([Deed]). follow.ts tells it what happens
 * and does what it says; no other code decides whether the page or the text goes to the voice.
 *
 * The page has one owner at a time, and what the voice wants waits for its turn:
 * 1. a place the reader asked for, from the moment they ask until it has arrived or failed (`asked`). The way back and a
 *    recitation started elsewhere are asked for too, and lead to the voice (`turn.asked`);
 * 2. another session, the automatic scroll or the reader's own voice, and the tafsir, which the voice never turns
 *    (`session`);
 * 3. the reader's hand while it moves the text (`hand`);
 * 4. the recitation.
 * Whenever one of the first three lets go, what is in sight decides whether the reader still goes along.
 */
export interface Lead {
  /** Where the voice is; none before its page is known and after its end. */
  voice?: { page: number; ayah: number };
  /** Its last move was heard or asked for: a paused one that the voice made by itself takes nobody along. */
  takes: boolean;
  /** The reader goes along with the voice. While a recitation is docked the way back shows whenever they do not. */
  along: boolean;
  asked: boolean;
  session: boolean;
  hand: boolean;
  /** The page the voice is turning to. */
  turn?: { page: number; asked: boolean };
  /** The text has still to go to the ayah of the voice: its row may be on its way. */
  due: boolean;
  /**
   * The ayah at which the reader and the voice were last together in the text: a hand that has not left it by the time
   * it lets go has not left the voice, which went on in the meantime.
   */
  met?: number;
  /** The reader started a recitation whose place is not known yet. */
  starting: boolean;
  /** The page on screen. */
  page?: number;
}

export type Happening =
  /** The reader started a recitation, or asked for the way back to it. */
  | { type: "started" | "returned" }
  /** The voice is at an ayah: a new one, or the same one, paused or going on. */
  | { type: "voice"; page: number; ayah: number; takes: boolean }
  | { type: "ended" }
  /** The reader asked for a page (a jump), or scrolled to one: in place of what was on its way. */
  | { type: "asked"; by: "jump" | "scroll" }
  /** No request is under way any more, and [page] is on screen. */
  | { type: "settled"; page: number }
  /** The page the voice was turning to could not be loaded. */
  | { type: "failed" }
  /** The reader's hand moves the text, or sends it to an ayah they [chose]. */
  | { type: "took"; chose?: boolean }
  /** The hand lets the text rest; one that moved by itself comes to rest too. */
  | { type: "rested" }
  /** Another session has the page, or has it no longer; the pages may show another way with it (`laid`). */
  | { type: "session" | "laid"; on: boolean }
  /** Rows of the text appeared, in one that was drawn [anew] or not. */
  | { type: "rows"; anew: boolean }
  /** The text is gone, and the hand with it. */
  | { type: "gone" };

export interface Sight {
  /** The text is on screen, whose pages are longer than the window; every ayah of another page is in sight. */
  text: boolean;
  shown: (page: number) => boolean;
  sees: (ayah: number) => boolean;
  /** Whether the text has the row of an ayah, in the window or not. */
  holds: (ayah: number) => boolean;
}

export type Deed =
  /** Ask for the page of the voice, in place of one asked for before. */
  | { type: "turn"; page: number; asked: boolean }
  /** The page asked for does not come any more. */
  | { type: "abort" }
  /** The reader would rather stay than have the page they asked for. */
  | { type: "stay" }
  | { type: "reveal"; ayah: number };

export const aside = (session: boolean): Lead => ({
  takes: false,
  along: false,
  asked: false,
  session,
  hand: false,
  due: false,
  starting: false,
});

export function step(before: Lead, happening: Happening, sight: Sight): [Lead, Deed[]] {
  const lead = { ...before };
  const deeds: Deed[] = [];

  /** Whether the voice is where the reader can see it. */
  const near = () => {
    if (!lead.voice) return false;
    const { page, ayah } = lead.voice;
    const sees = sight.text ? sight.sees(ayah) : sight.shown(page);
    if (sees) lead.met = ayah;
    return sees;
  };
  /** The voice asks for nothing any more. */
  const drop = () => {
    if (lead.turn) deeds.push({ type: "abort" });
    lead.turn = undefined;
    lead.due = false;
  };
  const reveal = () => {
    if (!lead.due || !lead.voice || lead.hand || lead.asked || lead.session) return;
    if (!sight.holds(lead.voice.ayah)) return;
    lead.due = false;
    deeds.push({ type: "reveal", ayah: lead.voice.ayah });
  };
  /** The page and the text go to the voice, for the reader who [asked] or goes along. */
  const pursue = (asked: boolean) => {
    if (!lead.voice) return;
    const { page } = lead.voice;
    lead.along = true;
    if (sight.shown(page)) {
      near();
      drop();
      if (lead.asked) deeds.push({ type: "stay" });
    } else if (lead.turn?.page !== page || lead.turn.asked !== asked) {
      lead.turn = { page, asked };
      deeds.push({ type: "turn", page, asked });
    }
    lead.asked = false;
    lead.due = sight.text && !lead.session;
    // The text of another session does not go to the ayah.
    if (lead.session && !lead.turn) lead.along = near();
    reveal();
  };
  /** The page stays as it is: the reader goes along where the voice is in sight. */
  const rest = () => {
    drop();
    lead.along = near();
  };
  /** An owner has let go. */
  const meet = () => {
    if (!lead.voice || lead.hand || lead.asked) return;
    const stayed = lead.along && lead.takes && !lead.session && sight.text;
    if (!near() && stayed && lead.met !== undefined && sight.sees(lead.met)) pursue(false);
    else rest();
  };

  switch (happening.type) {
    case "started":
      lead.voice = undefined;
      lead.met = undefined;
      lead.starting = true;
      lead.along = true;
      lead.hand = false;
      break;
    case "returned":
      lead.hand = false;
      pursue(true);
      break;
    case "voice": {
      const { page, ayah, takes } = happening;
      const moved = lead.voice?.page !== page || lead.voice.ayah !== ayah;
      // Paused or going on at its ayah, the voice asks for nothing new.
      lead.takes = takes || (!moved && lead.takes);
      if (!moved) break;
      lead.voice = { page, ayah };
      // The way back leads to the voice, wherever it has gone since.
      const asked = lead.turn?.asked || (lead.starting && !lead.session);
      lead.starting = false;
      if (asked) pursue(true);
      else if (lead.asked || lead.session) lead.along = near();
      else if (lead.hand) near();
      else if (takes && (near() || lead.along)) pursue(false);
      else rest();
      break;
    }
    case "ended":
      lead.voice = undefined;
      lead.met = undefined;
      drop();
      break;
    case "asked":
      drop();
      lead.asked = true;
      // Where they asked to be, also beside the ayah of before, only the voice itself takes them along.
      if (happening.by === "jump") lead.met = undefined;
      lead.starting = false;
      break;
    case "settled": {
      const { page } = happening;
      const turned = lead.turn?.page === page;
      const other = lead.asked || lead.page !== page;
      lead.page = page;
      if (turned) {
        lead.turn = undefined;
        const met = near();
        if (lead.session) lead.along = met;
        reveal();
      } else if (!lead.turn) {
        lead.asked = false;
        if (other) meet();
      }
      break;
    }
    case "failed":
      lead.turn = undefined;
      rest();
      break;
    case "took":
      if (!lead.hand) near();
      lead.hand = true;
      if (happening.chose) {
        // As with a page they ask for: beside the ayah of before too, only the voice itself takes them along.
        lead.met = undefined;
        drop();
      } else if (lead.turn?.asked) {
        // On its way to the voice already, the text goes there once the hand lets go.
        lead.due = sight.text && !lead.session;
      } else if (lead.turn) {
        deeds.push({ type: "abort" });
        lead.turn = undefined;
      }
      break;
    case "rested": {
      const held = lead.hand;
      lead.hand = false;
      if (lead.turn?.asked) reveal();
      else if (held && !lead.session && !lead.asked) meet();
      else {
        const met = near();
        // It may have come to rest where the voice was.
        if (!lead.session && !lead.asked && !lead.turn && !lead.due) lead.along = met;
      }
      break;
    }
    case "session":
    case "laid": {
      const { on } = happening;
      const before = lead.session;
      lead.session = on;
      if (on && !before) rest();
      // What the reader asked for decides once it is here.
      else if (lead.asked || !lead.voice) near();
      else if (lead.turn?.asked) lead.due = sight.text && !on;
      else if (before && !on) meet();
      else if (happening.type === "session") break;
      else if (lead.along && !on && (lead.takes || sight.shown(lead.voice.page))) {
        drop();
        pursue(false);
      } else rest();
      break;
    }
    case "rows":
      if (happening.anew && !lead.asked && !lead.session && !lead.hand) {
        lead.along ||= near();
        lead.due = lead.along;
      }
      reveal();
      break;
    case "gone":
      // Where the hand has left the reader is not known: what is drawn in its place says so.
      if (lead.hand && !lead.turn?.asked) lead.along = false;
      lead.hand = false;
      break;
  }
  return [lead, deeds];
}
