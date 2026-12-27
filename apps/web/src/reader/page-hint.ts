/**
 * The page a link opens, which the server names in the HTML of the link.
 *
 * The server knows it (`QuranLink` in shared/core). Without it the browser has to ask before it can ask for the page:
 * the catalog for a surah, a juz or a hizb, and for an ayah the search, which no cache keeps, so that a function
 * answers it every time. The address stands beside the page because the two can part: the reader writes others while
 * the element stays, and an address of an older version has its place in the hash, which no server sees.
 */
export const pageHint = "mushaf-page";

/** The page of the address [path], if the HTML is that address's own. The offline shell names none. */
export function hintedPage(path: string) {
  const hint = document.querySelector<HTMLMetaElement>(
    `meta[name="${pageHint}"][content^="${path}="]`,
  );
  return hint ? Number(hint.content.split("=")[1]) : undefined;
}
