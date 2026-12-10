// Tests of tools/check-changed.mjs: its options, how it ranks results, and whole runs in throwaway repositories
// whose only check is a stub tools/check-public-files.sh. No Gradle, Xcode or app build is involved.
//
//   node --test tools/check-changed.test.mjs

import assert from "node:assert/strict";
import { spawnSync } from "node:child_process";
import { after, describe, test } from "node:test";
import { fileURLToPath } from "node:url";
import { parseArgs, verdict } from "./check-changed.mjs";
import { scratchRepos } from "./test-repo.mjs";

const SCRIPT = fileURLToPath(new URL("check-changed.mjs", import.meta.url));

describe("parseArgs", () => {
  test("defaults", () => {
    assert.deepEqual(parseArgs([]), {
      base: "origin/main",
      e2e: false,
      ios: true,
      strict: false,
      dryRun: false,
    });
  });

  test("every option", () => {
    const options = parseArgs(["--base", "main", "--e2e", "--no-ios", "--strict", "--dry-run"]);
    assert.deepEqual(options, { base: "main", e2e: true, ios: false, strict: true, dryRun: true });
  });

  test("ignores the -- that pnpm passes through", () => {
    assert.equal(parseArgs(["--", "--e2e"]).e2e, true);
  });

  test("--base=<ref> works like --base <ref>", () => {
    assert.equal(parseArgs(["--base=origin/dev"]).base, "origin/dev");
  });

  test("rejects an unknown option, and a --base without a ref", () => {
    assert.throws(() => parseArgs(["--bogus"]), /Unknown option: --bogus/);
    assert.throws(() => parseArgs(["--base"]), /--base needs a ref/);
    assert.throws(() => parseArgs(["--base="]), /--base needs a ref/);
    // An option after --base is not taken for the ref.
    assert.throws(() => parseArgs(["--base", "--e2e"]), /--base needs a ref/);
  });
});

describe("verdict", () => {
  const results = (counts) => ({
    passed: ["a"],
    failed: [],
    requested: [],
    missing: [],
    optional: [],
    ...counts,
  });

  test("PASS when everything selected passed, also with optional checks left out", () => {
    assert.deepEqual(verdict(results({ optional: ["playwright"] }), true), {
      status: "PASS",
      note: "every selected check ran and passed",
      exitCode: 0,
    });
  });

  test("PARTIAL for a skip on request, non-zero only with --strict", () => {
    assert.equal(verdict(results({ requested: ["ios"] }), false).status, "PARTIAL");
    assert.equal(verdict(results({ requested: ["ios"] }), false).exitCode, 0);
    assert.equal(verdict(results({ requested: ["ios"] }), true).exitCode, 3);
  });

  test("BLOCKED for a missing tool, non-zero only with --strict", () => {
    assert.equal(verdict(results({ missing: ["swiftlint"] }), false).status, "BLOCKED");
    assert.equal(verdict(results({ missing: ["swiftlint"] }), false).exitCode, 0);
    assert.equal(verdict(results({ missing: ["swiftlint"] }), true).exitCode, 3);
  });

  test("FAIL outranks BLOCKED, which outranks PARTIAL", () => {
    const all = { failed: ["x"], missing: ["y"], requested: ["z"] };
    assert.deepEqual(
      [verdict(results(all), false).status, verdict(results(all), false).exitCode],
      ["FAIL", 1],
    );
    assert.equal(verdict(results({ missing: ["y"], requested: ["z"] }), false).status, "BLOCKED");
  });
});

describe("a run", () => {
  const { env, repo, write, cleanup } = scratchRepos("check-changed-test-");
  after(cleanup);

  /** A repository with a stub public-files check that exits with `status`. */
  const project = (status = 0) =>
    repo({ "tools/check-public-files.sh": `exit ${status}\n`, "README.md": "r\n" });
  const run = (dir, ...args) => {
    const result = spawnSync(process.execPath, [SCRIPT, "--base", "main", ...args], {
      cwd: dir,
      env,
      encoding: "utf8",
    });
    return { status: result.status, output: result.stdout + result.stderr };
  };

  test("PASS and exit 0 when the selected checks pass", () => {
    const { dir } = project(0);
    write(dir, "docs/notes.md");
    const { status, output } = run(dir, "--strict");
    assert.equal(status, 0);
    assert.match(output, /^PASS: /m);
  });

  test("FAIL and exit 1 when a check fails", () => {
    const { dir } = project(1);
    write(dir, "docs/notes.md");
    const { status, output } = run(dir);
    assert.equal(status, 1);
    assert.match(output, /^FAIL: /m);
  });

  test("nothing to check without changes", () => {
    const { dir } = project();
    const { status, output } = run(dir);
    assert.equal(status, 0);
    assert.match(output, /No changes since main/);
  });

  test("a dry run lists the checks and runs none", () => {
    const { dir } = project(1);
    write(dir, "docs/notes.md");
    const { status, output } = run(dir, "--dry-run");
    assert.equal(status, 0);
    assert.match(output, /==> public files/);
    assert.match(output, /Dry run: nothing was checked/);
  });

  test("exit 2 for a wrong option or an unknown base", () => {
    const { dir } = project();
    assert.equal(run(dir, "--bogus").status, 2);
    const unknownBase = spawnSync(process.execPath, [SCRIPT, "--base", "nope"], {
      cwd: dir,
      env,
      encoding: "utf8",
    });
    assert.equal(unknownBase.status, 2);
    assert.match(unknownBase.stderr, /Cannot tell what changed, so nothing was checked/);
  });

  test("Playwright is listed as not selected when the web app changed without --e2e", () => {
    const { dir } = project();
    write(dir, "apps/web/page.tsx");
    const { output } = run(dir, "--dry-run");
    assert.match(output, /skipped playwright: not selected; pass --e2e/);
  });

  test("an untracked file no rule covers is left out, except with --strict", () => {
    const { dir } = project();
    write(dir, "docs/notes.md");
    write(dir, "notes.tmp");
    const normal = run(dir, "--dry-run");
    assert.equal(normal.status, 0);
    assert.match(normal.output, /so not counted: notes\.tmp/);
    assert.match(normal.output, /Affected: none/);
    // Every area on: the plan reaches every check, and must not trip over what this small repository lacks.
    const strict = run(dir, "--dry-run", "--strict");
    assert.equal(strict.status, 0, strict.output);
    assert.match(strict.output, /No rule covers notes\.tmp: every area is checked/);
    assert.match(strict.output, /Dry run: nothing was checked/);
  });

  test("warns when the staged copy differs from the checked working tree", () => {
    const { dir, run: git } = project();
    write(dir, "docs/notes.md", "staged\n");
    git("add", "docs/notes.md");
    write(dir, "docs/notes.md", "changed again\n");
    assert.match(run(dir, "--dry-run").output, /Staged, then changed again in the working tree/);
  });
});
