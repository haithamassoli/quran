import { describe, expect, it } from "vitest";
import { anchorOf, segmentCount, segmentStudyText, segmentsText } from "./segments";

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
