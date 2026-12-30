// Runs the checks that the changes of this branch can affect, and nothing else. Which checks that is comes from
// tools/changes.mjs, the same rules that pick the CI jobs. CI still runs every job a pull request touches; this
// is for checking a change before calling it done.
//
//   pnpm check:changed                  the fast set: what the changes can break, each on one target (below)
//   pnpm check:changed --full           what the CI jobs run for these changes, Playwright and iOS included
//                                       (not the real-pack job: it uses the pack in build/quran-pack, if any)
//   pnpm check:changed --e2e            also the Playwright tests (pages, routing, translations, user flows)
//   pnpm check:changed --ios            also the iOS simulator tests and the Xcode build after a shared/ change
//   pnpm check:changed --no-ios         no iOS checks at all, not even for a change in apps/ios (slow)
//   pnpm check:changed --compact        print the output of failed checks only, cut to its end (for agents)
//   pnpm check:changed --no-cache       run even when the last passing run checked exactly these changes
//   pnpm check:changed --base <ref>     compare with another branch or commit (also --base=<ref>)
//   pnpm check:changed --strict         exit non-zero unless every selected check ran and passed
//   pnpm check:changed --dry-run        print the checks without running them
//
// The fast set runs the shared Kotlin tests on the JVM (shared/ui on the Android host, it has no JVM target),
// the Android app's unit tests and a compile of the app, the web typecheck, unit tests and lint, and the app
// build and Swift tests only when apps/ios changed (pnpm test runs the Kotlin/JS tests of shared/core, which the web app
// imports). It leaves to CI (and --full) Android Lint, the Android host and iOS runs of the shared tests, the
// APK, the benchmarks and the web production build: they take minutes and fail rarely once the fast set passes.
// The summary lists what it left out. It also names the pages of docs/ about the changed code that did not change:
// no check can tell whether what they say is still true.
//
// The result is one of (a local result: CI decides the pull request):
//   PASS     every selected check ran and passed
//   PARTIAL  everything that ran passed, but checks were skipped on request (--no-ios)
//   BLOCKED  everything that ran passed, but checks could not run: a tool or prerequisite is missing
//   FAIL     a check failed
// Exit status: 1 for FAIL, 2 when the changes cannot be determined or the options are wrong, 3 for PARTIAL or
// BLOCKED with --strict, 0 otherwise.

import { spawn, spawnSync } from "node:child_process";
import { createHash } from "node:crypto";
import {
  createWriteStream,
  existsSync,
  mkdirSync,
  mkdtempSync,
  readdirSync,
  readFileSync,
  renameSync,
  rmSync,
  writeFileSync,
} from "node:fs";
import { availableParallelism } from "node:os";
import { resolve } from "node:path";
import { classify, git, localChanges } from "./changes.mjs";
import { pagesToReread } from "./docs.mjs";

// The usage is the comment at the top of this file, from its fifth line.
const HEADER = readFileSync(new URL(import.meta.url), "utf8").split("\n");
const USAGE = HEADER.slice(
  4,
  HEADER.findIndex((line) => !line.startsWith("//")),
)
  .map((line) => line.replace(/^\/\/ ?/, ""))
  .join("\n");

export function parseArgs(argv) {
  const options = {
    base: "origin/main",
    full: false,
    e2e: false,
    ios: undefined,
    compact: false,
    cache: true,
    strict: false,
    dryRun: false,
  };
  for (let index = 0; index < argv.length; index++) {
    const arg = argv[index];
    // pnpm passes a "--" through (pnpm check:changed -- --e2e); it separates nothing here.
    if (arg === "--") continue;
    if (arg === "--base" || arg.startsWith("--base=")) {
      options.base = arg === "--base" ? argv[++index] : arg.slice("--base=".length);
      if (!options.base || options.base.startsWith("-")) throw new Error("--base needs a ref");
    } else if (arg === "--full") options.full = true;
    else if (arg === "--e2e") options.e2e = true;
    else if (arg === "--ios") options.ios = true;
    else if (arg === "--no-ios") options.ios = false;
    else if (arg === "--compact") options.compact = true;
    else if (arg === "--no-cache") options.cache = false;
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
// configures the Android projects each time; the web typecheck and tests use it too, to build @aywabayan/core.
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

// The version CI pins for a linter it downloads (RUFF_VERSION, ZIZMOR_VERSION in ci.yml), or undefined.
function ciVersion(root, name) {
  const path = `${root}/.github/workflows/ci.yml`;
  if (!existsSync(path)) return undefined;
  return readFileSync(path, "utf8").match(new RegExp(`^ {2}${name}: "([^"]+)"`, "m"))?.[1];
}

/**
 * What the machine has, looked up once: the plan only reads this, so the tests can hand it a made-up machine.
 * `gradle` is why Gradle cannot run, or undefined.
 */
function probe(root) {
  const tools = new Map();
  const cached = (tool) => {
    if (!tools.has(tool)) tools.set(tool, has(tool));
    return tools.get(tool);
  };
  let gradle;
  let gradleChecked = false;
  let xcode;
  return {
    get gradle() {
      if (!gradleChecked) [gradle, gradleChecked] = [gradleMissing(root), true];
      return gradle;
    },
    // /usr/bin/xcodebuild exists on every Mac; without Xcode itself (Command Line Tools only) it just fails.
    get xcode() {
      xcode ??= process.platform === "darwin" && succeeds("xcodebuild", ["-version"]);
      return xcode;
    },
    nodeModules: existsSync(`${root}/node_modules`),
    has: cached,
    ciVersion: (name) => ciVersion(root, name),
    simulator: process.env.SIMPILOT_UDID,
  };
}

// A linter CI downloads: the pinned version through uvx when possible, so local and CI results agree.
function pinned(machine, tool, versionName, args) {
  const version = machine.ciVersion(versionName);
  const uvx = machine.has("uvx");
  if (version && uvx) return { command: ["uvx", `${tool}@${version}`, ...args] };
  if (machine.has(tool)) return { command: [tool, ...args] };
  if (!uvx) return { missing: `neither uvx nor ${tool} installed` };
  return { missing: `no ${versionName} in ci.yml for uvx, and ${tool} not installed` };
}

// The check scripts themselves: their tests are quick and need nothing but git.
const SCRIPTS = /^tools\/(changes|check-changed|docs|test-repo)(\.test)?\.mjs$/;

// The Gradle tasks of the kotlin and kotlin-lint jobs of ci.yml, and the fast subset. The shared tests are common
// code, so one target catches nearly every failure: the JVM, the broadest one locally (shared/data has JVM-only
// tests), and the Android host for shared/ui, which has no JVM target. Compiling the app stands in for assembling it.
const KOTLIN_FULL = [
  "spotlessCheck",
  "detekt",
  "jvmTest",
  "jsTest",
  "testAndroidHostTest",
  ":apps:android:testDebugUnitTest",
  ":apps:android:assembleDebug",
  ":apps:benchmark:compileBenchmarkReleaseKotlin",
  "lint",
];
const KOTLIN_FAST = [
  "spotlessCheck",
  "detekt",
  ":shared:core:jvmTest",
  ":shared:data:jvmTest",
  ":shared:ui:testAndroidHostTest",
  ":apps:android:testDebugUnitTest",
  ":apps:android:compileDebugKotlin",
];

/**
 * Every check of the affected areas, in the order they run, with the reason it cannot run, if any.
 * `requested` marks a skip the user asked for, `optional` a check that is not selected unless asked for.
 * `light` checks are quick and touch no build output, so they run side by side with the others; the rest run
 * one after the other, because Gradle, Turbo and Xcode share outputs and each wants every core.
 */
export function plan(areas, files, options, machine) {
  const checks = [];
  const add = (label, command, extra = {}) => checks.push({ label, command, ...extra });
  const light = (label, command, extra = {}) => add(label, command, { light: true, ...extra });
  const leftToCi = (label, hint) => add(label, [], { optional: `CI runs it; ${hint}` });

  light("public files", ["sh", "tools/check-public-files.sh"]);
  // Always, as in CI: a file that moved or a label that changed breaks a page as well as an edit of the page does.
  light("docs", [process.execPath, "tools/docs.mjs", "check"]);
  // CI runs it on every change; here only when the UI code or the script itself can have changed the result.
  if (areas.web || areas.kotlin || files.includes("tools/check-rtl.sh")) {
    light("rtl", ["sh", "tools/check-rtl.sh"]);
  }
  if (files.some((file) => SCRIPTS.test(file))) {
    light("tests of the check scripts", [process.execPath, "--test", "tools/*.test.mjs"]);
  }

  // The app build and its Swift tests are the only check of a change in apps/ios, so that change selects them;
  // the Kotlin tests on the simulator follow --ios and --full only.
  const kotlinOnIos = options.ios ?? options.full;
  const appOnIos =
    options.ios ?? (options.full || files.some((file) => file.startsWith("apps/ios/")));
  const needsGradle = areas.web || areas.kotlin || (areas.ios && (kotlinOnIos || appOnIos));
  const noGradle = needsGradle ? machine.gradle : undefined;

  if (areas.web) {
    const noModules = machine.nodeModules ? undefined : "no node_modules, run pnpm install";
    const web = (label, command, { gradle = false, ...extra } = {}) => {
      const missing =
        noModules ??
        (gradle && noGradle ? `${noGradle}, needed to build @aywabayan/core` : undefined);
      add(label, command, { ...extra, ...(missing ? { missing } : {}) });
    };
    web("biome", ["pnpm", "lint"], { light: true });
    web("sherif", ["pnpm", "check:deps"], { light: true });
    // typecheck builds @aywabayan/core first (turbo's ^build); test and knip then find it up to date.
    web("typecheck", ["pnpm", "typecheck"], { gradle: true });
    web("web unit tests", ["pnpm", "test"], { gradle: true });
    // After the core build on purpose: knip resolves @aywabayan/core through its package.json "exports",
    // which point at files that build generates.
    web("knip", ["pnpm", "knip"], { gradle: true });
    // The e2e task builds the app first (turbo: e2e dependsOn build), so it checks the production build too.
    if (options.e2e || options.full) {
      web("playwright", ["pnpm", "e2e"], {
        gradle: true,
        env: { PLAYWRIGHT_E2E_PORT: process.env.PLAYWRIGHT_E2E_PORT || freePort() },
      });
    } else {
      leftToCi(
        "web build and playwright",
        "pass --e2e when pages, routing, translations or user flows changed",
      );
    }
  }

  if (areas.kotlin) {
    // One Gradle run, so its tasks run in parallel across modules. Modules whose inputs did not change are up
    // to date or come from the build cache, so only what the change can affect does real work.
    const tasks = options.full ? KOTLIN_FULL : KOTLIN_FAST;
    add("kotlin", ["./gradlew", ...tasks, "--continue"], noGradle ? { missing: noGradle } : {});
    if (!options.full) {
      leftToCi(
        "kotlin: Android Lint, JS and Android host tests, APK, benchmarks",
        "pass --full to run them here",
      );
    }
  }

  if (areas.ios) {
    const skipUnless = (wanted) => {
      if (options.ios === false) return { requested: "--no-ios" };
      if (!wanted) return { optional: "CI runs it; pass --ios after a change to shared code" };
      if (!machine.xcode) return { missing: "needs macOS with Xcode" };
      if (noGradle) return { missing: noGradle };
      return {};
    };
    // Simulators may be shared (AGENTS.md), so no check boots one of its own. SIMPILOT_UDID names the simulator
    // leased for this run (or any booted simulator handed over); without it but with simpilot installed, each
    // check leases one for its run; with neither, the checks that need a simulator cannot run.
    const simulator = Boolean(machine.simulator || machine.has("simpilot"));
    const needsSimulator = (skip) =>
      simulator || skip.optional || skip.requested || skip.missing
        ? skip
        : { missing: "needs a simulator: export SIMPILOT_UDID=<UDID of a booted simulator>" };
    const onSimulator = (command) => {
      if (machine.simulator)
        return command.map((arg) => arg.replaceAll("{udid}", machine.simulator));
      if (machine.has("simpilot")) {
        const lease = [
          "simpilot",
          "run",
          "--project",
          ".",
          "--task",
          "minimal",
          "--owner",
          "check-changed",
        ];
        return [...lease, "--", ...command];
      }
      return command;
    };
    // The Kotlin tests on the simulator matter only when Kotlin or the build changed, not for Swift alone.
    if (areas.kotlin) {
      add(
        "ios unit tests",
        onSimulator([
          "./gradlew",
          "iosSimulatorArm64Test",
          "--continue",
          "-Paywabayan.iosTestDevice={udid}",
        ]),
        needsSimulator(skipUnless(kotlinOnIos)),
      );
    }
    // The app with its widgets, and the Swift tests (iosAppTests), which need a simulator: "test" builds
    // everything once and runs them. Without a simulator, a generic destination builds the app alone.
    // ARCHS=arm64: the shared modules have no x86_64 simulator target.
    const skip = skipUnless(appOnIos);
    const xcodebuild = (destination, action) => [
      "xcodebuild",
      "-quiet",
      "-project",
      "apps/ios/iosApp.xcodeproj",
      "-scheme",
      "iosApp",
      "-configuration",
      "Debug",
      "-destination",
      destination,
      "ARCHS=arm64",
      "CODE_SIGNING_ALLOWED=NO",
      action,
    ];
    if (simulator) {
      add("xcode build and swift tests", onSimulator(xcodebuild("id={udid}", "test")), skip);
    } else {
      add("xcode build", xcodebuild("generic/platform=iOS Simulator", "build"), skip);
      add("swift tests", [], needsSimulator(skip));
    }
  }

  if (areas.tools) {
    const check = pinned(machine, "ruff", "RUFF_VERSION", ["check"]);
    const format = pinned(machine, "ruff", "RUFF_VERSION", ["format", "--check", "--diff"]);
    light("ruff check", check.command, check);
    light("ruff format", format.command, format);
    light(
      "pack builder tests",
      ["python3", "-I", "tools/quran-data/test_build_data.py"],
      machine.has("python3") ? {} : { missing: "python3 not installed" },
    );
  }

  if (areas.swift) {
    light(
      "swiftlint",
      ["swiftlint", "lint", "--strict", "--quiet"],
      machine.has("swiftlint") ? {} : { missing: "swiftlint not installed" },
    );
  }

  if (areas.workflows) {
    light(
      "actionlint",
      ["actionlint"],
      machine.has("actionlint") ? {} : { missing: "actionlint not installed" },
    );
    // --offline: the online audits need a GitHub token; CI runs them.
    const zizmor = pinned(machine, "zizmor", "ZIZMOR_VERSION", ["--offline", ".github"]);
    light("zizmor", zizmor.command, zizmor);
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

/** "8.2s" or "3m 05s". */
export function duration(ms) {
  const seconds = ms / 1000;
  if (seconds < 60) return `${seconds.toFixed(1)}s`;
  const whole = Math.round(seconds);
  return `${Math.floor(whole / 60)}m ${String(whole % 60).padStart(2, "0")}s`;
}

// What a failed check prints in --compact mode: its last lines, where Gradle, Turbo, Vitest and Playwright put
// their summary. The whole output is in the log file the summary names.
const COMPACT_LINES = 60;
const tail = (text) => text.split("\n").slice(-COMPACT_LINES).join("\n");

/**
 * Runs one check. Its output is written to `log`, and to the terminal as it comes when `stream` is set; the
 * promise resolves with the exit status (null when the command could not start) and the output, when kept.
 */
function execute(check, root, log, stream) {
  return new Promise((done) => {
    const [command, ...args] = check.command;
    const child = spawn(command, args, {
      cwd: root,
      env: { ...process.env, ...check.env },
      stdio: ["ignore", "pipe", "pipe"],
    });
    const file = createWriteStream(log);
    const chunks = [];
    const collect = (target) => (chunk) => {
      file.write(chunk);
      if (stream) target.write(chunk);
      else chunks.push(chunk);
    };
    child.stdout.on("data", collect(process.stdout));
    child.stderr.on("data", collect(process.stderr));
    // A command that cannot start emits "error"; "close" may follow it. Settle once.
    let settled = false;
    const finish = (result) => {
      if (settled) return;
      settled = true;
      file.end();
      done({ ...result, output: Buffer.concat(chunks).toString("utf8") });
    };
    child.on("error", (error) => {
      chunks.push(Buffer.from(`${error.message}\n`));
      finish({ status: null, notFound: error.code === "ENOENT" });
    });
    child.on("close", (status) => finish({ status, notFound: false }));
  });
}

/** Runs at most `limit` of the async `tasks` at a time. */
async function pool(tasks, limit) {
  const queue = [...tasks];
  const workers = Array.from({ length: Math.min(limit, queue.length) }, async () => {
    while (queue.length > 0) await queue.shift()();
  });
  await Promise.all(workers);
}

/**
 * A hash of everything a run checks: the options, the checks it selected with their commands (which name the
 * leased simulator, for one), the merge base, the diff of the working tree against it, the untracked files,
 * and the manifest of the data pack the real-pack tests read, if any (a rebuilt pack has a new one). Two runs
 * with the same hash check the same thing.
 */
function fingerprint(root, changes, options, checks) {
  const hash = createHash("sha256");
  const { base, full, e2e, ios, strict } = options;
  hash.update(
    JSON.stringify({ version: 2, base, full, e2e, ios, strict, mergeBase: changes.mergeBase }),
  );
  hash.update(
    JSON.stringify(
      checks.map(({ label, command, optional, requested }) => [
        label,
        command,
        optional,
        requested,
      ]),
    ),
  );
  const pack = process.env.QURAN_PACK_DIR || `${root}/build/quran-pack/quran-data`;
  try {
    hash.update(readFileSync(`${pack}/manifest.json`));
  } catch {
    hash.update("no pack");
  }
  hash.update(git(["diff", "--binary", "--no-ext-diff", changes.mergeBase], root));
  for (const file of changes.untracked) {
    hash.update(`\0${file}\0`);
    try {
      hash.update(readFileSync(resolve(root, file)));
    } catch {
      hash.update("unreadable");
    }
  }
  return hash.digest("hex");
}

// The last run that passed, per worktree (inside its git directory, so it is never committed).
const stateDir = (root) =>
  resolve(root, git(["rev-parse", "--git-path", "check-changed"], root).trim());

function readCache(root) {
  try {
    return JSON.parse(readFileSync(`${stateDir(root)}/last-pass.json`, "utf8"));
  } catch {
    return undefined;
  }
}

// Written to a temporary file first, so that a run reading it never sees half of it.
function writeCache(root, entry) {
  const file = `${stateDir(root)}/last-pass.json`;
  writeFileSync(`${file}.${process.pid}`, JSON.stringify(entry));
  renameSync(`${file}.${process.pid}`, file);
}

// A folder of logs per run, so that two runs in one worktree do not write the same file; the five newest stay.
function runLogs(root) {
  const logs = `${stateDir(root)}/logs`;
  mkdirSync(logs, { recursive: true });
  const runs = readdirSync(logs)
    .filter((name) => name.startsWith("run-"))
    .sort();
  for (const old of runs.slice(0, Math.max(0, runs.length - 4))) {
    rmSync(`${logs}/${old}`, { recursive: true, force: true });
  }
  return mkdtempSync(`${logs}/run-${new Date().toISOString().replace(/[:.]/g, "-")}-`);
}

// A change of shared code reaches half the pages, and nobody reads a long list: the ones it touches most come first.
const SHOWN_PAGES = 8;

function printSummary(results, pages) {
  const list = (title, items) => {
    if (items.length > 0) console.log(`${title}:\n${items.map((item) => `  ${item}`).join("\n")}`);
  };
  console.log("\nSummary");
  list("passed", results.passed);
  list("not run here", results.optional);
  list("skipped on request", results.requested);
  list("could not run", results.missing);
  list("FAILED", results.failed);
  if (pages.length > 0) {
    const more = pages.length - SHOWN_PAGES;
    console.log(
      `\nPages about the changed code: ${pages.slice(0, SHOWN_PAGES).join(", ")}${more > 0 ? ` and ${more} more` : ""}.` +
        " Correct what is no longer true in them; most changes need nothing (AGENTS.md).",
    );
  }
}

async function main(argv) {
  const started = Date.now();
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
  const all = classify(changes.files);
  const stray = new Set(options.strict ? [] : all.unknown.filter((file) => untracked.has(file)));
  const counted = changes.files.filter((file) => !stray.has(file));
  const { areas, unknown } = stray.size ? classify(counted) : all;
  console.log(`Changes since ${options.base} (${shortBase}):`);
  const shown = options.compact ? changes.files.slice(0, 20) : changes.files;
  for (const file of shown) console.log(`  ${file}`);
  if (shown.length < changes.files.length)
    console.log(`  ... ${changes.files.length - shown.length} more`);
  if (unknown.length > 0)
    console.log(`\nNo rule covers ${unknown.join(", ")}: every area is checked.`);
  if (stray.size > 0) {
    console.log(
      `\nUntracked and covered by no rule, so not counted: ${[...stray].join(", ")}. Delete or ignore them, or` +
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

  const checks = plan(areas, counted, options, probe(root));
  const results = { passed: [], failed: [], requested: [], missing: [], optional: [] };
  const runnable = [];
  for (const check of checks) {
    const kind = ["optional", "requested", "missing"].find((name) => check[name]);
    if (kind) {
      console.log(`\n--> skipped ${check.label}: ${check[kind]}`);
      results[kind].push(`${check.label} (${check[kind]})`);
    } else {
      console.log(
        `\n==> ${check.label}${check.light ? " (side by side)" : ""}: ${check.command.join(" ")}`,
      );
      runnable.push(check);
    }
  }
  if (options.dryRun) {
    console.log("\nDry run: nothing was checked.");
    return 0;
  }

  const pages = pagesToReread(counted, root);
  // A run with a check that cannot run here is not replayed: the PASS it would show came from a machine that
  // had the tool. --no-cache still computes the key, so that a failure it finds clears the cached PASS.
  const key = fingerprint(root, changes, options, checks);
  const last = readCache(root);
  if (options.cache && results.missing.length === 0 && last?.key === key) {
    console.log(
      `\nThe same changes passed these checks at ${last.at}; nothing ran again (--no-cache runs them anyway).`,
    );
    printSummary(last.results, pages);
    const { status, note, exitCode } = verdict(last.results, options.strict);
    console.log(`\n${status}: ${note}. A local result; CI runs the full jobs on the pull request.`);
    return exitCode;
  }

  const logs = runLogs(root);
  const outcome = new Map();
  const runOne = async (check, stream) => {
    const log = `${logs}/${check.label.replace(/[^a-z0-9]+/gi, "-")}.log`;
    if (stream) console.log(`\n=== ${check.label}`);
    const start = Date.now();
    const { status, notFound, output } = await execute(check, root, log, stream);
    const took = duration(Date.now() - start);
    outcome.set(check, { status, notFound, took, log });
    const ok = status === 0;
    if (!stream && (!options.compact || !ok)) {
      console.log(`\n==> ${check.label} (${took}, ${ok ? "passed" : "FAILED"}):`);
      const text = options.compact ? tail(output) : output;
      if (text.trim()) console.log(text.trimEnd());
      if (!ok) console.log(`--> whole output: ${log}`);
    } else if (stream && !ok)
      console.log(`--> ${check.label} FAILED after ${took}; whole output: ${log}`);
  };

  // The light checks side by side, at most half the cores, while the others run one after the other: they
  // stream their output as it comes, unless --compact keeps it for a failure.
  const quick = runnable.filter((check) => check.light);
  const heavy = runnable.filter((check) => !check.light);
  await Promise.all([
    pool(
      quick.map((check) => () => runOne(check, false)),
      Math.max(1, Math.floor(availableParallelism() / 2)),
    ),
    (async () => {
      for (const check of heavy) await runOne(check, !options.compact);
    })(),
  ]);

  for (const check of runnable) {
    const { status, notFound, took, log } = outcome.get(check);
    if (notFound) results.missing.push(`${check.label} (${check.command[0]} not found)`);
    else if (status === 0) results.passed.push(`${check.label} (${took})`);
    else results.failed.push(`${check.label} (${took}; ${log})`);
  }
  printSummary(results, pages);

  const { status, note, exitCode } = verdict(results, options.strict);
  if (status === "PASS" || status === "PARTIAL") {
    writeCache(root, { key, at: new Date().toISOString(), results });
  } else if (last?.key === key) {
    // The same changes no longer pass (a flaky test, a tool that went away): forget the PASS.
    rmSync(`${stateDir(root)}/last-pass.json`, { force: true });
  }
  console.log(
    `\n${status}: ${note}, in ${duration(Date.now() - started)}. A local result; CI runs the full jobs on the` +
      " pull request.",
  );
  return exitCode;
}

if (import.meta.main) process.exitCode = await main(process.argv.slice(2));
