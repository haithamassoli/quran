import { existsSync, readdirSync, readFileSync, statSync } from "node:fs";
import { dirname, join, relative, resolve } from "node:path";
import { describe, expect, it } from "vitest";

/*
 * What every visit downloads before the site can answer: the client modules the routes import, all that those import
 * in turn, and the reader's two split points for its first screen. A single `import` adds a whole library to it, and
 * neither the compiler nor the linter says so.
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

/** What [code] imports as it loads: neither types, which are gone from the build, nor what `import()` brings later. */
const importsOf = (code: string) =>
  [...code.matchAll(/^(?:import|export)\s+(?!type\b)(?:([^"';]*?)\s*from\s+)?"([^"]+)"/gm)]
    .filter(([, names]) => !names || !/^\{(?:\s*type\s[^,}]+,?)+\s*\}$/.test(names))
    .flatMap(([, , name]) => name ?? []);

/** Every module that [entries] load, with the one that brought it and its code without comments. */
function modules(entries: string[], follow: (code: string) => boolean = () => true) {
  const found = new Map<string, { by?: string; code: string }>();
  const queue: { file: string; by?: string }[] = entries.map((file) => ({ file }));
  for (const { file, by } of queue) {
    if (found.has(file)) continue;
    const code = /\.tsx?$/.test(file)
      ? readFileSync(file, "utf8").replace(/\/\*[\s\S]*?\*\/|^\s*\/\/.*$/gm, "")
      : "";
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
const first = modules([...entries, join(src, "reader/chrome.tsx"), join(src, "reader/pager.tsx")]);

/** How [file] came into the first load: the modules from an entry to it. */
function way(file: string): string[] {
  const by = first.get(file)?.by;
  return [...(by ? way(by) : []), relative(src, file)];
}

describe("the first load", () => {
  it("is found at all", () => {
    expect([...first.keys()].map((file) => relative(src, file))).toEqual(
      expect.arrayContaining(["reader/reader.tsx", "reader/mushaf.tsx", "reader/study/choices.ts"]),
    );
  });

  // Larger than all the rest together, and in it twice before: for the order of a list, and for the address of a file.
  it("leaves the Kotlin core to the code that opens later", () => {
    const core = join(src, "lib/quran.ts");
    expect(first.has(core) ? way(core) : []).toEqual([]);
  });
});
