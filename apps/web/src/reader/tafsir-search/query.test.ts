import { expect, it } from "vitest";
import { readParams, type TafsirQuery, toParams } from "./query";

it("reads every query as it was written into an address", () => {
  const query: TafsirQuery = { text: "الربا + البيع", surah: 0, widened: true, offset: 0 };
  for (const asked of [
    query,
    { ...query, books: [4, 1] },
    { ...query, surah: 114, widened: false, offset: 180 },
  ])
    expect(readParams(toParams(asked))).toEqual(asked);
});

it("refuses an address this app would not write", () => {
  for (const params of [
    "",
    "q=%20",
    `q=${"ا".repeat(513)}`,
    "q=الربا&books=7",
    "q=الربا&books=",
    "q=الربا&books=1,2,3,4,5,6,1",
    "q=الربا&surah=115",
    "q=الربا&widened=yes",
    "q=الربا&offset=-1",
    "q=الربا&offset=1001",
  ])
    expect(readParams(new URLSearchParams(params)), params).toBeUndefined();
});
