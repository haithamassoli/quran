<!-- BEGIN:nextjs-agent-rules -->

## This is NOT the Next.js you know

This version has breaking changes — APIs, conventions, and file structure may all differ from your training data. Read the relevant guide in `node_modules/next/dist/docs/` (resolved from this file's directory; in monorepos the `next` package may not be visible from the repo root) before writing any code. Heed deprecation notices.

This block is written and re-added by `next dev` — verify at `node_modules/next/dist/server/lib/generate-agent-files.js`. Removing it from a diff only re-creates the uncommitted change; committing it with your work keeps the tree clean.

<!-- END:nextjs-agent-rules -->

<!-- BEGIN:nextjs-agent-upgrade -->

## Next.js upgrade reminders

Upgrade reminders emitted by this project's installed Next.js CLI during `next dev` or `next build` are part of the `experimental.agentUpgrade` workflow. Follow these reminders' instructions while respecting user instructions declining upgrades.

<!-- END:nextjs-agent-upgrade -->

## When to read the Next.js guide

`next dev` writes the block above for every project, so it says "before writing any code". In this app it applies
to code that uses Next.js itself, the part that changed since your training data: routes and special files
(`page`, `layout`, `not-found`, `sitemap`, `robots`, `manifest`), metadata and viewport, data fetching, caching
and rendering options, server and client components, and `next.config.ts`. A change that stays inside JSX markup,
Tailwind classes, `messages/ar.json` or a module that imports nothing from `next` does not need the guide.

## Messages

A page brings only the messages that its first screen can show, listed in `src/i18n/first.ts`: what can be on it
takes them from `useFirstTranslations`. What opens later is loaded through `localized` (`src/i18n/full.tsx`), which
gives it the whole of `messages/ar.json`, and uses next-intl's `useTranslations`. The compiler and
`src/first-load.test.ts` catch a component that uses the wrong one.
