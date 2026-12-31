import { createHash } from "node:crypto";

const shorts = (...values: number[]) => {
  const data = Buffer.alloc(values.length * 2);
  values.forEach((value, i) => {
    data.writeUInt16BE(value & 0xffff, i * 2);
  });
  return data;
};
const first = 0xfc41;

/** A square of one em as the first of the characters that the pages are written with, which stands 800 of 1000 high. */
const tables = {
  // Empty, but there: the reader takes the colours out for the ordinary page.
  COLR: shorts(0, 0, 0, 14, 0, 14, 0),
  "OS/2": shorts(
    4,
    1000,
    400,
    5,
    ...Array(27).fill(0),
    0,
    first,
    first,
    800,
    -200,
    0,
    800,
    200,
    ...Array(9).fill(0),
  ),
  cmap: shorts(
    0,
    1,
    3,
    1,
    0,
    12,
    4,
    32,
    0,
    4,
    4,
    1,
    0,
    first,
    -1,
    0,
    first,
    -1,
    1 - first,
    1,
    0,
    0,
  ),
  // Four points on the outline, by their steps to the side and up.
  glyf: shorts(1, 0, 0, 1000, 1000, 3, 0, 0x101, 0x101, 0, 0, 1000, 0, 0, 1000, 0, -1000),
  head: shorts(
    1,
    0,
    1,
    0,
    0,
    0,
    0x5f0f,
    0x3cf5,
    0,
    1000,
    ...Array(8).fill(0),
    0,
    0,
    1000,
    1000,
    0,
    8,
    2,
    0,
    0,
  ),
  hhea: shorts(1, 0, 800, -200, 0, 1000, 0, 0, 1000, 1, 0, 0, 0, 0, 0, 0, 0, 2),
  hmtx: shorts(1000, 0, 1000, 0),
  loca: shorts(0, 0, 17),
  maxp: shorts(1, 0, 2, 4, 1, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0),
  name: shorts(0, 0, 6),
  post: shorts(3, ...Array(15).fill(0)),
};

function font() {
  const all = Object.entries(tables);
  const records: Buffer[] = [];
  const data: Buffer[] = [];
  let at = 12 + 16 * all.length;
  for (const [tag, table] of all) {
    const record = Buffer.alloc(16);
    record.write(tag);
    record.writeUInt32BE(at, 8);
    record.writeUInt32BE(table.length, 12);
    records.push(record);
    // Each table begins at a multiple of four.
    data.push(table, Buffer.alloc(table.length % 4));
    at += table.length + (table.length % 4);
  }
  return Buffer.concat([shorts(1, 0, all.length, 128, 3, 48), ...records, ...data]);
}

/** A small font as the font host has them for the pages of the mushaf. */
export const pageFont = font();

/** The index of the page fonts for pages 1 to 16, whose line 8 has one ayah of one glyph in [pageFont]. */
export const pageFontIndex = Array.from(
  { length: 16 },
  (_, i) =>
    `${i + 1} ${createHash("sha256").update(pageFont).digest("hex")} 0 0,0,0,0,0,0,0,1,0,0,0,0,0,0,0\n`,
).join("");
