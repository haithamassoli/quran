import { formatNumber } from "@/lib/format";

// These sources use their own markup, including <br> and standalone "-" placeholders.
// Keep all content as text. In particular never interpret a downloaded book as HTML.
export function present(raw: string | null | undefined): string {
  const value = raw
    ?.replace(/\r\n?|[ \t]*<br\s*\/?>[ \t]*/gi, "\n")
    .replace(/\n(?:[ \t]*\n){2,}/g, "\n\n")
    .trim();
  return !value || value === "-" ? "" : value;
}

export function localDigits(text: string) {
  return text.replace(/[0-9]/g, (digit) => formatNumber(Number(digit)));
}

export function readings(raw: string) {
  return raw
    .replace(/---\{([^}]+)\}---/g, "\n*$1*\n")
    .replace(/@([^/@\n]+)\//g, "\n_$1_\n")
    .replaceAll("@", "\n");
}

export type Run = {
  offset: number;
  kind: "plain" | "heading" | "quote" | "emphasis" | "footnote";
  text: string;
};

// Keep unmatched punctuation literal, except for isolated footnote control characters.
// The offset also distinguishes identical passages when rendering a long commentary.
export function parseStudyText(raw: string) {
  const text = localDigits(present(raw));
  const runs: Run[] = [];
  const notes: string[] = [];
  const markup =
    /^[ \t]*\*([^*\n]+)\*[ \t]*$|\{([^{}]+)\}|﴿([^﴿﴾]+)﴾|(?<!_)_(?!\s)([^_\n]+)(?<!\s)_(?!_)|[ \t]*¬([^¬¥]*)¥|[¬¥]/gm;
  let offset = 0;
  for (const match of text.matchAll(markup)) {
    const [token, heading, braces, quote, emphasis, footnote] = match;
    if (offset < match.index) {
      runs.push({ offset, kind: "plain", text: text.slice(offset, match.index) });
    }
    offset = match.index;
    if (heading) runs.push({ offset, kind: "heading", text: heading.trim() });
    else if (braces || quote)
      runs.push({ offset, kind: "quote", text: `﴿${(braces || quote || "").trim()}﴾` });
    else if (emphasis) runs.push({ offset, kind: "emphasis", text: emphasis });
    else if (footnote) {
      notes.push(footnote.trim());
      runs.push({ offset, kind: "footnote", text: formatNumber(notes.length) });
    }
    offset += token.length;
  }
  if (offset < text.length) runs.push({ offset, kind: "plain", text: text.slice(offset) });
  return { runs, notes };
}
