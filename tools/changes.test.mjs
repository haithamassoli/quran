// Tests of tools/changes.mjs: the area rules, and how changed files are listed from git. They build small
// throwaway repositories and need nothing but git. CI runs them in the "changes" job:
//
//   node --test tools/changes.test.mjs

import assert from "node:assert/strict";
import { execFileSync } from "node:child_process";
import { mkdirSync, mkdtempSync, renameSync, rmSync, symlinkSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { dirname, join } from "node:path";
import { after, describe, test } from "node:test";
import { fileURLToPath } from "node:url";
import { AREAS, classify, localChanges } from "./changes.mjs";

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
    ["apps/ios/iosApp/AyWaBayanApp.swift", ["ios", "swift"]],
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
      "docs/rtl.md",
      ".agents/skills/verify-ios/SKILL.md",
      ".claude/skills",
      "tools/check-public-files.sh",
    ]) {
      assert.deepEqual(on([path]), [], path);
    }
  });

  test("a Markdown file inside an area still counts for it", () => {
    assert.deepEqual(on(["apps/web/AGENTS.md"]), ["web"]);
  });

  test("a path no rule knows affects every area and is reported", () => {
    const { areas, unknown } = classify(["docs/rtl.md", ".gitignore", "lefthook.yml"]);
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
  const scratch = mkdtempSync(join(tmpdir(), "changes-test-"));
  after(() => rmSync(scratch, { recursive: true, force: true }));

  // Isolated from the user's git configuration, so hooks, signing or a global excludes file cannot interfere,
  // and from any repository around the temporary folder (GIT_CEILING_DIRECTORIES).
  const env = {
    ...process.env,
    GIT_CEILING_DIRECTORIES: scratch,
    GIT_CONFIG_GLOBAL: "/dev/null",
    GIT_CONFIG_NOSYSTEM: "1",
    GIT_AUTHOR_NAME: "test",
    GIT_AUTHOR_EMAIL: "test@example.com",
    GIT_COMMITTER_NAME: "test",
    GIT_COMMITTER_EMAIL: "test@example.com",
  };

  let count = 0;
  /** A repository whose main branch holds `files`, with a branch "work" checked out. */
  function repo(files) {
    const dir = join(scratch, `repo${count++}`);
    mkdirSync(dir);
    const run = (...args) => execFileSync("git", args, { cwd: dir, env, stdio: "pipe" });
    run("init", "-q", "-b", "main");
    for (const [path, content] of Object.entries(files)) write(dir, path, content);
    run("add", "-A");
    run("commit", "-q", "-m", "base");
    run("switch", "-q", "-c", "work");
    return { dir, run };
  }
  const write = (dir, path, content = "x\n") => {
    mkdirSync(dirname(join(dir, path)), { recursive: true });
    writeFileSync(join(dir, path), content);
  };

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

  test("a failing git command is an error, not an empty list", () => {
    const notARepo = join(scratch, "not-a-repo");
    mkdirSync(notARepo);
    assert.throws(() => localChanges("main", notARepo, env), /git merge-base HEAD main failed/);
  });
});
