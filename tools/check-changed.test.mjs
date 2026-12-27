// Tests of tools/check-changed.mjs: its options, how it ranks results, and whole runs in throwaway repositories
// whose only checks are stubs of the two that every change runs. No Gradle, Xcode or app build is involved.
//
//   node --test tools/check-changed.test.mjs

import assert from "node:assert/strict";
import { spawnSync } from "node:child_process";
import { after, describe, test } from "node:test";
import { fileURLToPath } from "node:url";
import { duration, parseArgs, plan, verdict } from "./check-changed.mjs";
import { scratchRepos } from "./test-repo.mjs";

const SCRIPT = fileURLToPath(new URL("check-changed.mjs", import.meta.url));

describe("parseArgs", () => {
  test("defaults", () => {
    assert.deepEqual(parseArgs([]), {
      base: "origin/main",
      full: false,
      e2e: false,
      ios: undefined,
      compact: false,
      cache: true,
      strict: false,
      dryRun: false,
    });
  });

  test("every option", () => {
    const options = parseArgs([
      "--base",
      "main",
      "--full",
      "--e2e",
      "--no-ios",
      "--compact",
      "--no-cache",
      "--strict",
      "--dry-run",
    ]);
    assert.deepEqual(options, {
      base: "main",
      full: true,
      e2e: true,
      ios: false,
      compact: true,
      cache: false,
      strict: true,
      dryRun: true,
    });
    assert.equal(parseArgs(["--ios"]).ios, true);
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

describe("duration", () => {
  test("seconds under a minute, minutes and seconds above", () => {
    assert.equal(duration(8_240), "8.2s");
    assert.equal(duration(185_000), "3m 05s");
  });
});

describe("plan", () => {
  // A machine with every tool, so that only the options and the changes decide.
  const machine = {
    gradle: undefined,
    xcode: true,
    nodeModules: true,
    has: () => true,
    ciVersion: () => "1.0.0",
    simulator: undefined,
  };
  const none = {
    web: false,
    kotlin: false,
    ios: false,
    tools: false,
    swift: false,
    workflows: false,
  };
  const checks = (areas, files, args = [], on = machine) =>
    plan({ ...none, ...areas }, files, parseArgs(args), on);
  const labelled = (list, label) => list.find((check) => check.label.startsWith(label));
  const SHARED = ["shared/ui/src/commonMain/kotlin/App.kt"];

  test("the fast set runs the shared tests on one target each, and leaves lint and the APK to CI", () => {
    const list = checks({ kotlin: true, ios: true }, SHARED);
    const kotlin = labelled(list, "kotlin").command;
    assert.ok(kotlin.includes(":shared:core:jvmTest"));
    assert.ok(kotlin.includes(":shared:ui:testAndroidHostTest"));
    assert.ok(kotlin.includes(":apps:android:testDebugUnitTest"));
    assert.ok(!kotlin.includes("lint"));
    assert.ok(!kotlin.includes("jsTest"));
    assert.match(labelled(list, "kotlin: Android Lint").optional, /pass --full/);
    assert.match(labelled(list, "ios unit tests").optional, /pass --ios/);
    assert.match(labelled(list, "xcode build").optional, /pass --ios/);
  });

  test("the Swift tests run with the app build on a simulator, and are missing without one", () => {
    const swift = ["apps/ios/iosApp/ReminderPlan.swift"];
    const pooled = labelled(checks({ ios: true }, swift), "xcode build and swift tests").command;
    assert.deepEqual([pooled[0], pooled.at(-1)], ["simpilot", "test"]);
    assert.ok(pooled.includes("id={udid}"));
    const own = { ...machine, has: (tool) => tool !== "simpilot" };
    const alone = checks({ ios: true }, swift, [], own);
    assert.equal(labelled(alone, "xcode build").command.at(-1), "build");
    assert.match(labelled(alone, "swift tests").missing, /needs a simulator/);
  });

  test("--full runs the commands of the CI jobs, the Android app's unit tests included", () => {
    const list = checks({ kotlin: true, ios: true, web: true }, SHARED, ["--full"]);
    const kotlin = labelled(list, "kotlin").command;
    for (const task of [
      "jvmTest",
      "jsTest",
      "testAndroidHostTest",
      "lint",
      ":apps:android:testDebugUnitTest",
    ]) {
      assert.ok(kotlin.includes(task), task);
    }
    assert.equal(labelled(list, "ios unit tests").optional, undefined);
    assert.deepEqual(labelled(list, "playwright").command, ["pnpm", "e2e"]);
  });

  test("a change in apps/ios builds the app without the Kotlin simulator tests", () => {
    const list = checks({ ios: true, swift: true }, ["apps/ios/iosApp/ReminderPlan.swift"]);
    assert.equal(labelled(list, "xcode build").optional, undefined);
    assert.equal(labelled(list, "xcode build").missing, undefined);
    // With shared code changed too, the Kotlin simulator tests still wait for --ios.
    const both = checks({ kotlin: true, ios: true }, [...SHARED, "apps/ios/x.swift"]);
    assert.match(labelled(both, "ios unit tests").optional, /pass --ios/);
    assert.equal(labelled(both, "xcode build").optional, undefined);
    assert.equal(labelled(list, "ios unit tests"), undefined);
    assert.equal(
      labelled(checks({ ios: true }, ["apps/ios/x.swift"], ["--no-ios"]), "xcode build").requested,
      "--no-ios",
    );
  });

  test("the iOS tests use the leased simulator, or lease one through simpilot", () => {
    const leased = checks({ kotlin: true, ios: true }, SHARED, ["--ios"], {
      ...machine,
      simulator: "UDID-1",
    });
    assert.ok(
      labelled(leased, "ios unit tests").command.includes("-Paywabayan.iosTestDevice=UDID-1"),
    );
    const pooled = labelled(
      checks({ kotlin: true, ios: true }, SHARED, ["--ios"]),
      "ios unit tests",
    );
    assert.deepEqual(pooled.command.slice(0, 2), ["simpilot", "run"]);
    const own = { ...machine, has: (tool) => tool !== "simpilot" };
    const plain = labelled(
      checks({ kotlin: true, ios: true }, SHARED, ["--ios"], own),
      "ios unit tests",
    );
    // Never a simulator of its own: without a lease or simpilot the check cannot run.
    assert.match(plain.missing, /needs a simulator/);
  });

  test("quick checks run side by side, builds one after the other", () => {
    const list = checks({ web: true, tools: true }, ["apps/web/page.tsx"]);
    assert.equal(labelled(list, "biome").light, true);
    assert.equal(labelled(list, "ruff check").light, true);
    assert.equal(labelled(list, "typecheck").light, undefined);
  });
});

describe("a run", () => {
  const { env, repo, write, cleanup } = scratchRepos("check-changed-test-");
  after(cleanup);

  /** A repository with a docs check that passes and a public-files check that prints a line and exits with `status`. */
  const project = (status = 0, files = {}) =>
    repo({
      "tools/check-public-files.sh": `echo "stub output"\nexit ${status}\n`,
      "tools/docs.mjs": "",
      "README.md": "r\n",
      ...files,
    });
  const run = (dir, ...args) => runWith({}, dir, ...args);
  const runWith = (extra, dir, ...args) => {
    const result = spawnSync(process.execPath, [SCRIPT, "--base", "main", ...args], {
      cwd: dir,
      env: { ...env, ...extra },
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
    assert.match(output, /skipped web build and playwright: CI runs it; pass --e2e/);
  });

  test("--compact prints the output of failed checks only, and names the whole log", () => {
    const passing = project(0);
    write(passing.dir, "docs/notes.md");
    assert.doesNotMatch(run(passing.dir, "--compact").output, /stub output/);
    const failing = project(1);
    write(failing.dir, "docs/notes.md");
    const { output } = run(failing.dir, "--compact");
    assert.match(output, /stub output/);
    assert.match(output, /whole output: .*public-files\.log/);
  });

  test("a second run of the same changes replays the passing result, until something changes", () => {
    const { dir } = project(0);
    write(dir, "docs/notes.md");
    assert.doesNotMatch(run(dir).output, /nothing ran again/);
    const again = run(dir);
    assert.equal(again.status, 0);
    assert.match(again.output, /nothing ran again/);
    assert.match(again.output, /^PASS: /m);
    assert.doesNotMatch(run(dir, "--no-cache").output, /nothing ran again/);
    write(dir, "docs/notes.md", "edited\n");
    assert.doesNotMatch(run(dir).output, /nothing ran again/);
  });

  test("a failed run is not remembered, and one that fails after a PASS forgets it", () => {
    const { dir } = project(1);
    write(dir, "docs/notes.md");
    assert.equal(run(dir).status, 1);
    assert.equal(run(dir).status, 1);
    // A check that fails only when STUB_FAIL is set: the same changes, so the same key, with another outcome.
    const flaky = project(0, { "tools/check-public-files.sh": 'test -z "$STUB_FAIL"\n' });
    write(flaky.dir, "docs/notes.md");
    assert.equal(run(flaky.dir).status, 0);
    assert.equal(runWith({ STUB_FAIL: "1" }, flaky.dir, "--no-cache").status, 1);
    assert.equal(runWith({ STUB_FAIL: "1" }, flaky.dir).status, 1);
  });

  test("names the pages about the changed code, but not one that changed with it", () => {
    const page = '---\npaths:\n  - "tools/perf/*.sh"\n---\n\n# A page\n';
    const { dir } = project(0, {
      "docs/operations/performance.md": page,
      "docs/operations/ci.md": page,
      "docs/operations/other.md": page.replace("perf", "release"),
    });
    write(dir, "tools/perf/run.sh");
    write(dir, "docs/operations/ci.md", `${page}\nEdited.\n`);
    const named = /^Pages about the changed code: docs\/operations\/performance\.md\. /m;
    assert.match(run(dir).output, named);
    // Also when the result is replayed.
    assert.match(run(dir).output, named);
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
