---
paths:
  - ".github/workflows/{ci,ci-retry,codeql}.yml"
  - "tools/{changes,check-changed}.mjs"
  - "renovate.json"
---

# CI

Each workflow says at its top what it does and why. This is what spans several of them, or bites when you change one.

- **`ci-ok` is the one required check.** It fails when any job failed or was cancelled, and counts a skipped job as
  fine. A new job has to be added to its `needs`, or nothing waits for it.
- **`tools/changes.mjs` decides what runs**, in CI and for `pnpm check:changed`, so the two cannot disagree. A path
  that no rule covers starts every job; so does a change to `ci.yml` or to that script, a run started by hand, and a
  diff that cannot be computed. Give a new folder a rule.
- **CI has no data pack**, and what it builds says that the pack is missing. One job, `real-pack`, downloads the
  released pack and runs `RealPackTest` on it. A new release of the pack is set in three workflows
  ([web-deployment.md](web-deployment.md)).
- **The macOS runners with Xcode are scarce.** GitHub drops a job that waited 15 minutes for one, and `ci-ok` fails
  with nothing wrong. `ci-retry.yml` starts such jobs again. It leaves a run alone in which a job really failed: a
  flaky test is fixed, not retried. So everything that needs macOS is one job, `ios`: a second one would run beside
  it, but has to find a runner too.
- **CI never boots a simulator.** Booting one takes longer on these runners than the tests in it. Gradle and the
  `Swift tests` step run theirs with `simctl spawn --standalone`, which only works while the Swift tests need no host
  app.
- **Caches are written on `main` only.** A pull request reads them. The deployment of the site uses none, because it
  publishes what it builds.
- **Actions are pinned to a commit**, with the version in a comment that Renovate keeps in step.
- **CodeQL** covers TypeScript, Python and the workflows. It cannot read this version of Kotlin yet. Its findings are
  alerts in the Security tab and not a required check.

## Dependency updates

Renovate opens grouped pull requests once a week: npm, Gradle, the actions, and the versions of the linters and of the
Vercel CLI that the workflows name in a comment. It waits two days after a release, as pnpm does on install. Only
small updates of development tools are merged by themselves. Before you merge an update of Tilawa or ONNX Runtime,
read [recitation-models.md](recitation-models.md): the files have to be uploaded first.
