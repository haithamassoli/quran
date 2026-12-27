// Tests of tools/changes.mjs: the area rules, and how changed files are listed from git. They build small
// throwaway repositories and need nothing but git. CI runs them in the "changes" job:
//
//   node --test tools/changes.test.mjs

import assert from "node:assert/strict";
import { execFileSync } from "node:child_process";
import { mkdirSync, mkdtempSync, renameSync, rmSync, symlinkSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { after, describe, test } from "node:test";
import { fileURLToPath } from "node:url";
import { AREAS, checkAreasOutput, classify, localChanges } from "./changes.mjs";
import { scratchRepos } from "./test-repo.mjs";

const CHANGES = fileURLToPath(new URL("changes.mjs", import.meta.url));

/** The areas that are on, in AREAS order. */
const on = (paths) => {
  const { areas } = classify(paths);
  return AREAS.filter((area) => areas[area]);
};

describe("classify", () => {
  const cases = [
    ["apps/web/src/app/page.tsx", ["web"]],
    ["packages/ui/src/button.tsx", ["web"]],
    ["shared/core/src/commonMain/kotlin/AyahKey.kt", ["web", "kotlin", "ios"]],
    ["shared/ui/src/commonMain/kotlin/app/App.kt", ["kotlin", "ios"]],
    ["shared/data/src/commonMain/kotlin/db/Database.kt", ["kotlin", "ios"]],
    ["apps/android/src/main/AndroidManifest.xml", ["kotlin"]],
    [
      "apps/benchmark/src/main/kotlin/com/haithamassoli/aywabayan/benchmark/PagerBenchmark.kt",
      ["kotlin"],
    ],
    ["apps/benchmark/build.gradle.kts", ["web", "kotlin", "ios"]],
    ["tools/perf/android-bench.sh", []],
    ["apps/ios/iosApp/AyWaBayanApp.swift", ["ios", "swift"]],
    ["apps/ios/Configuration/Config.xcconfig", ["kotlin", "ios", "swift"]],
    ["tools/quran-data/build_data.py", ["tools"]],
    ["tools/quran-data/schema/core.sql", ["kotlin", "tools"]],
    ["gradle/libs.versions.toml", ["web", "kotlin", "ios"]],
    ["build-logic/src/main/kotlin/Lint.kt", ["web", "kotlin", "ios"]],
    ["shared/data/build.gradle.kts", ["web", "kotlin", "ios"]],
    ["settings.gradle.kts", ["web", "kotlin", "ios"]],
    ["package.json", ["web"]],
    ["pnpm-lock.yaml", ["web"]],
    ["config/detekt/detekt.yml", ["kotlin"]],
    ["ruff.toml", ["tools"]],
    [".swiftlint.yml", ["swift"]],
    [".github/workflows/codeql.yml", ["workflows"]],
    [".github/workflows/ci.yml", AREAS],
    ["tools/changes.mjs", AREAS],
    // Biome lints these, so the web job runs for them.
    ["tools/check-changed.mjs", ["web"]],
    ["tools/changes.test.mjs", ["web"]],
    ["tools/quran-data/realm/dump.cjs", ["web", "tools"]],
    [".vscode/settings.json", ["web"]],
    [".editorconfig", ["web", "kotlin"]],
    ["docs/diagram.html", ["web"]],
    ["docs/privacy.md", ["web"]],
    [".agents/skills/x/schema.graphql", ["web"]],
    // ruff checks every Python file.
    [".agents/skills/x/run.py", ["tools"]],
    ["apps/ios/scripts/gen.py", ["ios", "tools", "swift"]],
    // biome.json leaves these folders out.
    ["shared/data/schemas/db/1.json", ["kotlin", "ios"]],
    ["apps/ios/iosApp/Assets.xcassets/Contents.json", ["ios", "swift"]],
  ];
  for (const [path, expected] of cases) {
    test(path, () => assert.deepEqual(on([path]), expected));
  }

  test("paths nothing reads affect no area", () => {
    for (const path of [
      "README.md",
      "AGENTS.md",
      "docs/internals/rtl.md",
      ".claude/rules/internals",
      ".agents/skills/verify-ios/SKILL.md",
      ".claude/skills",
      "tools/check-public-files.sh",
      "tools/check-rtl.sh",
      "tools/perf/ios-footprint.sh",
      "tools/perf/ios-memory-warning.swift",
      "tools/perf/README.md",
    ]) {
      assert.deepEqual(on([path]), [], path);
    }
  });

  test("a Markdown file inside an area still counts for it", () => {
    assert.deepEqual(on(["apps/web/AGENTS.md"]), ["web"]);
  });

  test("a path no rule knows affects every area and is reported", () => {
    const { areas, unknown } = classify(["docs/README.md", ".gitignore", "lefthook.yml"]);
    assert.deepEqual(unknown, [".gitignore", "lefthook.yml"]);
    assert.ok(AREAS.every((area) => areas[area]));
  });

  test("areas of several paths add up", () => {
    assert.deepEqual(on(["apps/android/build.gradle.kts", "ruff.toml", ".swiftlint.yml"]), [
      "web",
      "kotlin",
      "ios",
      "tools",
      "swift",
    ]);
  });

  test("Arabic file names are classified like any other", () => {
    assert.deepEqual(on(["apps/web/messages/عربي.json"]), ["web"]);
  });

  test("no changes, no areas", () => {
    assert.deepEqual(classify([]), {
      areas: Object.fromEntries(AREAS.map((area) => [area, false])),
      unknown: [],
    });
  });
});

test("runs as a script when reached through a symlink", () => {
  const scratch = mkdtempSync(join(tmpdir(), "changes-link-"));
  try {
    const link = join(scratch, "repo");
    symlinkSync(fileURLToPath(new URL("..", import.meta.url)), link);
    const output = execFileSync(
      process.execPath,
      [join(link, "tools/changes.mjs"), "classify", "apps/web/page.tsx"],
      { encoding: "utf8" },
    );
    assert.match(output, /^web=true$/m);
  } finally {
    rmSync(scratch, { recursive: true, force: true });
  }
});

describe("localChanges", () => {
  const { scratch, env, repo, write, cleanup } = scratchRepos("changes-test-");
  after(cleanup);

  test("lists committed, staged, unstaged and untracked changes", () => {
    const { dir, run } = repo({ "a.txt": "a\n", "b.txt": "b\n", "c.txt": "c\n" });
    write(dir, "committed.txt");
    run("add", "committed.txt");
    run("commit", "-q", "-m", "work");
    write(dir, "a.txt", "staged\n");
    run("add", "a.txt");
    write(dir, "b.txt", "unstaged\n");
    write(dir, "untracked.txt");
    assert.deepEqual(localChanges("main", dir, env).files, [
      "a.txt",
      "b.txt",
      "committed.txt",
      "untracked.txt",
    ]);
  });

  test("lists deleted files, and both paths of a renamed one", () => {
    const { dir, run } = repo({ "apps/ios/Old.swift": "let a = 1\n", "gone.txt": "g\n" });
    mkdirSync(join(dir, "shared"), { recursive: true });
    renameSync(join(dir, "apps/ios/Old.swift"), join(dir, "shared/New.swift"));
    rmSync(join(dir, "gone.txt"));
    run("add", "-A");
    run("commit", "-q", "-m", "move");
    const { files } = localChanges("main", dir, env);
    assert.deepEqual(files, ["apps/ios/Old.swift", "gone.txt", "shared/New.swift"]);
    // The old path keeps the Swift lint in play, as in CI.
    assert.ok(classify(files).areas.swift);
  });

  test("lists Arabic file names unquoted", () => {
    const { dir } = repo({ "README.md": "r\n" });
    write(dir, "apps/web/messages/عربي.json", "{}\n");
    assert.deepEqual(localChanges("main", dir, env).files, ["apps/web/messages/عربي.json"]);
  });

  test("ignores files that .gitignore excludes", () => {
    const { dir } = repo({ ".gitignore": "build/\n" });
    write(dir, "build/out.txt");
    assert.deepEqual(localChanges("main", dir, env).files, []);
  });

  test("an unchanged branch has no changes", () => {
    const { dir } = repo({ "a.txt": "a\n" });
    assert.deepEqual(localChanges("main", dir, env).files, []);
  });

  test("an unknown base is an error, not an empty list", () => {
    const { dir } = repo({ "a.txt": "a\n" });
    write(dir, "b.txt");
    assert.throws(() => localChanges("no-such-branch", dir, env), /Cannot find the merge base/);
  });

  test("lists a staged change that the working tree changed back", () => {
    const { dir, run } = repo({ "apps/web/page.tsx": "a\n" });
    write(dir, "apps/web/page.tsx", "staged\n");
    run("add", "apps/web/page.tsx");
    write(dir, "apps/web/page.tsx", "a\n");
    const changes = localChanges("main", dir, env);
    assert.deepEqual(changes.files, ["apps/web/page.tsx"]);
    assert.deepEqual(changes.indexDiffers, ["apps/web/page.tsx"]);
  });

  test("reports staged files whose working-tree copy differs, and no others", () => {
    const { dir, run } = repo({ "a.txt": "a\n", "b.txt": "b\n" });
    write(dir, "a.txt", "staged\n");
    write(dir, "b.txt", "staged\n");
    run("add", "a.txt", "b.txt");
    write(dir, "a.txt", "changed again\n");
    assert.deepEqual(localChanges("main", dir, env).indexDiffers, ["a.txt"]);
  });

  test("a failing git command is an error, not an empty list", () => {
    const notARepo = join(scratch, "not-a-repo");
    mkdirSync(notARepo);
    assert.throws(() => localChanges("main", notARepo, env), /git merge-base HEAD main failed/);
  });
});

describe("checkAreasOutput", () => {
  const valid = AREAS.map((area) => `${area}=false`).join("\n");

  test("accepts one true or false line per area", () => {
    assert.deepEqual(checkAreasOutput(`${valid}\n`), []);
  });

  test("rejects a missing area", () => {
    const text = valid.replace("kotlin=false\n", "");
    assert.deepEqual(checkAreasOutput(text), ["kotlin: 0 lines, expected 1"]);
  });

  test("rejects a repeated area", () => {
    assert.deepEqual(checkAreasOutput(`${valid}\nios=true`), ["ios: 2 lines, expected 1"]);
  });

  test("rejects a value that is not true or false", () => {
    const problems = checkAreasOutput(valid.replace("swift=false", "swift=yes"));
    assert.deepEqual(problems, ['malformed line: "swift=yes"']);
  });

  test("rejects an unknown area and stray text", () => {
    const problems = checkAreasOutput(`${valid}\nandroid=true\nwarning: something`);
    assert.deepEqual(problems, ['malformed line: "warning: something"', "unknown area: android"]);
  });

  test("rejects empty output", () => {
    assert.equal(checkAreasOutput("").length, AREAS.length);
  });
});

describe("ci", () => {
  const { env, repo, write, cleanup } = scratchRepos("changes-ci-");
  after(cleanup);

  const ci = (dir, extra) =>
    execFileSync(process.execPath, [CHANGES, "ci"], {
      cwd: dir,
      env: { ...env, ...extra },
      encoding: "utf8",
      stdio: ["ignore", "pipe", "pipe"],
    });

  test("a pull request is compared with the first parent of its merge commit", () => {
    const { dir, run } = repo({ "README.md": "r\n" });
    write(dir, "apps/web/page.tsx");
    run("add", "-A");
    run("commit", "-q", "-m", "work");
    run("switch", "-q", "main");
    run("merge", "-q", "--no-ff", "-m", "merge", "work");
    const output = ci(dir, { GITHUB_EVENT_NAME: "pull_request" });
    assert.deepEqual(checkAreasOutput(output), []);
    assert.match(output, /^web=true$/m);
    assert.match(output, /^kotlin=false$/m);
  });

  test("turns every area on when there is nothing to compare with", () => {
    const { dir } = repo({ "README.md": "r\n" });
    const output = ci(dir, { GITHUB_EVENT_NAME: "push", BEFORE_SHA: "0".repeat(40) });
    assert.deepEqual(checkAreasOutput(output), []);
    for (const area of AREAS) assert.match(output, new RegExp(`^${area}=true$`, "m"));
  });

  test("turns every area on when git fails", () => {
    const { dir } = repo({ "README.md": "r\n" });
    // The pushed-over commit does not exist, so fetching it fails.
    const output = ci(dir, { GITHUB_EVENT_NAME: "push", BEFORE_SHA: "1".repeat(40) });
    for (const area of AREAS) assert.match(output, new RegExp(`^${area}=true$`, "m"));
  });

  test("check-output fails on incomplete output", () => {
    const { dir } = repo({ "README.md": "r\n" });
    write(dir, "areas", "web=true\n");
    assert.throws(() =>
      execFileSync(process.execPath, [CHANGES, "check-output", "areas"], {
        cwd: dir,
        stdio: "pipe",
      }),
    );
  });
});
