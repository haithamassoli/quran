/**
 * The little Markdown that docs/privacy.md is written in: headings, paragraphs, one level of list, bold and links. The
 * repository, the site and the stores then show one text, and the site needs no Markdown library for a single page.
 */
export type Span = { text: string; bold?: boolean; href?: string };
export type Block =
  | { kind: "heading"; level: 1 | 2; spans: Span[] }
  | { kind: "paragraph"; spans: Span[] }
  | { kind: "list"; items: Span[][] };

export function parsePolicy(markdown: string): Block[] {
  return markdown
    .trim()
    .split(/\n{2,}/)
    .map((block): Block => {
      const heading = /^(##?) (.+)$/.exec(block);
      if (heading) {
        return {
          kind: "heading",
          level: heading[1] === "#" ? 1 : 2,
          spans: parseSpans(heading[2] ?? ""),
        };
      }
      if (block.startsWith("- ")) {
        return { kind: "list", items: block.split("\n").map((line) => parseSpans(line.slice(2))) };
      }
      return { kind: "paragraph", spans: parseSpans(block) };
    });
}

function parseSpans(text: string): Span[] {
  return text
    .split(/(\*\*[^*]+\*\*|\[[^\]]+\]\([^)]+\))/)
    .filter(Boolean)
    .map((part) => {
      const link = /^\[(.+)\]\((.+)\)$/.exec(part);
      if (link) return { text: link[1] ?? "", href: link[2] };
      return part.startsWith("**") ? { text: part.slice(2, -2), bold: true } : { text: part };
    });
}
