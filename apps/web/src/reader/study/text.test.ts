import { describe, expect, it } from "vitest";
import { parseStudyText, present, readings } from "./text";

describe("study markup", () => {
  it("skips empty entries", () => {
    expect(present(" <br>\n <BR/>\r ")).toBe("");
    expect(present(" - ")).toBe("");
  });
  it("distinguishes headings, quotations, key terms and footnotes", () => {
    const { runs, notes } = parseStudyText("*a* <br/> {b} _c_ ¬ref 4¥");
    expect(runs.filter((run) => run.kind !== "plain").map((run) => [run.kind, run.text])).toEqual([
      ["heading", "a"],
      ["quote", "﴿b﴾"],
      ["emphasis", "c"],
      ["footnote", "١"],
    ]);
    expect(notes).toEqual(["ref ٤"]);
  });
  it("leaves malformed punctuation and literal HTML alone", () => {
    expect(
      parseStudyText("___a___ <i>unclear {x¬")
        .runs.map((run) => run.text)
        .join(""),
    ).toBe("___a___ <i>unclear {x");
  });
  it("separates readers and sections", () => {
    const { runs } = parseStudyText(readings("---{test}---@a/b@c/d"));
    expect(runs.filter((run) => run.kind === "emphasis").map((run) => run.text)).toEqual([
      "a",
      "c",
    ]);
    expect(runs[0]?.kind).toBe("heading");
  });
});
