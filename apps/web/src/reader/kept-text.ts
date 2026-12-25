import { cacheName } from "./qcf";

/**
 * A text file of the server's own (the words of the tajweed rules, the table of similar passages), from the network so
 * that a deployment's own applies at once, or the last copy offline: the one kept here, or the reader's download
 * (offline.tsx). [check] refuses what is not the file, a login page of the network's say, or a part of it: each ends
 * with a line break, which a cut answer lacks.
 */
export async function keptText<T>(url: string, check: (text: string) => T): Promise<T> {
  const read = (text: string) => {
    if (!text.endsWith("\n")) throw new Error(`Cut short: ${url}`);
    return check(text);
  };
  const cache =
    typeof caches === "undefined" ? undefined : await caches.open(cacheName).catch(() => undefined);
  try {
    const response = await fetch(url);
    if (!response.ok) throw new Error(`${url}: ${response.status}`);
    const text = await response.text();
    const value = read(text);
    cache?.put(url, new Response(text)).catch(() => {});
    return value;
  } catch (error) {
    const saved = cache && (await caches.match(url).catch(() => undefined));
    if (!saved) throw error;
    return read(await saved.text());
  }
}
