// Tests of tools/docs.mjs in throwaway repositories: documentation that is right, then broken in one way at a time.
//
//   node --test tools/docs.test.mjs

import assert from "node:assert/strict";
import { spawnSync } from "node:child_process";
import { mkdirSync, symlinkSync } from "node:fs";
import { join } from "node:path";
import { after, describe, test } from "node:test";
import { fileURLToPath } from "node:url";
import { scratchRepos } from "./test-repo.mjs";

const SCRIPT = fileURLToPath(new URL("docs.mjs", import.meta.url));
const { env, repo, write, cleanup } = scratchRepos("docs-test-");
after(cleanup);

const page = (paths, text) =>
  `---\npaths:\n${paths.map((path) => `  - "${path}"\n`).join("")}---\n\n${text}`;
const INDEX =
  "[reader](features/reader.md) [rtl](internals/rtl.md) [ci](operations/ci.md) [policy](privacy.md)\n";
const READER = "# The reader\n\n«المصحف» opens at «الصفحة ١٢».\n\n## Two pages\n";
const RIGHT = {
  "AGENTS.md":
    "The [reader](docs/features/reader.md#two-pages), its [folder](docs/features),\n" +
    "[all](/docs/README.md?plain=1 'The index') and the [policy].\n\n[policy]: <docs/privacy.md>\n",
  "docs/README.md": INDEX,
  "docs/privacy.md": "# الخصوصية\n",
  "docs/features/reader.md": page(["{app,web}/{reader,page}/**"], READER),
  "docs/internals/rtl.md": page(["app/**"], "# Right to left\n"),
  "docs/operations/ci.md": page([".github/workflows/ci.yml"], "# CI\n"),
  ".github/workflows/ci.yml": "# docs/operations/ci.md\n",
  "app/reader/Reader.kt": "// docs/features/reader.md\n",
  "web/page/page.ts": "",
  "shared/ui/src/commonMain/composeResources/values/strings.xml":
    '<string name="mushaf">المُصحف</string>\n<string name="page">الصفحة %1$s</string>\n',
};

/** A repository with the documentation that is right, but for `changes`, and the links of .claude/rules. */
function project(changes = {}, rules = ["features", "internals", "operations"]) {
  const { dir } = repo({ ...RIGHT, ...changes });
  mkdirSync(join(dir, ".claude/rules"), { recursive: true });
  for (const folder of rules) {
    symlinkSync(`../../docs/${folder}`, join(dir, ".claude/rules", folder));
  }
  return dir;
}
const run = (cwd, ...args) =>
  spawnSync(process.execPath, [SCRIPT, ...args], { cwd, env, encoding: "utf8" });
/** The problems `check` prints, after making sure that its exit status says the same. */
function problems(dir) {
  const { status, stdout, stderr } = run(dir, "check");
  const lines = (stdout + stderr).split("\n\n")[0].split("\n").filter(Boolean);
  assert.equal(status, lines.length === 0 ? 0 : 1, stderr);
  return lines;
}

describe("check", () => {
  test("finds nothing wrong with documentation that is right", () => {
    assert.deepEqual(problems(project()), []);
  });

  const broken = [
    [
      "a link to a file that is gone",
      { "AGENTS.md": "First.\n\n[x](docs/gone.md)\n" },
      "AGENTS.md:3: the link docs/gone.md leads nowhere",
    ],
    [
      "a reference to a file that is gone",
      { "AGENTS.md": "The [x].\n\n[x]: docs/gone.md\n" },
      "AGENTS.md:3: the link docs/gone.md leads nowhere",
    ],
    [
      "a link in angle brackets to a file that is gone",
      { "AGENTS.md": "[x](<docs/old plan.md> 'The plan')\n" },
      "AGENTS.md:1: the link docs/old plan.md leads nowhere",
    ],
    [
      "a link that is no address",
      { "AGENTS.md": "[x](docs/100%.md)\n" },
      "AGENTS.md:1: the link docs/100%.md leads nowhere",
    ],
    [
      "a link to a heading that is gone",
      { "AGENTS.md": "[x](docs/features/reader.md#three-pages)\n" },
      "AGENTS.md:1: docs/features/reader.md has no heading for #three-pages",
    ],
    [
      "a page the index does not list",
      { "docs/internals/sync.md": page(["app/**"], "# Sync\n") },
      "docs/internals/sync.md:1: docs/README.md does not list it",
    ],
    [
      "a page that only a comment of the index names",
      { "docs/README.md": INDEX.replace(/\[ci\]\S+/, "<!-- $& -->") },
      "docs/operations/ci.md:1: docs/README.md does not list it",
    ],
    [
      "a plan beside the folders, although it is listed",
      { "docs/plan.md": "# A plan\n", "docs/README.md": `${INDEX}[plan](plan.md)\n` },
      /^docs\/plan\.md:1: a page belongs in docs\/features/,
    ],
    [
      "a page without paths",
      { "docs/internals/rtl.md": "# Right to left\n" },
      /^docs\/internals\/rtl\.md:1: it has to start with `paths`/,
    ],
    [
      "paths in another form, which would be read in part",
      { "docs/internals/rtl.md": '---\npaths:\n  - "app/**"\n  # and\n  - "gone/**"\n---\n' },
      /^docs\/internals\/rtl\.md:1: it has to start with `paths`/,
    ],
    [
      "a path that matches no file",
      { "docs/internals/rtl.md": page(["app/**", "ios/**"], "# Right to left\n") },
      "docs/internals/rtl.md:4: ios/** matches no file",
    ],
    [
      "a name in the braces of a path that matches no file",
      { "docs/internals/rtl.md": page(["app/{reader,index}/**"], "# Right to left\n") },
      "docs/internals/rtl.md:3: index in app/{reader,index}/** matches no file",
    ],
    [
      "a comment that names a page that moved",
      { "app/reader/Reader.kt": "package reader\n// docs/reader.md\n" },
      "app/reader/Reader.kt:2: there is no docs/reader.md",
    ],
    [
      "code that reads a page that moved",
      { "web/page/page.ts": 'readFileSync("../../docs/policy.md");\n' },
      "web/page/page.ts:1: there is no docs/policy.md",
    ],
    [
      "a label that only comments still have",
      {
        "docs/features/reader.md": page(["app/reader/**"], `${READER}\n«وضع القراءة»\n`),
        "shared/ui/src/commonMain/kotlin/Reader.kt": 'val a = "المصحف" // «وضع القراءة»\n',
        "apps/android/src/main/AndroidManifest.xml": "<!-- «وضع القراءة» --><manifest />\n",
      },
      "docs/features/reader.md:12: no app has the label «وضع القراءة»",
    ],
    [
      "a page that is too long",
      { "docs/internals/rtl.md": page(["app/**"], "word ".repeat(1501)) },
      /^docs\/internals\/rtl\.md:1: 1501 words, over 1500/,
    ],
  ];
  for (const [name, changes, expected] of broken) {
    test(`reports ${name}`, () => {
      const found = problems(project(changes));
      assert.equal(found.length, 1, found.join("\n"));
      if (typeof expected === "string") assert.equal(found[0], expected);
      else assert.match(found[0], expected);
    });
  }

  test("reports a folder that .claude/rules does not link to", () => {
    const found = problems(project({}, ["features", "internals"]));
    assert.equal(found.length, 1);
    assert.match(found[0], /^\.claude\/rules\/operations:1: it has to be a link/);
  });

  test("takes no link from code or from a comment", () => {
    const text = "```md\n[x](gone.md)\n```\n\nWrite `[x](gone.md)`.\n\n<!-- [x](gone.md) -->\n";
    assert.deepEqual(problems(project({ "AGENTS.md": text })), []);
  });

  test("knows a new page and its code before they are staged", () => {
    const dir = project();
    write(dir, "docs/features/new.md", page(["new/**"], "# New\n"));
    assert.deepEqual(problems(dir), [
      "docs/features/new.md:1: docs/README.md does not list it",
      "docs/features/new.md:3: new/** matches no file",
    ]);
    write(dir, "new/a.kt");
    write(dir, "docs/README.md", `${INDEX}[new](features/new.md)\n`);
    assert.deepEqual(problems(dir), []);
  });
});

describe("for", () => {
  test("names the pages of a file, given from any folder", () => {
    const dir = project();
    const pages = "docs/features/reader.md\ndocs/internals/rtl.md\n";
    assert.equal(run(dir, "for", "app/reader/Reader.kt").stdout, pages);
    assert.equal(run(join(dir, "app"), "for", "reader/Reader.kt").stdout, pages);
    assert.match(run(dir, "for", "README.md").stdout, /^No page covers README\.md/);
  });

  test("names the pages of the files in a folder, the one about the most of them first", () => {
    const dir = project();
    const pages = ["docs/features/reader.md", "docs/internals/rtl.md"];
    const named = (...args) =>
      run(...args)
        .stdout.trim()
        .split("\n");
    write(dir, "app/Main.kt");
    assert.deepEqual(named(dir, "for", "app/"), pages.toReversed());
    assert.deepEqual(named(join(dir, "app/reader"), "for", "."), pages);
    assert.deepEqual(named(dir, "for", "."), [...pages, "docs/operations/ci.md"]);
  });
});
