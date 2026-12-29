import betterAuth from "@convex-dev/better-auth/test";
import { convexTest } from "convex-test";
import { afterEach, beforeEach, expect, it, vi } from "vitest";
import { api, components, internal } from "../convex/_generated/api";
import schema from "../convex/schema";

// The real functions over a database in memory. What the apps make of the answers is tested in shared/core and beside
// each app, against doubles of this server: a rule changed here has to change there.

const modules = import.meta.glob("../convex/**/*.ts");

function server() {
  const t = convexTest(schema, modules);
  betterAuth.register(t);
  return t;
}
type Server = ReturnType<typeof server>;

beforeEach(() => vi.useFakeTimers({ toFake: ["setTimeout", "clearTimeout"] }));
afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
  vi.unstubAllEnvs();
});

interface Change {
  key: string;
  base: number;
  value?: string;
}
interface Answer {
  accepted: Record<string, number>;
  rows: { key: string; rev: number; value: string | null }[];
  cursor: number;
  more: boolean;
  epoch?: string;
  restart?: boolean;
  limit?: string;
}
type Asked = { cursor?: number; epoch?: string; push?: { id: string; rows: Change[] } };

/** A device of [user], which asks for the notes alone. */
const device =
  (t: Server, user = "reader", name = "phone", format = 1) =>
  async ({ cursor = 0, epoch, push }: Asked = {}): Promise<Answer> => {
    const spaces = [
      { space: "library" as const, cursor, epoch, push: push && { ...push, device: name } },
    ];
    const text = await t
      .withIdentity({ subject: user })
      .mutation(api.sync.exchange, { format, spaces });
    return JSON.parse(text)[0];
  };
const star = (key: string, base = 0, value: string | undefined = "{}"): Change => ({
  key,
  base,
  value,
});

it("takes a change only from the row as it is, and gives back the row that is there", async () => {
  const t = server();
  const [phone, tablet] = [device(t), device(t, "reader", "tablet")];
  const first = await phone({ push: { id: "a", rows: [star("star/1:1", 0, "1")] } });
  expect(first.accepted).toEqual({ "star/1:1": 1 });
  const other = await tablet({ push: { id: "b", rows: [star("star/1:1", 0, "2")] } });
  expect(other).toMatchObject({
    accepted: {},
    rows: [{ key: "star/1:1", rev: 1, value: "1" }],
    epoch: first.epoch,
  });
  // Deleted: the others have to learn of it.
  const { epoch } = first;
  await tablet({ cursor: 1, epoch, push: { id: "c", rows: [{ key: "star/1:1", base: 1 }] } });
  const { rows, cursor } = await phone({ cursor: 1, epoch });
  expect({ rows, cursor }).toEqual({ rows: [{ key: "star/1:1", rev: 2, value: null }], cursor: 2 });
  expect((await device(t, "another")()).rows).toEqual([]);
});

it("answers the last push of a device the same again, whatever the others pushed since", async () => {
  const t = server();
  const [phone, tablet] = [device(t), device(t, "reader", "tablet")];
  const push = { id: "a", rows: [star("star/1:1")] };
  const { accepted } = await phone({ push });
  for (let i = 0; i < 60; i++) await tablet({ push: { id: `t${i}`, rows: [star(`star/2:${i}`)] } });
  expect((await phone({ push })).accepted).toEqual(accepted);
  expect(await t.run((ctx) => ctx.db.query("receipts").collect())).toHaveLength(2);
});

it("gives the rows in parts, and each once", async () => {
  const t = server();
  const phone = device(t);
  const value = "x".repeat(200_000);
  for (let i = 0; i < 5; i++)
    await phone({ push: { id: `${i}`, rows: [star(`note/${i}`, 0, value)] } });
  const tablet = device(t, "reader", "tablet");
  const keys: string[] = [];
  let answer = await tablet();
  expect(answer.more).toBe(true);
  for (; ; answer = await tablet({ cursor: answer.cursor, epoch: answer.epoch })) {
    keys.push(...answer.rows.map(({ key }) => key));
    if (!answer.more) break;
  }
  expect(keys).toEqual([0, 1, 2, 3, 4].map((i) => `note/${i}`));
});

it("refuses what is over a limit whole, and the rest of the request goes on", async () => {
  const t = server();
  const phone = device(t);
  const long = star("note/1:1", 0, "x".repeat(300_001));
  const refused = await phone({ push: { id: "a", rows: [star("star/1:1"), long] } });
  expect(refused).toMatchObject({ accepted: {}, rows: [], limit: "too-large" });
  expect((await phone()).rows).toEqual([]);

  const { epoch } = await phone({ push: { id: "b", rows: [star("star/1:1")] } });
  await t.run(async (ctx) => {
    for (const head of await ctx.db.query("heads").collect())
      await ctx.db.patch("heads", head._id, { rows: 30_000 });
  });
  const more = { id: "c", rows: [star("star/1:2"), star("star/1:1", 1, "new")] };
  expect(await phone({ cursor: 1, epoch, push: more })).toMatchObject({
    accepted: {},
    limit: "full",
  });
  // Taking away is the way back.
  const less = await phone({
    cursor: 1,
    epoch,
    push: { id: "d", rows: [{ key: "star/1:1", base: 1 }] },
  });
  expect(less.accepted).toEqual({ "star/1:1": 2 });
});

it("asks an app that is older than the data to be updated", async () => {
  const t = server();
  await device(t, "reader", "phone", 2)({ push: { id: "a", rows: [star("star/1:1")] } });
  await expect(device(t)()).rejects.toThrow("outdated");
  await expect(t.mutation(api.sync.exchange, { format: 1, spaces: [] })).rejects.toThrow(
    "signed-out",
  );
});

it("deletes all of an account, begins it anew only once its last token ended, and tells its devices", async () => {
  const t = server();
  const phone = device(t);
  const value = "x".repeat(290_000);
  // More than one function may delete.
  for (let i = 0; i < 20; i++)
    await phone({ push: { id: `${i}`, rows: [star(`note/${i}`, 0, value)] } });
  const { epoch } = await phone({ cursor: 20, epoch: (await phone()).epoch });
  await t.mutation(internal.account.wipe, { user: "reader" });
  await expect(phone({ push: { id: "z", rows: [star("star/1:1")] } })).rejects.toThrow(
    "signed-out",
  );
  await t.finishAllScheduledFunctions(vi.runAllTimers);
  const left = await t.run(async (ctx) => [
    ...(await ctx.db.query("rows").collect()),
    ...(await ctx.db.query("heads").collect()),
    ...(await ctx.db.query("receipts").collect()),
    ...(await ctx.db.query("leavers").collect()),
  ]);
  expect(left).toEqual([]);
  // A device that kept up with what is gone.
  expect(await phone({ cursor: 20, epoch })).toMatchObject({
    restart: true,
    more: true,
    cursor: 0,
  });
  const anew = await phone({ push: { id: "z", rows: [star("star/1:1")] } });
  expect(anew.accepted).toEqual({ "star/1:1": 1 });
  expect(await phone({ cursor: 20, epoch })).toMatchObject({ restart: true, epoch: anew.epoch });
});

const post = (t: Server, path: string, body: object, session?: string) =>
  t.fetch(path, {
    method: "POST",
    headers: {
      "content-type": "application/json",
      ...(session && { authorization: `Bearer ${session}` }),
    },
    body: JSON.stringify(body),
  });
const providers = async (t: Server, session: string): Promise<{ accountId: string }[]> =>
  (
    await t.fetch("/api/auth/list-accounts", { headers: { authorization: `Bearer ${session}` } })
  ).json();

it("keeps neither the reader's picture nor a token that holds it", async () => {
  const t = server();
  const part = (value: object) => btoa(JSON.stringify(value)).replaceAll("=", "");
  const seconds = Math.floor(Date.now() / 1000);
  const google = {
    sub: "g1",
    name: "Reader",
    email: "reader@quran.test",
    email_verified: true,
    picture: "https://pictures.test/reader",
    iss: "https://accounts.google.com",
    aud: "google",
    iat: seconds,
    exp: seconds + 600,
  };
  const begun = await post(t, "/api/auth/sign-in/social", {
    provider: "google",
    callbackURL: "https://quran.test/?account=in",
  });
  const state = new URL((await begun.json()).url).searchParams.get("state");
  vi.stubGlobal("fetch", async () =>
    Response.json({
      access_token: "access",
      id_token: `${part({ alg: "none" })}.${part(google)}.x`,
      token_type: "Bearer",
    }),
  );
  const back = await t.fetch(`/api/auth/callback/google?code=c&state=${state}`);
  vi.unstubAllGlobals();
  expect(back.headers.get("location")).toContain("ott=");

  const kept = async (model: "user" | "account") =>
    (
      await t.query(components.betterAuth.adapter.findMany, {
        model,
        paginationOpts: { cursor: null, numItems: 9 },
      })
    ).page;
  const [users, accounts] = [await kept("user"), await kept("account")];
  expect(users).toMatchObject([{ name: "Reader" }]);
  expect(accounts).toMatchObject([{ accountId: "g1" }]);
  expect(JSON.stringify([users, accounts])).not.toMatch(/pictures\.test|access"|id_token/);
  expect(accounts[0].idToken ?? null).toBeNull();
});

it("adds a provider only for who holds the sessions of both accounts, and only an empty one", async () => {
  const t = server();
  const mine = await t.mutation(internal.testing.session, { name: "mine" });
  const empty = await t.mutation(internal.testing.session, { name: "empty" });
  // An address that would add whoever signs in there.
  const address = await post(t, "/api/auth/link-social", { provider: "google" }, mine);
  expect(address.status).toBe(400);
  expect((await post(t, "/api/auth/join-account", { token: empty })).status).toBe(401);
  expect((await post(t, "/api/auth/join-account", { token: "made-up" }, mine)).status).toBe(400);

  expect((await post(t, "/api/auth/join-account", { token: empty }, mine)).status).toBe(200);
  expect((await providers(t, mine)).map(({ accountId }) => accountId)).toEqual(["mine", "empty"]);
  expect((await post(t, "/api/auth/join-account", { token: mine }, empty)).status).toBe(401);

  const full = await t.mutation(internal.testing.session, { name: "full" });
  const claims = await t.fetch("/api/auth/get-session", {
    headers: { authorization: `Bearer ${full}` },
  });
  const { user } = await claims.json();
  await device(t, user.id)({ push: { id: "a", rows: [star("star/1:1")] } });
  expect((await post(t, "/api/auth/join-account", { token: full }, mine)).status).toBe(409);
  expect(await providers(t, mine)).toHaveLength(2);
  expect((await device(t, user.id)()).rows).toHaveLength(1);
});

it("gives a phone its session once, for the secret it began with, and keeps nothing for a made-up token", async () => {
  const t = server();
  const secret = "secret-of-the-app";
  const digest = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(secret));
  const challenge = Buffer.from(digest).toString("base64url");
  const back = async (ott: string) => {
    const page = await t.fetch(`/phone/return?scheme=aywabayan&challenge=${challenge}&ott=${ott}`);
    return /signed-in\?([^"]*)"/.exec(await page.text())?.[1];
  };
  expect(await back("made-up")).toBe("error=refused");
  expect(await t.run((ctx) => ctx.db.query("returns").collect())).toEqual([]);

  const session = await t.mutation(internal.testing.session, { name: "mine" });
  const claim = async (secret: string) => {
    const ott = await t.mutation(internal.testing.oneTimeToken, { session });
    const code = (await back(ott))?.replace("code=", "");
    return { code, answer: await post(t, "/phone/session", { code, secret }) };
  };
  expect((await claim("another secret")).answer.status).toBe(401);
  const { code, answer } = await claim(secret);
  expect((await answer.json()).token).toBe(session);
  expect((await post(t, "/phone/session", { code, secret })).status).toBe(401);
});

// The reminders of the site (push.ts).

const browser = "https://fcm.googleapis.com/fcm/send/one";
const browsers = (t: Server) => t.run((ctx) => ctx.db.query("browsers").collect());

/** The pair of keys the server signs with, as scripts/vapid-keys.mjs makes them. */
async function keys() {
  const pair = await crypto.subtle.generateKey({ name: "ECDSA", namedCurve: "P-256" }, true, [
    "sign",
    "verify",
  ]);
  const raw = Buffer.from(await crypto.subtle.exportKey("raw", pair.publicKey)).toString(
    "base64url",
  );
  vi.stubEnv("VAPID_PUBLIC_KEY", raw);
  const { d } = await crypto.subtle.exportKey("jwk", pair.privateKey);
  vi.stubEnv("VAPID_PRIVATE_KEY", d);
  return { publicKey: pair.publicKey, raw };
}

/** Lets [ms] go by, with the functions due in it and the action the last of them starts. */
async function pass(t: Server, ms: number) {
  for (const time of [ms, 1]) {
    await vi.advanceTimersByTimeAsync(time);
    await t.finishInProgressScheduledFunctions();
  }
}

/** What reaches the push services, each answering with the next of [statuses] and then with 201. */
function pushServices(...statuses: number[]) {
  const sent: { endpoint: string; headers: Record<string, string>; body?: unknown }[] = [];
  vi.stubGlobal("fetch", async (endpoint: string, { headers, body }: RequestInit) => {
    sent.push({ endpoint, headers: headers as Record<string, string>, body });
    return new Response(null, { status: statuses.shift() ?? 201 });
  });
  return sent;
}

it("wakes a browser at each of its times, with a permit its push service can check and nothing to read", async () => {
  vi.useFakeTimers({ now: 1_800_000_000_000 });
  const { publicKey, raw } = await keys();
  const sent = pushServices(503);
  const t = server();
  const now = Date.now();
  const clock = await t.mutation(api.push.plan, {
    endpoint: browser,
    times: [now + 120_000, now + 60_000, now + 59_000, now - 1],
  });
  expect(clock).toBe(now);
  expect((await browsers(t))[0]?.times).toEqual([now + 60_000, now + 120_000]);

  await pass(t, 60_000);
  expect(sent).toHaveLength(1);
  // The service was down: once more, while the next time waits as before.
  expect((await browsers(t))[0]?.times).toEqual([now + 120_000]);
  await pass(t, 30_000);
  expect(sent).toHaveLength(2);
  await pass(t, 30_000);
  expect(sent).toHaveLength(3);
  expect(await browsers(t)).toEqual([]);

  const [first] = sent;
  expect(first?.body).toBeUndefined();
  const [, token = "", key] =
    /^vapid t=(.+), k=(.+)$/.exec(first?.headers.Authorization ?? "") ?? [];
  expect(key).toBe(raw);
  const [head, claims = "", signature = ""] = token.split(".");
  const signed = new TextEncoder().encode(`${head}.${claims}`);
  const checked = { name: "ECDSA", hash: "SHA-256" };
  const bytes = Buffer.from(signature, "base64url");
  expect(await crypto.subtle.verify(checked, publicKey, bytes, signed)).toBe(true);
  expect(JSON.parse(Buffer.from(claims, "base64url").toString())).toEqual({
    aud: "https://fcm.googleapis.com",
    exp: 1_800_000_060 + 12 * 60 * 60,
    sub: "https://quran.test",
  });
});

it("forgets a browser that is gone or asks for nothing more", async () => {
  vi.useFakeTimers({ now: 1_800_000_000_000 });
  await keys();
  const sent = pushServices(410);
  const t = server();
  const plan = (...times: number[]) =>
    t.mutation(api.push.plan, { endpoint: browser, times: times.map((at) => Date.now() + at) });
  await plan(60_000, 120_000);
  await pass(t, 60_000);
  expect(await browsers(t)).toEqual([]);

  await plan(60_000);
  await plan();
  await pass(t, 100_000);
  expect(sent).toHaveLength(1);
});

it("gives up an address that is only ever refused, and takes no more than a day of reminders can hold", async () => {
  vi.useFakeTimers({ now: 1_800_000_000_000 });
  await keys();
  const sent = pushServices(...Array(10).fill(403));
  const t = server();
  const minutes = (count: number, apart: number) =>
    Array.from({ length: count }, (_, i) => Date.now() + (i + 1) * apart * 60_000);
  await t.mutation(api.push.plan, { endpoint: browser, times: minutes(10, 1) });
  for (let i = 0; i < 10; i++) await pass(t, 60_000);
  expect(sent).toHaveLength(5);
  expect(await browsers(t)).toEqual([]);

  // 32 adhkar a day and all the rest, forty days ahead.
  await t.mutation(api.push.plan, { endpoint: browser, times: minutes(2400, 24) });
  await expect(
    t.mutation(api.push.plan, { endpoint: browser, times: minutes(101, 1) }),
  ).rejects.toThrow("too-many");
});

it("sends to push services alone", async () => {
  const t = server();
  for (const endpoint of [
    "http://fcm.googleapis.com/fcm/send/one",
    "https://fcm.googleapis.com.evil.test/one",
    "https://fcm.googleapis.com:8443/one",
    "https://evil.test/#fcm.googleapis.com",
    "https://127.0.0.1/one",
    "nothing",
  ])
    await expect(t.mutation(api.push.plan, { endpoint, times: [] })).rejects.toThrow("unsupported");
  for (const endpoint of [
    "https://updates.push.services.mozilla.com/wpush/v2/one",
    "https://web.push.apple.com/one",
    "https://wns2-par02p.notify.windows.com/w/?token=one",
  ])
    await t.mutation(api.push.plan, { endpoint, times: [] });
});
