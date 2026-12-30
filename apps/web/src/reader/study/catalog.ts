// Numbers and coverage match shared/core's DownloadableTafsirs (webId, ayahCount). The books of Wahy have Wahy's own
// numbers, and each must be listed here before the server can contact Wahy for it.
export const wahyBooks = [
  { book: 49, coverage: 6236, title: "book49" },
  { book: 51, coverage: 6236, title: "book51" },
  { book: 53, coverage: 6236, title: "book53" },
  { book: 55, coverage: 5084, title: "book55" },
  { book: 77, coverage: 504, title: "book77" },
  { book: 78, coverage: 6235, title: "book78" },
  { book: 79, coverage: 6236, title: "book79" },
  { book: 80, coverage: 2343, title: "book80" },
  { book: 81, coverage: 6236, title: "book81" },
  { book: 82, coverage: 3654, title: "book82" },
  { book: 191, coverage: 5102, title: "book191" },
  { book: 192, coverage: 6112, title: "book192" },
  { book: 193, coverage: 5365, title: "book193" },
  { book: 194, coverage: 6079, title: "book194" },
  { book: 195, coverage: 6108, title: "book195" },
  { book: 197, coverage: 6122, title: "book197" },
  { book: 198, coverage: 3965, title: "book198" },
  { book: 199, coverage: 5239, title: "book199" },
  { book: 201, coverage: 6202, title: "book201" },
  { book: 203, coverage: 201, title: "book203" },
  { book: 204, coverage: 6236, title: "book204" },
  { book: 205, coverage: 6236, title: "book205" },
  { book: 206, coverage: 6218, title: "book206" },
  { book: 207, coverage: 6100, title: "book207" },
  { book: 208, coverage: 2320, title: "book208" },
  { book: 209, coverage: 3456, title: "book209" },
  { book: 210, coverage: 6236, title: "book210" },
  { book: 212, coverage: 5835, title: "book212" },
  { book: 213, coverage: 6236, title: "book213" },
] as const;

// The books of الموسوعة القرآنية (quranpedia.net), which the browser downloads itself. A `download` in megabytes is
// given when it is far more than what stays on the device, so nobody spends their data on it unaware.
const quranpediaBooks = [
  { book: 10346, coverage: 6233, title: "book10346" },
  { book: 10322, coverage: 6236, title: "book10322", download: 180 },
  { book: 10319, coverage: 6236, title: "book10319" },
  { book: 10037, coverage: 6205, title: "book10037" },
  { book: 10168, coverage: 6236, title: "book10168" },
  { book: 11499, coverage: 6236, title: "book11499" },
  { book: 10343, coverage: 6213, title: "book10343" },
  { book: 10349, coverage: 6236, title: "book10349" },
  { book: 10400, coverage: 6232, title: "book10400" },
  { book: 10201, coverage: 6236, title: "book10201" },
  { book: 10313, coverage: 6236, title: "book10313" },
  { book: 10339, coverage: 6236, title: "book10339" },
  { book: 10324, coverage: 6236, title: "book10324" },
  { book: 10475, coverage: 4871, title: "book10475" },
  { book: 10367, coverage: 6226, title: "book10367" },
  { book: 10149, coverage: 3969, title: "book10149" },
  { book: 10332, coverage: 249, title: "book10332" },
] as const;

// The books we keep a copy of (HostedTafsir in shared/core), which the browser downloads itself too.
const hostedBooks = [{ book: 20001, coverage: 6236, title: "book20001" }] as const;

export const extraBooks = [...wahyBooks, ...quranpediaBooks, ...hostedBooks] as const;
export type ExtraBook = (typeof extraBooks)[number];

export function isFromQuranpedia(book: number) {
  return quranpediaBooks.some((entry) => entry.book === book);
}

export function isHosted(book: number) {
  return hostedBooks.some((entry) => entry.book === book);
}
