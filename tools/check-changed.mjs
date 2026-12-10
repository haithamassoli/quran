// Runs the checks that the changes of this branch can affect, and nothing else. Which checks that is comes from
// tools/changes.mjs, the same rules that pick the CI jobs; the checks themselves are the commands of those jobs.
// CI still runs every job a pull request touches; this is for checking a change before calling it done.
//
//   pnpm check:changed                  changes since the merge base with origin/main, committed or not
//   pnpm check:changed --base <ref>     compare with another branch or commit
//   pnpm check:changed --e2e            also the Playwright tests, when the web app is affected
//   pnpm check:changed --no-ios         skip the iOS simulator tests and the Xcode build (slow)
//   pnpm check:changed --strict         exit non-zero unless every affected check ran and passed
//   pnpm check:changed --dry-run        print the checks without running them
//
// The result is one of:
//   PASS     every affected check ran and passed
//   PARTIAL  everything that ran passed, but checks were skipped on request (--no-ios)
//   BLOCKED  everything that ran passed, but checks could not run: a tool or prerequisite is missing
//   FAIL     a check failed
// Exit status: 1 for FAIL, 2 when the changes cannot be determined or the options are wrong, 3 for PARTIAL or
// BLOCKED with --strict, 0 otherwise.

import { spawnSync } from "node:child_process";
import { existsSync, readFileSync } from "node:fs";
import { classify, git, localChanges } from "./changes.mjs";

const USAGE = readFileSync(new URL(import.meta.url), "utf8")
  .split("\n")
  .slice(4, 18)
  .map((line) => line.replace(/^\/\/ ?/, ""))
  .join("\n");

function parseArgs(argv) {
  const options = { base: "origin/main", e2e: false, ios: true, strict: false, dryRun: false };
  for (let index = 0; index < argv.length; index++) {
    const arg = argv[index];
    if (arg === "--base") {
      options.base = argv[++index];
      if (!options.base) throw new Error("--base needs a ref");
    } else if (arg === "--e2e") options.e2e = true;
    else if (arg === "--no-ios") options.ios = false;
    else if (arg === "--strict") options.strict = true;
    else if (arg === "--dry-run") options.dryRun = true;
    else if (arg === "-h" || arg === "--help") options.help = true;
    else throw new Error(`Unknown option: ${arg} (see --help)`);
  }
  return options;
}

const succeeds = (command, args) =>
  spawnSync(command, args, { stdio: "ignore", shell: false }).status === 0;
const has = (tool) => succeeds("sh", ["-c", `command -v ${tool}`]);

// Gradle needs a JDK; the web build, typecheck and tests need one too, because they build @aywabayan/core with
// Gradle (the same test as the lefthook jobs).
const hasJava = () => Boolean(process.env.JAVA_HOME) || succeeds("java", ["-version"]);

// The version CI pins for a linter it downloads (RUFF_VERSION, ZIZMOR_VERSION in ci.yml), or undefined.
function ciVersion(root, name) {
  const workflow = readFileSync(`${root}/.github/workflows/ci.yml`, "utf8");
  return workflow.match(new RegExp(`^ {2}${name}: "([^"]+)"`, "m"))?.[1];
}

// A linter CI downloads: the pinned version through uvx when possible, so local and CI results agree.
function pinned(root, tool, versionName, args) {
  const version = ciVersion(root, versionName);
  if (version && has("uvx")) return { command: ["uvx", `${tool}@${version}`, ...args] };
  if (has(tool)) return { command: [tool, ...args] };
  return { missing: `neither uvx nor ${tool} installed` };
}

// Every check of an area, with the reason it cannot run, if any. `requested` marks a skip the user asked for.
function plan(areas, options, root) {
  const checks = [{ label: "public files", command: ["sh", "tools/check-public-files.sh"] }];
  const add = (label, command, skip) => checks.push({ label, command, ...skip });

  if (areas.web) {
    const noModules = { missing: "no node_modules, run pnpm install" };
    const noJava = { missing: "no JDK, needed to build @aywabayan/core" };
    const web = (label, command, needsJava) =>
      add(
        label,
        command,
        existsSync(`${root}/node_modules`) ? (needsJava && !hasJava() ? noJava : {}) : noModules,
      );
    web("biome", ["pnpm", "lint"]);
    web("sherif", ["pnpm", "check:deps"]);
    web("web build", ["pnpm", "build"], true);
    web("typecheck", ["pnpm", "typecheck"], true);
    web("web unit tests", ["pnpm", "test"], true);
    web("knip", ["pnpm", "knip"]);
    if (options.e2e) web("playwright", ["pnpm", "e2e"], true);
  }

  if (areas.kotlin) {
    // The tasks of the kotlin job in one Gradle run. Modules whose inputs did not change are up to date or come
    // from the build cache, so only what the change can affect does real work.
    add(
      "kotlin",
      [
        "./gradlew",
        "spotlessCheck",
        "detekt",
        "jvmTest",
        "jsTest",
        "testAndroidHostTest",
        ":apps:android:assembleDebug",
        "lint",
        "--continue",
      ],
      hasJava() ? {} : { missing: "no JDK" },
    );
  }

  if (areas.ios) {
    let skip = {};
    if (!options.ios) skip = { requested: "--no-ios" };
    else if (process.platform !== "darwin" || !has("xcodebuild"))
      skip = { missing: "needs macOS with Xcode" };
    else if (!hasJava()) skip = { missing: "no JDK" };
    add("ios unit tests", ["./gradlew", "iosSimulatorArm64Test", "--continue"], skip);
    // A generic destination needs no simulator. ARCHS=arm64: the shared modules have no x86_64 simulator target.
    add(
      "xcode build",
      [
        "xcodebuild",
        "-quiet",
        "-project",
        "apps/ios/iosApp.xcodeproj",
        "-scheme",
        "iosApp",
        "-configuration",
        "Debug",
        "-destination",
        "generic/platform=iOS Simulator",
        "ARCHS=arm64",
        "CODE_SIGNING_ALLOWED=NO",
        "build",
      ],
      skip,
    );
  }

  if (areas.tools) {
    const check = pinned(root, "ruff", "RUFF_VERSION", ["check"]);
    const format = pinned(root, "ruff", "RUFF_VERSION", ["format", "--check", "--diff"]);
    add("ruff check", check.command, check);
    add("ruff format", format.command, format);
    add(
      "pack builder tests",
      ["python3", "-I", "tools/quran-data/test_build_data.py"],
      has("python3") ? {} : { missing: "python3 not installed" },
    );
  }

  if (areas.swift) {
    add(
      "swiftlint",
      ["swiftlint", "lint", "--strict", "--quiet"],
      has("swiftlint") ? {} : { missing: "swiftlint not installed" },
    );
  }

  if (areas.workflows) {
    add(
      "actionlint",
      ["actionlint"],
      has("actionlint") ? {} : { missing: "actionlint not installed" },
    );
    // --offline: the online audits need a GitHub token; CI runs them.
    const zizmor = pinned(root, "zizmor", "ZIZMOR_VERSION", ["--offline", ".github"]);
    add("zizmor", zizmor.command, zizmor);
  }

  return checks;
}

function main(argv) {
  let options;
  try {
    options = parseArgs(argv);
  } catch (error) {
    console.error(error.message);
    return 2;
  }
  if (options.help) {
    console.log(USAGE);
    return 0;
  }

  let root;
  let changes;
  try {
    root = git(["rev-parse", "--show-toplevel"]).trim();
    changes = localChanges(options.base, root);
  } catch (error) {
    console.error(`Cannot tell what changed, so nothing was checked.\n${error.message}`);
    return 2;
  }

  const shortBase = changes.mergeBase.slice(0, 7);
  if (changes.files.length === 0) {
    console.log(`No changes since ${options.base} (${shortBase}). PASS: nothing to check.`);
    return 0;
  }

  // An untracked file no rule covers is more likely a stray note or log than part of the change, so it does
  // not turn every check on here. Once committed, CI treats it as unknown and runs every job.
  const untracked = new Set(changes.untracked);
  const stray = classify(changes.files).unknown.filter((file) => untracked.has(file));
  const counted = changes.files.filter((file) => !stray.includes(file));
  const { areas, unknown } = classify(counted);
  console.log(`Changes since ${options.base} (${shortBase}):`);
  for (const file of changes.files) console.log(`  ${file}`);
  if (unknown.length > 0)
    console.log(`\nNo rule covers ${unknown.join(", ")}: every area is checked.`);
  if (stray.length > 0) {
    console.log(
      `\nUntracked and covered by no rule, so not counted: ${stray.join(", ")}. Delete or ignore them, or` +
        " commit them, and CI will run every job.",
    );
  }
  const affected = Object.entries(areas)
    .filter(([, on]) => on)
    .map(([area]) => area);
  console.log(`\nAffected: ${affected.join(", ") || "none"}`);

  const results = { passed: [], failed: [], requested: [], missing: [] };
  for (const check of plan(areas, options, root)) {
    if (check.requested || check.missing) {
      const kind = check.requested ? "requested" : "missing";
      console.log(`\n--> skipped ${check.label}: ${check[kind]}`);
      results[kind].push(`${check.label} (${check[kind]})`);
      continue;
    }
    console.log(`\n==> ${check.label}: ${check.command.join(" ")}`);
    if (options.dryRun) continue;
    const [command, ...args] = check.command;
    const { status, error } = spawnSync(command, args, { cwd: root, stdio: "inherit" });
    if (error?.code === "ENOENT") {
      console.log(`--> ${command} not found`);
      results.missing.push(`${check.label} (${command} not found)`);
    } else {
      results[status === 0 ? "passed" : "failed"].push(check.label);
    }
  }
  if (options.dryRun) return 0;

  const list = (title, items) => {
    if (items.length > 0) console.log(`${title}:\n${items.map((item) => `  ${item}`).join("\n")}`);
  };
  console.log("\nSummary");
  list("passed", results.passed);
  list("skipped on request", results.requested);
  list("could not run", results.missing);
  list("FAILED", results.failed);

  let status = "PASS";
  if (results.failed.length > 0) status = "FAIL";
  else if (results.missing.length > 0) status = "BLOCKED";
  else if (results.requested.length > 0) status = "PARTIAL";
  const notes = {
    PASS: "every affected check ran and passed",
    PARTIAL: "everything that ran passed, but some checks were skipped on request",
    BLOCKED: "everything that ran passed, but some checks could not run",
    FAIL: "a check failed",
  };
  console.log(`\n${status}: ${notes[status]}`);

  if (status === "FAIL") return 1;
  if (status !== "PASS" && options.strict) return 3;
  return 0;
}

process.exitCode = main(process.argv.slice(2));
