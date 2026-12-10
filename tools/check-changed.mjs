// Runs the checks that the changes of this branch can affect, and nothing else. Which checks that is comes from
// tools/changes.mjs, the same rules that pick the CI jobs; the checks themselves are the commands of those jobs.
// CI still runs every job a pull request touches; this is for checking a change before calling it done.
//
//   pnpm check:changed                  changes since the merge base with origin/main, committed or not
//   pnpm check:changed --base <ref>     compare with another branch or commit (also --base=<ref>)
//   pnpm check:changed --e2e            also the Playwright tests (pages, routing, translations, user flows)
//   pnpm check:changed --no-ios         skip the iOS simulator tests and the Xcode build (slow)
//   pnpm check:changed --strict         exit non-zero unless every selected check ran and passed
//   pnpm check:changed --dry-run        print the checks without running them
//
// The result is one of (a local result: CI decides the pull request):
//   PASS     every selected check ran and passed
//   PARTIAL  everything that ran passed, but checks were skipped on request (--no-ios)
//   BLOCKED  everything that ran passed, but checks could not run: a tool or prerequisite is missing
//   FAIL     a check failed
// Exit status: 1 for FAIL, 2 when the changes cannot be determined or the options are wrong, 3 for PARTIAL or
// BLOCKED with --strict, 0 otherwise.

import { spawnSync } from "node:child_process";
import { existsSync, readFileSync, realpathSync } from "node:fs";
import { fileURLToPath } from "node:url";
import { classify, git, localChanges } from "./changes.mjs";

const USAGE = readFileSync(new URL(import.meta.url), "utf8")
  .split("\n")
  .slice(4, 18)
  .map((line) => line.replace(/^\/\/ ?/, ""))
  .join("\n");

export function parseArgs(argv) {
  const options = { base: "origin/main", e2e: false, ios: true, strict: false, dryRun: false };
  for (let index = 0; index < argv.length; index++) {
    const arg = argv[index];
    // pnpm passes a "--" through (pnpm check:changed -- --e2e); it separates nothing here.
    if (arg === "--") continue;
    if (arg === "--base" || arg.startsWith("--base=")) {
      options.base = arg === "--base" ? argv[++index] : arg.slice("--base=".length);
      if (!options.base || options.base.startsWith("-")) throw new Error("--base needs a ref");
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

// Why Gradle cannot run here, or undefined. Gradle needs a JDK, and an Android SDK for every task because it
// configures the Android projects each time; the web build, typecheck and tests use it too, to build
// @aywabayan/core.
function gradleMissing(root) {
  const javaHome = process.env.JAVA_HOME;
  const java = javaHome ? existsSync(`${javaHome}/bin/java`) : succeeds("java", ["-version"]);
  if (!java) return javaHome ? `no JDK at JAVA_HOME (${javaHome})` : "no JDK";
  const properties = `${root}/local.properties`;
  const sdkDir = existsSync(properties)
    ? readFileSync(properties, "utf8")
        .match(/^sdk\.dir=(.+)$/m)?.[1]
        .trim()
    : undefined;
  const sdk = [process.env.ANDROID_HOME, process.env.ANDROID_SDK_ROOT, sdkDir].find(Boolean);
  if (!sdk || !existsSync(sdk)) {
    return "no Android SDK (ANDROID_HOME, or sdk.dir in local.properties, naming a folder that exists)";
  }
  return undefined;
}

// A port nothing listens on, so that Playwright's server cannot collide with another worktree's run.
function freePort() {
  const script =
    'const s=require("net").createServer().listen(0,()=>{console.log(s.address().port);s.close()})';
  return spawnSync(process.execPath, ["-e", script], { encoding: "utf8" }).stdout.trim();
}

// /usr/bin/xcodebuild exists on every Mac; without Xcode itself (Command Line Tools only) it just fails.
const hasXcode = () => process.platform === "darwin" && succeeds("xcodebuild", ["-version"]);

// The version CI pins for a linter it downloads (RUFF_VERSION, ZIZMOR_VERSION in ci.yml), or undefined.
function ciVersion(root, name) {
  const path = `${root}/.github/workflows/ci.yml`;
  if (!existsSync(path)) return undefined;
  return readFileSync(path, "utf8").match(new RegExp(`^ {2}${name}: "([^"]+)"`, "m"))?.[1];
}

// A linter CI downloads: the pinned version through uvx when possible, so local and CI results agree.
function pinned(root, tool, versionName, args) {
  const version = ciVersion(root, versionName);
  const uvx = has("uvx");
  if (version && uvx) return { command: ["uvx", `${tool}@${version}`, ...args] };
  if (has(tool)) return { command: [tool, ...args] };
  if (!uvx) return { missing: `neither uvx nor ${tool} installed` };
  return { missing: `no ${versionName} in ci.yml for uvx, and ${tool} not installed` };
}

// The change detection itself: its tests are quick and need nothing but git.
const DETECTION = /^tools\/(changes|check-changed|test-repo)(\.test)?\.mjs$/;

// Every check of an area, with the reason it cannot run, if any. `requested` marks a skip the user asked for,
// `optional` a check that is not selected unless asked for.
function plan(areas, files, options, root) {
  const checks = [{ label: "public files", command: ["sh", "tools/check-public-files.sh"] }];
  const add = (label, command, skip) => checks.push({ label, command, ...skip });

  // CI runs it on every change; here only when the UI code or the script itself can have changed the result.
  if (areas.web || areas.kotlin || files.includes("tools/check-rtl.sh")) {
    add("rtl", ["sh", "tools/check-rtl.sh"]);
  }

  if (files.some((file) => DETECTION.test(file))) {
    add("change detection tests", [
      process.execPath,
      "--test",
      "tools/changes.test.mjs",
      "tools/check-changed.test.mjs",
    ]);
  }

  if (areas.web) {
    const noModules = existsSync(`${root}/node_modules`)
      ? undefined
      : "no node_modules, run pnpm install";
    const noGradle = gradleMissing(root);
    const web = (label, command, needsGradle) => {
      const missing =
        noModules ??
        (needsGradle && noGradle ? `${noGradle}, needed to build @aywabayan/core` : undefined);
      add(label, command, missing ? { missing } : {});
    };
    web("biome", ["pnpm", "lint"]);
    web("sherif", ["pnpm", "check:deps"]);
    web("web build", ["pnpm", "build"], true);
    web("typecheck", ["pnpm", "typecheck"], true);
    web("web unit tests", ["pnpm", "test"], true);
    web("knip", ["pnpm", "knip"]);
    if (options.e2e) {
      web("playwright", ["pnpm", "e2e"], true);
      checks.at(-1).env = { PLAYWRIGHT_E2E_PORT: process.env.PLAYWRIGHT_E2E_PORT || freePort() };
    } else
      add("playwright", ["pnpm", "e2e"], {
        optional:
          "not selected; pass --e2e when pages, routing, translations or user flows changed",
      });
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
        ":apps:benchmark:compileBenchmarkReleaseKotlin",
        "lint",
        "--continue",
      ],
      gradleMissing(root) ? { missing: gradleMissing(root) } : {},
    );
  }

  if (areas.ios) {
    let skip = {};
    if (!options.ios) skip = { requested: "--no-ios" };
    else if (!hasXcode()) skip = { missing: "needs macOS with Xcode" };
    else if (gradleMissing(root)) skip = { missing: gradleMissing(root) };
    // On a machine whose simulators are shared, SIMPILOT_UDID names the one leased for this run (`simpilot
    // acquire`): the tests then use it instead of booting a simulator of their own.
    const device = process.env.SIMPILOT_UDID
      ? [`-Paywabayan.iosTestDevice=${process.env.SIMPILOT_UDID}`]
      : [];
    add("ios unit tests", ["./gradlew", "iosSimulatorArm64Test", "--continue", ...device], skip);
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

const NOTES = {
  PASS: "every selected check ran and passed",
  PARTIAL: "everything that ran passed, but some checks were skipped on request",
  BLOCKED: "everything that ran passed, but some checks could not run",
  FAIL: "a check failed",
};

/**
 * The result of a run from the lists of checks that passed, failed, were skipped on request (`requested`) or
 * could not run (`missing`). A failure outranks a missing check, which outranks a requested skip.
 */
export function verdict(results, strict) {
  let status = "PASS";
  if (results.failed.length > 0) status = "FAIL";
  else if (results.missing.length > 0) status = "BLOCKED";
  else if (results.requested.length > 0) status = "PARTIAL";
  let exitCode = 0;
  if (status === "FAIL") exitCode = 1;
  else if (status !== "PASS" && strict) exitCode = 3;
  return { status, note: NOTES[status], exitCode };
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
  // not turn every check on here; once committed, CI treats it as unknown and runs every job. --strict counts
  // it, so that a file meant for the change cannot be left out silently.
  const untracked = new Set(changes.untracked);
  const stray = options.strict
    ? []
    : classify(changes.files).unknown.filter((file) => untracked.has(file));
  const counted = changes.files.filter((file) => !stray.includes(file));
  const { areas, unknown } = classify(counted);
  console.log(`Changes since ${options.base} (${shortBase}):`);
  for (const file of changes.files) console.log(`  ${file}`);
  if (unknown.length > 0)
    console.log(`\nNo rule covers ${unknown.join(", ")}: every area is checked.`);
  if (stray.length > 0) {
    console.log(
      `\nUntracked and covered by no rule, so not counted: ${stray.join(", ")}. Delete or ignore them, or` +
        " commit them (or run with --strict), and every area is checked.",
    );
  }
  if (changes.indexDiffers.length > 0) {
    console.log(
      `\nStaged, then changed again in the working tree: ${changes.indexDiffers.join(", ")}. The checks run on` +
        " the working tree, not on what is staged for the next commit.",
    );
  }
  const affected = Object.entries(areas)
    .filter(([, on]) => on)
    .map(([area]) => area);
  console.log(`\nAffected: ${affected.join(", ") || "none"}`);

  const results = { passed: [], failed: [], requested: [], missing: [], optional: [] };
  for (const check of plan(areas, counted, options, root)) {
    const kind = ["optional", "requested", "missing"].find((name) => check[name]);
    if (kind) {
      console.log(`\n--> skipped ${check.label}: ${check[kind]}`);
      results[kind].push(`${check.label} (${check[kind]})`);
      continue;
    }
    console.log(`\n==> ${check.label}: ${check.command.join(" ")}`);
    if (options.dryRun) continue;
    const [command, ...args] = check.command;
    const { status, error } = spawnSync(command, args, {
      cwd: root,
      env: { ...process.env, ...check.env },
      stdio: "inherit",
    });
    if (error?.code === "ENOENT") {
      console.log(`--> ${command} not found`);
      results.missing.push(`${check.label} (${command} not found)`);
    } else {
      results[status === 0 ? "passed" : "failed"].push(check.label);
    }
  }
  if (options.dryRun) {
    console.log("\nDry run: nothing was checked.");
    return 0;
  }

  const list = (title, items) => {
    if (items.length > 0) console.log(`${title}:\n${items.map((item) => `  ${item}`).join("\n")}`);
  };
  console.log("\nSummary");
  list("passed", results.passed);
  list("not selected", results.optional);
  list("skipped on request", results.requested);
  list("could not run", results.missing);
  list("FAILED", results.failed);

  const { status, note, exitCode } = verdict(results, options.strict);
  console.log(`\n${status}: ${note}. A local result; CI runs the full jobs on the pull request.`);
  return exitCode;
}

// Run as a script, not imported by the tests (compared as real paths, see tools/changes.mjs).
if (
  process.argv[1] &&
  realpathSync(process.argv[1]) === realpathSync(fileURLToPath(import.meta.url))
) {
  process.exitCode = main(process.argv.slice(2));
}
