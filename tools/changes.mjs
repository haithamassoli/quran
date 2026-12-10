// Which CI areas a set of changed files affects. This is the one copy of the rules: the "changes" job of
// .github/workflows/ci.yml runs this file to decide which jobs run, and `pnpm check:changed`
// (tools/check-changed.mjs) imports it to decide which checks run locally.
//
//   node tools/changes.mjs ci                     in CI: diff the event's commits, print area=true|false lines
//   node tools/changes.mjs check-output <file>    in CI: fail unless <file> holds exactly those lines
//   node tools/changes.mjs classify <path>...     print the areas of the given paths
//
// A path that no area claims and that is not known to be inert affects every area: a new kind of file is
// checked by everything until a rule says otherwise. Plain Node, no dependencies.

import { execFileSync } from "node:child_process";
import { readFileSync, realpathSync } from "node:fs";
import { fileURLToPath } from "node:url";

export const AREAS = ["web", "kotlin", "ios", "tools", "swift", "workflows"];

// The CI workflow, and the rules below, can change what any job does.
const EVERYTHING = [/^\.github\/workflows\/ci\.yml$/, /^tools\/changes\.mjs$/];

// Gradle configures every project on every invocation, so the build setup is an input of the web, Kotlin and
// iOS jobs; the web job builds @aywabayan/core with Gradle.
const GRADLE = [
  /^gradle\//,
  /^build-logic\//,
  /(^|\/)[^/]+\.gradle\.kts$/,
  /^gradle\.properties$/,
  /^gradlew(\.bat)?$/,
];

const RULES = {
  web: [
    ...GRADLE,
    /^apps\/web\//,
    /^packages\//,
    // The Kotlin sources of @aywabayan/core: its JavaScript and its TypeScript declarations come from them.
    /^shared\/core\//,
    // "biome check ." formats and lints every file of a language it knows (scripts, JSON, CSS, HTML, GraphQL,
    // Vue, Svelte, Astro, GritQL) outside the folders biome.json excludes: the tools scripts, root
    // package.json, turbo.json, renovate.json, .vscode settings ... It also reads .editorconfig.
    /^(?!apps\/(android|ios)\/|shared\/[^/]+\/(src|schemas)\/).*\.([cm]?[jt]sx?|jsonc?|css|html|graphql|gql|vue|svelte|astro|grit)$/,
    /^\.editorconfig$/,
    /^pnpm-lock\.yaml$/,
    /^pnpm-workspace\.yaml$/,
    /^\.node-version$/,
    /^\.npmrc$/,
  ],
  kotlin: [
    ...GRADLE,
    /^shared\//,
    /^apps\/android\//,
    /^apps\/benchmark\//,
    /^\.editorconfig$/,
    // detekt and Android Lint configuration.
    /^config\//,
    // The shared/data JVM tests build their fixture databases from the frozen schemas of the pack builder.
    /^tools\/quran-data\/schema\//,
  ],
  ios: [...GRADLE, /^shared\//, /^apps\/ios\//],
  // ruff.toml has no "include", so ruff checks every Python file of the repository.
  tools: [/^tools\/quran-data\//, /^ruff\.toml$/, /\.py$/, /(^|\/)pyproject\.toml$/],
  swift: [/^apps\/ios\//, /^\.swiftlint\.yml$/],
  // Every workflow, and the actionlint and zizmor configuration.
  workflows: [/^\.github\//],
};

// Paths no CI job reads, once the rules above have had their say (a JSON file under .vscode is still linted).
// The public-files and rtl jobs run on every change, so they cover their own scripts. The tools/perf scripts
// run by hand on a Mac with a simulator or emulator, never in CI.
const INERT = [
  /^docs\//,
  /^\.(agents|claude|vscode)\//,
  /\.md$/,
  /^LICENSE$/,
  /^tools\/check-public-files\.sh$/,
  /^tools\/check-rtl\.sh$/,
  // Measurement scripts run by hand against a device or simulator.
  /^tools\/perf\/[^/]+\.(sh|swift)$/,
];

const matches = (patterns, path) => patterns.some((pattern) => pattern.test(path));

/**
 * The areas the given repository-relative paths affect, and the paths no rule knows (which turned every area
 * on).
 */
export function classify(paths) {
  const areas = Object.fromEntries(AREAS.map((area) => [area, false]));
  const unknown = [];
  for (const path of paths) {
    if (matches(EVERYTHING, path)) {
      for (const area of AREAS) areas[area] = true;
      continue;
    }
    let claimed = false;
    for (const area of AREAS) {
      if (matches(RULES[area], path)) {
        areas[area] = true;
        claimed = true;
      }
    }
    if (!claimed && !matches(INERT, path)) {
      unknown.push(path);
      for (const area of AREAS) areas[area] = true;
    }
  }
  return { areas, unknown };
}

/** Runs git and returns its output; throws with git's own message when it fails. */
export function git(args, cwd, env = process.env) {
  try {
    return execFileSync("git", args, {
      cwd,
      env,
      encoding: "utf8",
      // A large untracked folder or a mass rename lists more than the default 1 MiB of paths.
      maxBuffer: 256 * 1024 * 1024,
      stdio: ["ignore", "pipe", "pipe"],
    });
  } catch (error) {
    const detail = error.stderr?.toString().trim() || error.message;
    throw new Error(`git ${args.join(" ")} failed: ${detail}`);
  }
}

// -z separates paths with NUL and prints them unquoted, so Arabic file names come out as they are.
// --no-renames lists both the old and the new path of a moved file.
const splitNul = (output) => output.split("\0").filter(Boolean);

/** Files changed between two commits. */
function diffFiles(from, to) {
  return splitNul(git(["diff", "-z", "--no-renames", "--name-only", from, to]));
}

/**
 * Files changed on this branch since its merge base with `base`: committed, staged and unstaged changes, deleted
 * files, and untracked files that are not ignored (also listed on their own in `untracked`). Staged paths count
 * even when the working tree has been changed back. `indexDiffers` lists the staged files whose working-tree
 * copy is not what is staged: the checks run on the working tree, not on what would be committed. Throws when
 * any of it cannot be determined.
 */
export function localChanges(base, cwd, env = process.env) {
  let mergeBase;
  try {
    mergeBase = git(["merge-base", "HEAD", base], cwd, env).trim();
  } catch (error) {
    throw new Error(
      `Cannot find the merge base of HEAD and ${base}. Fetch it (git fetch origin) or pass --base <ref>.\n${error.message}`,
    );
  }
  const names = (...args) =>
    splitNul(git(["diff", "-z", "--no-renames", "--name-only", ...args], cwd, env));
  const workingTree = names(mergeBase);
  const index = names("--cached", mergeBase);
  const untracked = splitNul(git(["ls-files", "-z", "--others", "--exclude-standard"], cwd, env));
  const staged = new Set(names("--cached"));
  const indexDiffers = names().filter((file) => staged.has(file));
  const files = [...new Set([...workingTree, ...index, ...untracked])].sort();
  return { mergeBase, files, untracked, indexDiffers };
}

// CI: the commits of the event. A pull request is checked out as its merge commit, whose first parent is the
// base branch; a push is compared with the commit the branch pointed at before it. When the diff cannot be
// computed every area runs, so a failure here can only cost time, never skip a job.
function ciChanges() {
  const event = process.env.GITHUB_EVENT_NAME;
  if (event === "pull_request") return diffFiles("HEAD^1", "HEAD");
  const before = process.env.BEFORE_SHA ?? "";
  if (event === "push" && /^[0-9a-f]{40}$/.test(before) && !/^0+$/.test(before)) {
    git(["fetch", "--no-tags", "--depth=1", "origin", before]);
    return diffFiles(before, "HEAD");
  }
  throw new Error(`no commit to compare with for a ${event || "local"} run`);
}

function printAreas(areas) {
  for (const area of AREAS) console.log(`${area}=${areas[area]}`);
}

/**
 * The problems of a `ci` output, empty when it is exactly one `<area>=true|false` line per area. The CI step
 * fails on any problem: an area without a line would have no output, and its job would be skipped.
 */
export function checkAreasOutput(text) {
  const lines = text.split("\n").filter((line) => line !== "");
  const problems = lines
    .filter((line) => !/^[a-z]+=(true|false)$/.test(line))
    .map((line) => `malformed line: ${JSON.stringify(line)}`);
  for (const area of AREAS) {
    const count = lines.filter((line) => line.startsWith(`${area}=`)).length;
    if (count !== 1) problems.push(`${area}: ${count} lines, expected 1`);
  }
  for (const line of lines) {
    const name = line.split("=")[0];
    if (/^[a-z]+=/.test(line) && !AREAS.includes(name)) problems.push(`unknown area: ${name}`);
  }
  return problems;
}

function main(argv) {
  const [command, ...rest] = argv;
  if (command === "ci") {
    let result;
    try {
      const files = ciChanges();
      console.error(`Changed files:\n${files.map((file) => `  ${file}`).join("\n")}`);
      result = classify(files);
    } catch (error) {
      console.error(`::warning::Change detection failed, running every job: ${error.message}`);
      result = { areas: Object.fromEntries(AREAS.map((area) => [area, true])), unknown: [] };
    }
    if (result.unknown.length > 0) {
      console.error(`Not covered by any rule, so every job runs: ${result.unknown.join(", ")}`);
    }
    printAreas(result.areas);
    return 0;
  }
  if (command === "check-output") {
    const problems = checkAreasOutput(readFileSync(rest[0], "utf8"));
    for (const problem of problems) console.error(`::error::Change detection output: ${problem}`);
    return problems.length === 0 ? 0 : 1;
  }
  if (command === "classify") {
    const { areas, unknown } = classify(rest);
    printAreas(areas);
    if (unknown.length > 0) console.log(`unknown=${unknown.join(",")}`);
    return 0;
  }
  console.error("Usage: node tools/changes.mjs ci | check-output <file> | classify <path>...");
  return 2;
}

// Run as a script, not imported. Compared as real paths: a checkout reached through a symlink (macOS /tmp, some
// runners) must still run, or CI would get no output and skip every job.
if (
  process.argv[1] &&
  realpathSync(process.argv[1]) === realpathSync(fileURLToPath(import.meta.url))
) {
  process.exitCode = main(process.argv.slice(2));
}
