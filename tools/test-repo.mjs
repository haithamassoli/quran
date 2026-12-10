// Throwaway git repositories for the tests of tools/changes.mjs and tools/check-changed.mjs.

import { execFileSync } from "node:child_process";
import { mkdirSync, mkdtempSync, rmSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { dirname, join } from "node:path";

/**
 * A temporary folder for repositories, and the environment to run git in it: isolated from the user's git
 * configuration (hooks, signing, a global excludes file) and from any repository around the folder
 * (GIT_CEILING_DIRECTORIES). Call `cleanup` when done.
 */
export function scratchRepos(prefix) {
  const scratch = mkdtempSync(join(tmpdir(), prefix));
  // A git hook (or a shell) may have these set for the real repository; git would then act on it.
  const {
    GIT_DIR,
    GIT_WORK_TREE,
    GIT_INDEX_FILE,
    GIT_OBJECT_DIRECTORY,
    GIT_COMMON_DIR,
    GIT_ALTERNATE_OBJECT_DIRECTORIES,
    ...inherited
  } = process.env;
  const env = {
    ...inherited,
    GIT_CEILING_DIRECTORIES: scratch,
    GIT_CONFIG_GLOBAL: "/dev/null",
    GIT_CONFIG_NOSYSTEM: "1",
    GIT_AUTHOR_NAME: "test",
    GIT_AUTHOR_EMAIL: "test@example.com",
    GIT_COMMITTER_NAME: "test",
    GIT_COMMITTER_EMAIL: "test@example.com",
  };
  const write = (dir, path, content = "x\n") => {
    mkdirSync(dirname(join(dir, path)), { recursive: true });
    writeFileSync(join(dir, path), content);
  };
  let count = 0;
  /** A repository whose main branch holds `files`, with a branch "work" checked out. */
  const repo = (files) => {
    const dir = join(scratch, `repo${count++}`);
    mkdirSync(dir);
    const run = (...args) =>
      execFileSync("git", args, { cwd: dir, env, encoding: "utf8", stdio: "pipe" });
    run("init", "-q", "-b", "main");
    for (const [path, content] of Object.entries(files)) write(dir, path, content);
    run("add", "-A");
    run("commit", "-q", "-m", "base");
    run("switch", "-q", "-c", "work");
    return { dir, run };
  };
  const cleanup = () => rmSync(scratch, { recursive: true, force: true });
  return { scratch, env, repo, write, cleanup };
}
