import { once } from "node:events";
import { createServer, type IncomingMessage, request as toSite } from "node:http";
import type { AddressInfo } from "node:net";
import { expect, type Page, test } from "@playwright/test";
import { catalog, pageOf } from "./reader";

// What the service worker shows a reader who comes back on a slow network (public/sw.js `takeHome`). Without a route of
// Playwright's, which would turn off the cache of the browser that the code of the copy is in.
test.use({ serviceWorkers: "allow" });

/** What the files of the copy that the worker keeps start with (public/sw.js); nothing without a copy. */
const copied = (page: Page) =>
  page.evaluate(async () => {
    const copy = await caches.match("/", { cacheName: "aywabayan-home-v1" });
    const [, name = ""] = /static\/chunks\/(new-|third-)?/.exec((await copy?.text()) ?? "") ?? [];
    return copy ? name : null;
  });

/** What the site at [origin], and no other, answers at [path]. */
async function answerOf(origin: string, path: string) {
  const { hostname, port } = new URL(origin);
  const [answer] = (await once(toSite({ hostname, port, path }).end(), "response")) as [
    IncomingMessage,
  ];
  return { answer, body: Buffer.concat(await answer.toArray()) };
}

/** The site behind a server of the test's own, whose slowness and deployments the worker and the browser's cache see. */
async function edge(origin: string) {
  const state = {
    /** What the names of the deployment's files start with. */
    deployed: "",
    /** How long a visit waits for its page; the worker's own requests do not. */
    slow: async () => {},
  };
  const server = createServer(async (request, response) => {
    const path = new URL(request.url ?? "/", origin).pathname;
    const chunk = path.startsWith("/_next/static/chunks/");
    // A deployment takes the files of the one before it away.
    if (chunk && state.deployed && !path.includes(state.deployed))
      return void response.writeHead(404).end();
    const pack = /^\/api\/mushaf\/(?:(catalog)|page\/(\d+))$/.exec(path);
    if (pack) {
      const headers = { "Content-Type": "application/json", "Cache-Control": "max-age=86400" };
      return void response
        .writeHead(200, headers)
        .end(JSON.stringify(pack[1] ? catalog() : pageOf(pack[2] ?? "1")));
    }
    if (/^\/api\/mushaf\/(lines|ornaments|frames)\//.test(path))
      return void response
        .writeHead(200, { "Content-Type": "image/svg+xml" })
        .end('<svg xmlns="http://www.w3.org/2000/svg" width="20" height="20"></svg>');
    const page = request.headers.accept?.includes("text/html");
    if (page) await state.slow();
    const { answer, body } = await answerOf(origin, path.replace(state.deployed, ""));
    const type = answer.headers["content-type"] ?? "";
    const headers = {
      "Content-Type": type,
      "Cache-Control": answer.headers["cache-control"] ?? "no-store",
    };
    response
      .writeHead(answer.statusCode ?? 500, headers)
      .end(
        state.deployed && /html|javascript/.test(type)
          ? body.toString().replaceAll("static/chunks/", `static/chunks/${state.deployed}`)
          : body,
      );
  }).listen(0);
  await once(server, "listening");
  return { state, server, url: `http://localhost:${(server.address() as AddressInfo).port}` };
}

const never = () => new Promise<void>(() => {});

/** Has [page] open the reader past its first visit. Answers how to wait for a page of it. */
async function reader(page: Page) {
  // The font host stays out of it. A route would be shorter, and turn the browser's cache off.
  await page.addInitScript(() => {
    localStorage.setItem("reader-tour", "1");
    localStorage.setItem("reader-news", "1");
    const ask = window.fetch;
    window.fetch = (input, init) =>
      String(input).startsWith("https://")
        ? Promise.reject(new TypeError("Failed to fetch"))
        : ask(input, init);
  });
  /** Whether the page came from the copy: the server names the page in the HTML of its address (page-hint.ts). */
  return async (n: number) => {
    await expect(page).toHaveTitle(new RegExp(n.toLocaleString("ar-EG")));
    await expect(page.getByRole("button", { name: "الوضع: المصحف" })).toBeVisible();
    return (await page.locator('meta[name="mushaf-page"]').count()) ? "network" : "copy";
  };
}

test("a slow network opens the reader's last copy, and an older deployment's leads to the new one", async ({
  page,
  baseURL,
}) => {
  const { state, server, url } = await edge(baseURL ?? "");
  const opened = await reader(page);
  await page.goto(`${url}/page/50`);
  expect(await opened(50)).toBe("network");
  await expect.poll(() => copied(page)).toBe("");
  state.slow = never;
  await page.goto(`${url}/page/53`);
  expect(await opened(53)).toBe("copy");
  // The worker keeps the next one a moment after this page is there.
  await expect.poll(() => copied(page)).toBe("");

  state.deployed = "new-";
  await page.goto(`${url}/page/54`);
  expect(await opened(54)).toBe("copy");
  // What it did not open while its deployment was there is gone, and one press away.
  state.slow = async () => {};
  await page.getByRole("button", { name: "الوضع: المصحف" }).click();
  await page.getByRole("menuitem", { name: "وضع الحفظ" }).click();
  await page.getByRole("button", { name: "تحديث", exact: true }).click();
  await expect(page.locator('script[src*="/chunks/new-"]').first()).toBeAttached();
  expect(await opened(54)).toBe("network");

  await expect.poll(() => copied(page)).toBe("new-");
  state.slow = never;
  await page.goto(`${url}/page/55`);
  expect(await opened(55)).toBe("copy");
  await expect(page.locator('script[src*="/chunks/new-"]').first()).toBeAttached();
  // The copy has the title of no place. That of the page follows its turns at once, the address of a quick run a little
  // later (reader/entries.ts): both end on the same page, and a reload keeps them.
  for (let n = 56; n <= 70; n++) {
    await page.keyboard.press("ArrowLeft");
    await expect(page).toHaveTitle(new RegExp(n.toLocaleString("ar-EG")));
  }
  await expect(page).toHaveURL(`${url}/page/70`);
  expect(await opened(70)).toBe("copy");
  state.slow = async () => {};
  await page.reload();
  expect(await opened(70)).toBe("network");
  await expect(page).toHaveURL(`${url}/page/70`);
  await expect.poll(() => copied(page)).toBe("new-");
  state.slow = never;

  // A download for offline reading that broke off brought the page's own files of a deployment that never ran here, but
  // not those of the mode the reader is in (reader/offline.tsx `keepCode`).
  state.deployed = "third-";
  await page.goto(`${url}/page/56`);
  expect(await opened(56)).toBe("copy");
  await expect.poll(() => copied(page)).toBe("third-");
  await page.evaluate(async () => {
    const home = await (await fetch("/")).text();
    const files = home.match(/\/_next\/static\/chunks\/[^"\\]+/g) ?? [];
    await Promise.all(files.map(async (file) => (await fetch(file)).blob()));
    localStorage.setItem("reader-mode", "text");
  });
  state.deployed = "fourth-";
  await page.goto(`${url}/page/57`);
  await expect(page.locator('script[src*="/chunks/third-"]').first()).toBeAttached();
  state.slow = async () => {};
  await page.getByRole("button", { name: "تحديث", exact: true }).click();
  await expect(page.locator('script[src*="/chunks/fourth-"]').first()).toBeAttached();
  await expect(page.locator(".text-column [data-page='57']")).toBeVisible();

  server.closeAllConnections();
  server.close();
});

test("a connection that does not answer opens the downloaded reader, with the code of its own deployment", async ({
  page,
  baseURL,
}) => {
  const { state, server, url } = await edge(baseURL ?? "");
  const opened = await reader(page);
  await page.goto(`${url}/page/50`);
  await opened(50);
  // What «تنزيل» keeps (reader/offline.tsx), without the 604 pages.
  await page.evaluate(async () => {
    const cache = await caches.open("aywabayan-reader-v1");
    await cache.addAll(["/api/mushaf/catalog", "/api/mushaf/page/57"]);
    const kept = new Set<string>();
    const follow = async (text: string): Promise<unknown> =>
      Promise.all(
        Array.from(text.matchAll(/static\/(chunks\/[\w.~-]+)/g), async ([, file]) => {
          const path = `/_next/static/${file}`;
          if (kept.has(path)) return;
          kept.add(path);
          const response = await fetch(path);
          if (!response.ok) return;
          await cache.put(path, response.clone());
          if (/\.(?:js|css)$/.test(path)) await follow(await response.text());
        }),
      );
    const shell = await fetch("/");
    await follow(await shell.clone().text());
    await cache.put("/", shell);
  });

  state.deployed = "new-";
  let asked = 0;
  state.slow = () => {
    asked++;
    return never();
  };
  await page.goto(`${url}/page/57?mode=reading`);
  expect(await opened(57)).toBe("copy");
  expect(asked).toBe(1);
  // The server no longer has this deployment's code, and the download has all of it.
  await page.getByRole("button", { name: "الوضع: المصحف" }).click();
  await page.getByRole("menuitem", { name: "وضع الحفظ" }).click();
  await expect(page.locator(".practice-stage")).toBeVisible();

  state.slow = async () => {};
  await page.reload();
  await expect(page.locator('script[src*="/chunks/new-"]').first()).toBeAttached();

  server.closeAllConnections();
  server.close();
});
