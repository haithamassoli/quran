/**
 * Most syncs find nothing to do, on either side. To find that out, a space reads every row, encodes it and compares it
 * with the state, on the main thread and twice. What it finds depends on nothing but the texts it reads, so a tab keeps
 * the texts there was nothing to send in: while they are the same to the letter, there still is nothing.
 *
 * Only this tab knows of it. Each visit begins with reading all of it, whatever an earlier one had found.
 */
type Get = (key: string) => string | null;

/** Reads through [get] and keeps what was read: what a space depends on is what it asked for, so no list can lack it. */
export function traced(get: Get) {
  const texts = new Map<string, string | null>();
  function read(key: string) {
    const text = get(key);
    texts.set(key, text);
    return text;
  }
  return { texts, get: read };
}

/** What a space was when it had met the account of [user] and nothing in it was to be sent. */
export interface Agreed {
  user: string;
  /** What the server is asked with from there: no push, only how far the space has come. */
  request: string;
  texts: Map<string, string | null>;
}

/** What to ask the server with if all that [get] gives is as it was [agreed] on; otherwise the space is to be read. */
export function stillAgreed(agreed: Agreed | undefined, user: string, get: Get) {
  if (agreed?.user !== user) return undefined;
  for (const [key, text] of agreed.texts) if (get(key) !== text) return undefined;
  return agreed.request;
}

/** Whether the [answer] to a [request] that sent nothing has nothing either: no row, no refusal, nothing further on. */
export function saysNothing(request: string, answer: string) {
  const asked = JSON.parse(request);
  const { space, cursor, epoch, accepted, rows, more, restart, limit, ...others } =
    JSON.parse(answer);
  return (
    !asked.push &&
    space === asked.space &&
    cursor === asked.cursor &&
    (epoch ?? null) === (asked.epoch ?? null) &&
    Array.isArray(rows) &&
    rows.length === 0 &&
    Object.keys(accepted ?? {}).length === 0 &&
    !more &&
    !restart &&
    !limit &&
    Object.keys(others).length === 0
  );
}
