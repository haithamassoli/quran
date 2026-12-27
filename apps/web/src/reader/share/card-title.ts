/**
 * The titles of the link cards (card.ts) in Thmanyah Serif Display, the face of the app's icon and of the store
 * images. Its licence lets no file of it into this repository, so a title is put together of outlines that
 * tools/link-cards/build.py drew: one for each word, and one for each digit.
 */
import outlines from "./card-title.json";

const words: Partial<Record<string, { width: number; path: string }>> = outlines.words;

/** The outlines of [text] in the order they are read, a number as its digits. */
function outlinesOf(text: string) {
  return text.split(" ").map((word) => {
    // A number reads from the left, but of the two in «٢٥٥–٢٥٧» the first stands on the right.
    const signs = /^[٠-٩–]+$/.test(word)
      ? word.split(/(–)/).flatMap((part) => [...part].reverse())
      : [word];
    return signs.map((sign) => {
      const outline = words[sign];
      if (!outline) throw new Error(`No outline of «${sign}»: run tools/link-cards/build.py`);
      return outline;
    });
  });
}

/**
 * [text] as an SVG group with its baseline at [y], [size] pixels to the em, or smaller where it would be wider than
 * [maxWidth]. [x] is its middle, or its left end with [align] "left".
 */
export function titleGroup(
  text: string,
  options: { x: number; y: number; size: number; maxWidth: number; align?: "left" },
): { svg: string; width: number } {
  const all = outlinesOf(text);
  const total =
    all.flat().reduce((sum, { width }) => sum + width, 0) + (all.length - 1) * outlines.space;
  const scale = Math.min(options.size / outlines.unitsPerEm, options.maxWidth / total);
  let end = total;
  const paths = all.flatMap((word, index) => {
    if (index) end -= outlines.space;
    return word.map(({ width, path }) => {
      end -= width;
      return `<path transform="translate(${end})" d="${path}"/>`;
    });
  });
  const width = total * scale;
  const left = options.align === "left" ? options.x : options.x - width / 2;
  return {
    svg: `<g transform="translate(${left} ${options.y}) scale(${scale})">${paths.join("")}</g>`,
    width,
  };
}
