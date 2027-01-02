/**
 * One run of the sync: every space is put in order, the server is asked, its answers are written, and again until
 * neither side has anything new (docs/internals/sync.md).
 */
import { syncVersion } from "@/lib/quran";
import { server } from "./present";
import {
  AccountError,
  dropSyncToken,
  endSession,
  heldSyncToken,
  reachSlowly,
  syncToken,
  type Trouble,
} from "./session";
import type { Asked, Space } from "./spaces";

/** Sends the parts of a request and gives back the answers to them, each as JSON. */
export type Send = (parts: string[]) => Promise<string[]>;

/**
 * More than the largest account needs (30,000 rows of a space, 200 or more at a time), so that a store and a server that
 * never agree do not keep each other busy for ever.
 */
const mostRounds = 400;

/**
 * Keeps [user]'s [spaces] and their account the same. With [onlyWaiting] nothing is asked unless something here is not
 * there yet, and the answer is false. Throws [AccountError] for what the server refuses; what was not answered is sent
 * again the next time. A space it has no room for still gets what is new there, and does not hold up the others.
 */
export async function exchange(
  spaces: Space[],
  user: string,
  send: Send,
  onlyWaiting = false,
): Promise<boolean> {
  let left = spaces;
  const refused = new Map<Space, string>();
  for (let round = 0; left.length && round < mostRounds; round++) {
    const asked: [Space, Asked][] = [];
    for (const space of left) asked.push([space, await space.prepare(user, refused.has(space))]);
    if (onlyWaiting && round === 0 && !asked.some(([, { pending }]) => pending)) return false;
    const answers = await send(asked.map(([, { request }]) => request));
    const again: Space[] = [];
    for (const [i, [space, request]] of asked.entries()) {
      const answer = answers[i];
      if (answer === undefined) throw new AccountError("failed");
      const { more, waits, limit } = await space.apply(user, request, answer);
      if (limit) refused.set(space, limit);
      if (more || (waits && !refused.has(space))) again.push(space);
    }
    left = again;
  }
  // Two that never agree: what is here may not be there, and signing out must not take it for sent.
  if (left.length) throw new AccountError("failed");
  const [limit] = refused.values();
  if (limit) throw new AccountError(limit === "full" ? "full" : "failed");
  return true;
}

const refusals: Partial<Record<string, Trouble>> = {
  "signed-out": "signed-out",
  outdated: "outdated",
};

const endpoint = `${server?.cloud}/api/mutation`;
const bodyOf = (parts: string[]) =>
  `{"path":"sync:exchange","format":"json","args":{"format":${syncVersion()},"spaces":[${parts.join(",")}]}}`;
const requestOf = (body: string, token: string) => ({
  method: "POST",
  headers: { "Content-Type": "application/json", Authorization: `Bearer ${token}` },
  body,
  // The page may be left meanwhile. A browser takes no more than 64 KB along.
  keepalive: body.length < 20_000,
});

/**
 * In characters, of all that is stored for the sync. Reading it holds up the page that comes next: at this size for about
 * a tenth of a second on a slow phone.
 */
const mostAtOnce = 200_000;

/**
 * What a closing page still sends of [user]'s [spaces]. Nobody reads the answer: the push stays in the state, as one
 * whose answer was lost, so the next sync sends the same again and the server takes it once. Without that it would be
 * another push, and what was read since would count twice.
 *
 * Whatever does not go at once (a large account, a token to be asked for, a long body, a refusal) goes with the next
 * sync, as ever. So does all of it once it is no longer [inTime], for another tab may then be at the same state.
 */
export function sendLast(
  spaces: Space[],
  user: string,
  session: string,
  inTime: () => boolean,
): boolean {
  const token = heldSyncToken(session);
  const size = spaces.reduce((sum, space) => sum + (space.size?.() ?? 0), 0);
  if (!token || size > mostAtOnce) return false;
  const pushes = spaces.flatMap((space) => space.prepareLast?.(user) ?? []);
  const request = requestOf(bodyOf(pushes.map(({ request }) => request)), token);
  if (!pushes.length || !request.keepalive || !inTime()) return false;
  for (const { store } of pushes) store();
  fetch(endpoint, { ...request, credentials: "omit" }).catch(() => {});
  return true;
}

/** [Send] over Convex's HTTP API, for the session [session]. */
export function sender(session: string): Send {
  async function post(parts: string[]) {
    const body = bodyOf(parts);
    const token = await syncToken(session);
    const response = await reachSlowly(endpoint, requestOf(body, token), session);
    if (response.status === 401) throw new AccountError("signed-out");
    if (!response.ok) throw new AccountError("failed");
    const { status, value, errorData } = JSON.parse(response.text);
    if (status !== "success") throw new AccountError(refusals[errorData] ?? "failed");
    const answers: unknown[] = JSON.parse(value);
    return answers.map((answer) => JSON.stringify(answer));
  }
  return async (parts) => {
    try {
      return await post(parts);
    } catch (error) {
      if (!(error instanceof AccountError) || error.trouble !== "signed-out") throw error;
      // The token of the hour may have been refused where the session is still good: once more with a new one.
      dropSyncToken();
      try {
        return await post(parts);
      } catch (error) {
        if (error instanceof AccountError && error.trouble === "signed-out") endSession(session);
        throw error;
      }
    }
  };
}
