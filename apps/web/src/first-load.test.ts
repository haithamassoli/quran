import { existsSync, readdirSync, readFileSync, statSync } from "node:fs";
import { dirname, join, relative, resolve } from "node:path";
import { describe, expect, it } from "vitest";

/*
 * What every visit downloads before the site can answer: the client modules the routes import, all that those import
 * in turn, and the turning pages, which a reader who chose them waits for. A single `import` adds a whole library to
 * it, and neither the compiler nor the linter says so.
 */

const src = import.meta.dirname;

/** The file [name] stands for in [from]; none for a package. */
function find(from: string, name: string) {
  const base = name.startsWith("@/")
    ? join(src, name.slice(2))
    : name.startsWith(".") && resolve(dirname(from), name);
  if (!base) return undefined;
  return ["", ".ts", ".tsx", "/index.ts", "/index.tsx"]
    .map((end) => base + end)
    .find((file) => existsSync(file) && statSync(file).isFile());
}

/**
 * What [code] imports as it loads: neither types, which are gone from the build, nor what `import()` brings later.
 * Biome has an import of types alone written as `import type`, so the first word tells.
 */
const importsOf = (code: string) =>
  [...code.matchAll(/^(?:import|export)\s+(?!type\b)(?:[^"';]*?\s*from\s+)?"([^"]+)"/gm)].flatMap(
    ([, name]) => name ?? [],
  );

const codeOf = (file: string) =>
  readFileSync(file, "utf8").replace(/\/\*[\s\S]*?\*\/|^\s*\/\/.*$/gm, "");

/** Every module that [entries] load, with the one that brought it and its code without comments. */
function modules(entries: string[], follow: (code: string) => boolean = () => true) {
  const found = new Map<string, { by?: string; code: string }>();
  const queue: { file: string; by?: string }[] = entries.map((file) => ({ file }));
  for (const { file, by } of queue) {
    if (found.has(file)) continue;
    const code = /\.tsx?$/.test(file) ? codeOf(file) : "";
    found.set(file, { by, code });
    if (!follow(code)) continue;
    for (const name of importsOf(code)) {
      const next = find(file, name);
      if (next) queue.push({ file: next, by: file });
    }
  }
  return found;
}

const isClient = (code: string) => /^\s*"use client"/.test(code);
const routes = readdirSync(join(src, "app"), { recursive: true, encoding: "utf8" })
  .filter((file) => /(?:^|\/)(?:layout|page|not-found|error|global-error)\.tsx$/.test(file))
  .map((file) => join(src, "app", file));
// The server's own modules end where a client one begins.
const entries = [...modules(routes, (code) => !isClient(code))]
  .filter(([, { code }]) => isClient(code))
  .map(([file]) => file);
const first = modules([...entries, join(src, "reader/pager.tsx")]);

/** How [file] came into the first load, or into what else was [found]: the modules from an entry to it. */
function way(file: string, found = first): string[] {
  const by = found.get(file)?.by;
  return [...(by ? way(by, found) : []), relative(src, file)];
}

describe("the first load", () => {
  it("is found at all", () => {
    expect([...first.keys()].map((file) => relative(src, file))).toEqual(
      expect.arrayContaining(["reader/reader.tsx", "reader/mushaf.tsx", "reader/study/choices.ts"]),
    );
  });

  // Larger than all the rest together, and in it twice before: for the order of a list, and for the address of a file.
  it("leaves the Kotlin core to the code that opens later", () => {
    const core = [...first].find(
      ([file, { code }]) =>
        /^lib\/quran(?:\.ts$|\/)/.test(relative(src, file)) ||
        importsOf(code).includes("@aywabayan/core"),
    );
    expect(core ? way(core[0]) : []).toEqual([]);
  });

  // Each comes with all that it needs: the menus, tooltips and sliders of the component library are 81 KB, and a page
  // shows none of them before a tap (reader/chrome-parts.ts).
  it("brings no package but these", () => {
    const known = [
      "@aywabayan/ui/components/button-variants",
      "lucide-react",
      "next-intl",
      "next-themes",
      "next/dynamic",
      "next/font/google",
      "next/font/local",
      "react",
      "react-dom",
      // Of the turning pages alone.
      "@ui-sdk/react/carousel",
    ];
    const others = [...first].flatMap(([file, { code }]) =>
      importsOf(code)
        .filter((name) => !find(file, name) && !known.includes(name))
        .map((name) => [...way(file), name]),
    );
    expect(others).toEqual([]);
  });
});

describe("a feature that opens later", () => {
  // A file comes whole: with one function of it a feature gets the Kotlin of them all, and what runs as the file loads
  // comes to every feature. So the door holds re-exports alone, and `import()` names the file of a topic (lib/quran/):
  // from the door it may bring the whole core.
  it("gets the Kotlin it uses, and no more", () => {
    const door = join(src, "lib/quran.ts");
    expect(
      codeOf(door)
        .replace(/^export (?:\*|\{[^}]*\}) from "[^"]+";$/gm, "")
        .trim(),
    ).toBe("");

    const files = readdirSync(src, { recursive: true, encoding: "utf8" })
      .filter((file) => /(?<!\.test)\.tsx?$/.test(file))
      .map((file) => join(src, file));
    const whole = files.filter((file) =>
      [...codeOf(file).matchAll(/(?<!typeof )import\("([^"]+)"\)/g)].some(
        ([, name]) => name && find(file, name) === door,
      ),
    );
    expect(whole.map((file) => relative(src, file))).toEqual([]);
  });
});

// The page brings the messages of i18n/first.ts and no others. A component that asks next-intl for one compiles all
// the same, and shows the reader the key where the text should be.
describe("the first screen", () => {
  it("asks for no message that the page does not bring", () => {
    // Its parts that load later are of it too, unless they wait for every message (i18n/full.tsx `localized`). A .ts
    // file draws nothing; the section of the account, which one hands on, is for Settings to draw (features.ts).
    const parts = [...modules(entries)].flatMap(([file, { code }]) =>
      [...code.matchAll(/(localized\(\s*\(\) =>\s*)?\bimport\(\s*"([^"]+)"\s*\)/g)]
        .flatMap(([, waits, name = ""]) => (waits ? [] : (find(file, name) ?? [])))
        .filter((part) => part.endsWith(".tsx")),
    );
    expect(parts).toContain(join(src, "reader/mode-menu.tsx"));
    const drawn = modules([...entries, ...parts]);
    drawn.delete(join(src, "i18n/use-first.ts"));
    const asking = [...drawn].filter(([, { code }]) =>
      /import \{[^}]*\buseTranslations\b[^}]*\} from "next-intl"/.test(code),
    );
    expect(asking.map(([file]) => way(file, drawn))).toEqual([]);
  });
});
