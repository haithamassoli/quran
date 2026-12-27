// Checks what a script can check of the documentation, and names the pages that cover a file. What belongs in a page
// is in AGENTS.md, "Documentation".
//
//   node tools/docs.mjs check            print every problem and exit with 1 when there is one (CI, the pre-commit
//                                        hook and pnpm check:changed)
//   node tools/docs.mjs for <path>...    print the pages that name these files, or files in these folders, in their
//                                        `paths`
//
// A page of docs/features, docs/internals or docs/operations starts with `paths`, globs of the code it belongs to.
// Claude Code loads a page by itself when it opens such a file, because .claude/rules links to the three folders. A
// page without `paths` would be loaded into every session, whole. So this fails when
//
//   - a relative link of a Markdown file, or its #heading, leads nowhere
//   - docs/README.md does not list a page, or a page is outside the three folders
//   - a page does not start with `paths`, or one of them, or a name in its braces, matches no file
//   - a folder is not linked from .claude/rules
//   - a source file, a script or a workflow names a page that is not there
//   - a page of a feature quotes a «label» that is in none of the apps
//   - a page is longer than MAX_WORDS
//
// Plain Node, no dependencies.

import { execFileSync } from "node:child_process";
import { lstatSync, readFileSync, realpathSync } from "node:fs";
import { matchesGlob, posix, relative, resolve } from "node:path";
import { git } from "./changes.mjs";

const INDEX = "docs/README.md";
const FOLDERS = ["docs/features", "docs/internals", "docs/operations"];
// The site shows the first at /privacy, and the second lies beside the pictures it describes.
const ELSEWHERE = ["docs/privacy.md", "docs/store/README.md"];
// Read whole by whoever needs one paragraph of it: a page this long is cut, or split when it has two subjects.
const MAX_WORDS = 1500;
const GUIDES = ["AGENTS.md", "DEVELOPMENT.md"];
// Rules for nearly every change, and no account of the code, so no change makes them old.
const RULES = ["docs/internals/rtl.md", "docs/internals/testing.md"];
// What names pages that do not exist on purpose.
const EXAMPLES = /^tools\/[^/]+\.test\.mjs$/;

// Where the apps have their Arabic texts: the string resources, and the literals of the code (names of books and
// reciters, the widgets, the pages of the site). Tests may quote what is gone.
const TEXTS = [
  /^shared\/ui\/src\/.+\/composeResources\/values\/[^/]+\.xml$/,
  /^shared\/[^/]+\/src\/(?![^/]*Test\/).+\.kt$/,
  /^apps\/web\/messages\/[^/]+\.json$/,
  /^apps\/web\/src\/(?!.+\.test\.).+\.tsx?$/,
  /^apps\/android\/src\/(?!test\/).+\.(kt|xml)$/,
  /^apps\/ios\/(?!iosAppTests\/).+\.(swift|xcconfig|plist|strings|xcstrings)$/,
];
const LABELLED = [/^docs\/features\//, /^docs\/internals\/glossary\.md$/];

// The top of a page. One form of YAML and no other, so that no glob is ever skipped without a word.
const FRONT = /^---\npaths:\n((?: {2}- "[^"\n]+"\n)+)---\n/;

const isIn = (folders, file) => folders.some((folder) => file.startsWith(`${folder}/`));
const matchesAny = (patterns, file) => patterns.some((pattern) => pattern.test(file));

// Blanked out and not removed, so that every position still gives the right line.
const blank = (text) => text.replace(/[^\n]/g, " ");
const withoutFront = (text) => text.replace(/^---\n[\s\S]*?\n---\n/, blank);
const withoutBlocks = (text) =>
  withoutFront(text)
    .replace(/^( *)(`{3,}|~{3,})[^\n]*\n[\s\S]*?^\1\2 *$/gm, blank)
    .replace(/<!--[\s\S]*?-->/g, blank);
const withoutCode = (text) => withoutBlocks(text).replace(/(`+)(?!`)[^`]+?\1(?!`)/g, blank);
const lineOf = (text, index) => text.slice(0, index).split("\n").length;

/** The globs under `paths` at the top of a page. */
export const pathsOf = (text) =>
  [...(FRONT.exec(text)?.[1] ?? "").matchAll(/"(.+)"/g)].map(([, glob]) => glob);

/** Each name in the braces of a glob, and the glob with that name alone in its place. */
const namesOf = (glob) =>
  [...glob.matchAll(/\{([^{}]+)\}/g)].flatMap(({ 0: braces, 1: names, index }) =>
    names.split(",").map((name) => ({
      name,
      alone: glob.slice(0, index) + name + glob.slice(index + braces.length),
    })),
  );

/** The anchors GitHub gives the headings of a Markdown file. */
export function anchorsOf(text) {
  const seen = new Map();
  return new Set(
    [...withoutBlocks(text).matchAll(/^#{1,6} +(.+?) *#*$/gm)].map(([, heading]) => {
      const slug = heading
        .replace(/\[([^\]]*)\]\([^)]*\)/g, "$1")
        .toLowerCase()
        .replace(/[^\p{L}\p{M}\p{N}\p{Pc} -]/gu, "")
        .replaceAll(" ", "-");
      const count = seen.get(slug) ?? 0;
      seen.set(slug, count + 1);
      return count === 0 ? slug : `${slug}-${count}`;
    }),
  );
}

/** The links and pictures of a Markdown file that stay in the repository: where each leads, its anchor, and its line. */
function linksOf(file, text) {
  const inline = /\]\((?:<([^<>\n]+)>|((?:[^()\s]|\([^()\s]*\))+))(?:\s+["'][^)]*)?\)/;
  const reference = /^ {0,3}\[[^\]]+\]: *(?:<([^<>\n]+)>|(\S+))/;
  const html = /\s(?:src|href)="([^"]+)"/;
  const link = new RegExp([inline, reference, html].map(({ source }) => source).join("|"), "gm");
  return [...withoutCode(text).matchAll(link)]
    .map((match) => ({
      target: match.slice(1).find(Boolean),
      line: lineOf(text, match.index),
    }))
    .filter(({ target }) => !/^([a-z][a-z+.-]*:|\/\/)/i.test(target))
    .map(({ target, line }) => {
      const [, path, anchor] = /^([^?#]*)(?:\?[^#]*)?(?:#(.*))?/.exec(decoded(target));
      // GitHub starts at the root of the repository for a path that begins with a slash.
      const from = path.startsWith("/") ? "." : posix.dirname(file);
      const to = path ? posix.join(from, path).replace(/\/$/, "") : file;
      return { target, to, anchor, line };
    });
}

/** [target] as a path. One that cannot be read, for a stray %, is taken as it stands and leads nowhere. */
function decoded(target) {
  try {
    return decodeURI(target);
  } catch {
    return target;
  }
}

// A label is compared without its vowel signs, and in the parts around what is filled in at run time: «الجزء ٣» is
// «الجزء %1$s» in the strings.
const plain = (text) =>
  text
    .replace(/[\u064B-\u0652\u0670\u0640\u200E\u200F\u2066-\u2069«»"“”\\]/g, "")
    .replace(/\s+/g, " ");
const partsOf = (label) =>
  plain(label)
    .split(/[^\p{L}\p{M} ]+/u)
    .map((part) => part.trim())
    .filter((part) => part.length > 2);
const withoutComments = (file, text) => {
  if (/\.(xml|plist)$/.test(file)) return text.replace(/<!--[\s\S]*?-->/g, " ");
  if (!/\.(kt|swift|tsx?)$/.test(file)) return text;
  return text.replace(/\/\*[\s\S]*?\*\//g, " ").replace(/(^|\s)\/\/.*$/gm, " ");
};

/** The repository at `root`: its files, new ones that are not staged yet included, and their texts. */
function open(root) {
  const list = (...args) =>
    git(["ls-files", "-z", ...args], root)
      .split("\0")
      .filter(Boolean);
  const exists = (file) => lstatSync(resolve(root, file), { throwIfNoEntry: false });
  const tracked = list().filter(exists);
  const files = [...tracked, ...list("--others", "--exclude-standard")];
  const folders = new Set();
  for (const file of files) {
    for (let dir = posix.dirname(file); dir !== "."; dir = posix.dirname(dir)) folders.add(dir);
  }
  const all = new Set(files);
  const texts = new Map();
  const text = (file) => {
    if (!texts.has(file)) texts.set(file, readFileSync(resolve(root, file), "utf8"));
    return texts.get(file);
  };
  // A stray note somewhere is nobody's page, but a new file in docs/ is.
  const markdown = [
    ...tracked,
    ...files.slice(tracked.length).filter((file) => isIn(["docs"], file)),
  ]
    .filter((file) => file.endsWith(".md") && !exists(file).isSymbolicLink())
    .sort();
  return {
    root,
    files,
    markdown,
    pages: markdown.filter((file) => isIn(FOLDERS, file)),
    text,
    has: (path) => path === "." || folders.has(path) || all.has(path),
    // The files of a folder. Any other path stands for itself, that of a deleted file too.
    filesOf: (path) =>
      path === "." || folders.has(path)
        ? files.filter((file) => path === "." || isIn([path], file))
        : [path],
  };
}

/** What git grep finds of a fixed text outside the Markdown files, as { file, line, text }. */
function grep(repo, fixed) {
  const args = ["grep", "--untracked", "-znIF", fixed, "--", ":(exclude)*.md"];
  let output;
  try {
    output = execFileSync("git", args, {
      cwd: repo.root,
      encoding: "utf8",
      maxBuffer: 64 * 1024 * 1024,
      stdio: ["ignore", "pipe", "pipe"],
    });
  } catch (error) {
    // 1 means that there is no match.
    if (error.status === 1) return [];
    throw error;
  }
  return output
    .split("\n")
    .filter(Boolean)
    .map((found) => {
      const [file, line, ...rest] = found.split("\0");
      return { file, line: Number(line), text: rest.join("\0") };
    });
}

function brokenLinks(repo, report) {
  for (const file of repo.markdown) {
    for (const { target, to, anchor, line } of linksOf(file, repo.text(file))) {
      if (!repo.has(to)) report(file, line, `the link ${target} leads nowhere`);
      else if (anchor && to.endsWith(".md") && !anchorsOf(repo.text(to)).has(anchor)) {
        report(file, line, `${to} has no heading for #${anchor}`);
      }
    }
  }
}

function lostPages(repo, report) {
  const listed = new Set(
    repo.has(INDEX) ? linksOf(INDEX, repo.text(INDEX)).map(({ to }) => to) : [],
  );
  for (const file of repo.markdown) {
    if (!isIn(["docs"], file) || file === INDEX) continue;
    if (!listed.has(file)) report(file, 1, `${INDEX} does not list it`);
    if (!isIn(FOLDERS, file) && !ELSEWHERE.includes(file)) {
      report(file, 1, `a page belongs in ${FOLDERS.join(", ")}; a plan belongs in none of them`);
    }
  }
}

function unusedPaths(repo, report) {
  for (const page of repo.pages) {
    const globs = pathsOf(repo.text(page));
    if (globs.length === 0) {
      report(
        page,
        1,
        "it has to start with `paths`, a glob in double quotes on each line and nothing else, or Claude Code " +
          "loads it into every session",
      );
    }
    for (const glob of globs) {
      const line = lineOf(repo.text(page), repo.text(page).indexOf(glob));
      const matched = repo.files.filter((file) => matchesGlob(file, glob));
      if (matched.length === 0) {
        report(page, line, `${glob} matches no file`);
        continue;
      }
      // A file that was renamed hides behind the others of its braces. Not every combination has to be there: some
      // files are on one platform alone.
      for (const { name, alone } of namesOf(glob)) {
        if (!matched.some((file) => matchesGlob(file, alone))) {
          report(page, line, `${name} in ${glob} matches no file`);
        }
      }
    }
  }
}

function missingRules(repo, report) {
  const real = (path) => {
    try {
      return realpathSync(resolve(repo.root, path));
    } catch {
      return undefined;
    }
  };
  for (const folder of FOLDERS) {
    const link = `.claude/rules/${posix.basename(folder)}`;
    if (!real(link) || real(link) !== real(folder)) {
      report(link, 1, `it has to be a link to ../../${folder}, for Claude Code to load the pages`);
    }
  }
}

function namedInCode(repo, report) {
  for (const { file, line, text } of grep(repo, "docs/")) {
    if (EXAMPLES.test(file)) continue;
    // From the root, or by way of it: ../../docs/privacy.md, $TURBO_ROOT$/docs/privacy.md.
    const named = /(?<![\w./-])(?:(?:\.{1,2}|\$\w+\$)\/)*(docs\/[\w./-]+?\.md)\b/g;
    for (const [, page] of text.matchAll(named)) {
      if (!repo.has(page)) report(file, line, `there is no ${page}`);
    }
  }
}

function goneLabels(repo, report) {
  const texts = repo.files
    .filter((file) => matchesAny(TEXTS, file))
    .map((file) => withoutComments(file, repo.text(file)))
    .filter((text) => /\p{Script=Arabic}/u.test(text))
    .map(plain)
    .join("\n");
  for (const page of repo.markdown.filter((file) => matchesAny(LABELLED, file))) {
    const text = withoutCode(repo.text(page));
    for (const match of text.matchAll(/«([^«»]+)»/g)) {
      const missing = partsOf(match[1]).find((part) => !texts.includes(part));
      if (missing) report(page, lineOf(text, match.index), `no app has the label ${match[0]}`);
    }
  }
}

function longPages(repo, report) {
  for (const file of [...GUIDES, INDEX, ...repo.pages].filter(repo.has)) {
    const words = withoutFront(repo.text(file)).split(/\s+/).filter(Boolean).length;
    if (words > MAX_WORDS) {
      report(
        file,
        1,
        `${words} words, over ${MAX_WORDS}: cut it, or split it if it has two subjects`,
      );
    }
  }
}

/** Every problem of the documentation of the repository at `root`, as "file:line: what is wrong". */
export function problemsOf(root) {
  const repo = open(root);
  const problems = [];
  const report = (file, line, what) => problems.push(`${file}:${line}: ${what}`);
  for (const check of [
    brokenLinks,
    lostPages,
    unusedPaths,
    missingRules,
    namedInCode,
    goneLabels,
    longPages,
  ]) {
    check(repo, report);
  }
  return problems;
}

/** The pages whose `paths` name one of these files, or a file in one of these folders; those that name most first. */
export function pagesFor(paths, root) {
  const repo = open(root);
  const files = paths.flatMap(repo.filesOf);
  const named = new Map(
    repo.pages.map((page) => {
      const globs = pathsOf(repo.text(page));
      return [page, files.filter((file) => globs.some((glob) => matchesGlob(file, glob))).length];
    }),
  );
  return repo.pages
    .filter((page) => named.get(page) > 0)
    .sort((one, other) => named.get(other) - named.get(one));
}

/** The pages that a change of `files` can have made old: those that cover them and are not among them. */
export const pagesToReread = (files, root) =>
  pagesFor(files, root).filter((page) => !RULES.includes(page) && !files.includes(page));

function main([command, ...paths]) {
  const root = git(["rev-parse", "--show-toplevel"]).trim();
  if (command === "check" && paths.length === 0) {
    const problems = problemsOf(root);
    for (const problem of problems) console.error(problem);
    if (problems.length > 0) console.error(`\nAGENTS.md, "Documentation", has the rules.`);
    return problems.length === 0 ? 0 : 1;
  }
  if (command === "for" && paths.length > 0) {
    // Git gives the root without symbolic links, and so must the paths be.
    const base = realpathSync(process.cwd());
    const pages = pagesFor(
      paths.map((path) => relative(root, resolve(base, path)) || "."),
      root,
    );
    console.log(pages.join("\n") || `No page covers ${paths.join(", ")}. ${INDEX} lists them all.`);
    return 0;
  }
  console.error("Usage: node tools/docs.mjs check | for <path>...");
  return 2;
}

if (import.meta.main) process.exitCode = main(process.argv.slice(2));
