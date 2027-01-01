/**
 * What a page says when its code does not come because the site has moved on: a deployment takes the files of the one
 * before it away, and a tab left open, or a page that the service worker kept (public/sw.js), can then open nothing that
 * it had not opened before. Loading the page again is the cure, at the same place, and it is the reader's to press: a
 * page that did it by itself could take a note being written or a recitation with it.
 */
import type { useFirstTranslations } from "@/i18n/use-first";
import { notify } from "./notice";
import { within } from "./prepare";

const ANSWER_MS = 5000;

/** Loads the page again at the same place, from the network. */
export function loadAgain() {
  // Safari does not tell the worker that this is a reload, and would get a page kept before the deployment.
  const dropped = window.caches?.delete("aywabayan-home-v1") ?? Promise.resolve();
  dropped.catch(() => {}).then(() => location.reload());
}

/** Says so if it is what [error], of an `import()`, comes from. Answers whether it is: a lost connection is not. */
export async function offerUpdate(
  error: unknown,
  t: ReturnType<typeof useFirstTranslations<"Reader">>,
) {
  // The bundler's error names the file.
  const [file] = /\/_next\/static\/[^\s:?]+/.exec(String(error)) ?? [];
  if (!file) return false;
  const asked = fetch(file, { method: "HEAD", cache: "no-store" });
  const answer = await within(asked, ANSWER_MS).catch(() => undefined);
  if (answer?.status !== 404) return false;
  notify(t("outdated"), { label: t("update"), act: loadAgain });
  return true;
}
