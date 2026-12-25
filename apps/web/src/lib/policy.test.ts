import { readFileSync } from "node:fs";
import { expect, test } from "vitest";
import { parsePolicy } from "./policy";

test("the policy shows whole, with no Markdown the page does not know", () => {
  const blocks = parsePolicy(readFileSync("../../docs/privacy.md", "utf8"));
  const spans = blocks.flatMap((block) =>
    block.kind === "list" ? block.items.flat() : block.spans,
  );

  expect(blocks.filter((block) => block.kind === "heading" && block.level === 1)).toHaveLength(1);
  expect(spans.filter(({ href }) => href).length).toBeGreaterThan(0);
  for (const { text } of spans) expect(text).not.toMatch(/\*\*|\]\(|^#|^\s*(-|\d+\.|\|) |`|\n/);
});
