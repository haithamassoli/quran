import { describe, expect, it } from "vitest";
import { anchorOf, segmentCount, segmented, segmentStudyText, segmentsText } from "./segments";

/** Each block's text as the page draws it, with footnotes as «[n]». */
function drawn(raw: string) {
  const entry = segmentStudyText(raw);
  return entry.blocks.map((block) => ({
    segment: block.segment,
    text: block.pieces
      .map((piece) => (entry.runs[piece.run]?.kind === "footnote" ? `[${piece.text}]` : piece.text))
      .join(""),
  }));
}

describe("tafsir segments", () => {
  it("cuts runs where segments end and keeps every character in order", () => {
    const raw = "*عنوان*\nقوله: {الحمد لله} هو الثناء. وقيل غير ذلك؟ _والله أعلم_";
    const entry = segmentStudyText(raw);
    expect(drawn(raw).filter((block) => block.segment >= 0)).toEqual([
      { segment: 0, text: "عنوان" },
      { segment: 1, text: "قوله: ﴿الحمد لله﴾ هو الثناء." },
      { segment: 2, text: "وقيل غير ذلك؟" },
      { segment: 3, text: "والله أعلم" },
    ]);
    // A segment may hold pieces of several runs (plain, quotation), and nothing is lost between them.
    expect(
      drawn(raw)
        .map((block) => block.text)
        .join(""),
    ).toBe(entry.text);
    expect(segmentCount(entry)).toBe(4);
  });

  it("leaves footnote markers out of the text and puts each after the segment it ends", () => {
    const raw = "الأول.¬حاشية¥ الثاني¬أخرى¥ يتمّ هنا.";
    const entry = segmentStudyText(raw);
    expect(entry.text).toBe("الأول. الثاني يتمّ هنا.");
    expect(entry.notes).toEqual(["حاشية", "أخرى"]);
    expect(drawn(raw)).toEqual([
      { segment: 0, text: "الأول." },
      // At a segment's end, the marker follows it outside; in its middle, it stays inside.
      { segment: -1, text: "[١] " },
      { segment: 1, text: "الثاني[٢] يتمّ هنا." },
    ]);
  });

  it("quotes and anchors a run of segments by their text and their neighbours", () => {
    const entry = segmentStudyText("أولًا.\nثانيًا. ثالثًا.");
    expect(segmentsText(entry, 0, 2)).toBe("أولًا. ثانيًا.");
    expect(anchorOf(entry, 1, 2)).toEqual({
      segment: 1,
      count: 2,
      quote: "ثانيًا. ثالثًا.",
      quoteKey: `${entry.keys[1]}${entry.keys[2]}`,
      beforeKey: entry.keys[0],
      afterKey: "",
    });
  });
});

describe("the texts kept cut", () => {
  /** [count] different texts of [length] characters each, of short sentences. */
  const page = (name: string, count: number, length: number) =>
    Array.from({ length: count }, (_, i) =>
      `${name} ${i}. ${"قوله تعالى هو الحق. ".repeat(length / 20)}`.slice(0, length),
    );

  it("does not cut the longest page again when it is drawn again, with the next page beside it", () => {
    // Pages 1 and 2 with the six bundled books, the longest two in a row: 394,000 and 200,000 characters.
    const shown = page("الأولى", 40, 9_850);
    const next = page("الثانية", 40, 5_000);
    const cut = shown.map(segmented);
    next.map(segmented);
    expect(shown.map(segmented).every((entry, i) => entry === cut[i])).toBe(true);
  });

  it("lets go of the oldest texts by their length, but never of the one just cut", () => {
    const [first = "", ...others] = page("طويل", 5, 150_000);
    const cut = segmented(first);
    others.map(segmented);
    expect(segmented(first)).not.toBe(cut);

    const [longest = ""] = page("أطول", 1, 700_000);
    const kept = segmented(longest);
    expect(segmented(longest)).toBe(kept);
  });
});
