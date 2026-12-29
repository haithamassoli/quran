import { createEnv } from "@t3-oss/env-nextjs";
import { z } from "zod";

export const env = createEnv({
  server: {
    /**
     * Public base URL of the pack's line images, ornaments and fonts, for a deployment that cannot mount the pack
     * (Vercel): /api/mushaf rewrites those files to it, and the print route and the painted frames fetch what they need from it. One
     * folder per pack release, e.g. https://pub-<id>.r2.dev/data-2026-12-13 (no trailing slash). Unset, the server
     * reads them from the pack on disk.
     */
    QURAN_ASSETS_URL: z
      .url()
      .optional()
      .transform((url) => url?.replace(/\/+$/, "")),
    /** "1" copies the two pack databases into the server bundle at build time, for hosts without a pack mount. */
    QURAN_PACK_BUNDLE: z.enum(["0", "1"]).default("0"),
  },
  client: {
    /** Public origin of the site, e.g. https://aywabayan.example.com (no trailing slash). */
    NEXT_PUBLIC_SITE_URL: z
      .url()
      .default("http://localhost:3000")
      .transform((url) => url.replace(/\/+$/, "")),
    /**
     * The Convex deployment that keeps the readers' accounts (packages/backend), e.g. https://<name>.convex.cloud, and
     * its address for HTTP, https://<name>.convex.site. Without both the site has no accounts and asks for nothing.
     * Checked here and read in src/account/present.ts: this module would bring Zod into the reader's first load.
     */
    NEXT_PUBLIC_CONVEX_URL: z.url().optional(),
    NEXT_PUBLIC_CONVEX_SITE_URL: z.url().optional(),
    /**
     * The public half of the keys that deployment signs its pushes with (packages/backend/scripts/vapid-keys.mjs).
     * Without it, or without the deployment, the site has no reminders. Read in src/reader/reminders/present.ts.
     */
    NEXT_PUBLIC_VAPID_PUBLIC_KEY: z
      .string()
      .regex(/^B[\w-]{86}$/)
      .optional(),
  },
  runtimeEnv: {
    QURAN_ASSETS_URL: process.env.QURAN_ASSETS_URL,
    QURAN_PACK_BUNDLE: process.env.QURAN_PACK_BUNDLE,
    NEXT_PUBLIC_SITE_URL: process.env.NEXT_PUBLIC_SITE_URL,
    NEXT_PUBLIC_CONVEX_URL: process.env.NEXT_PUBLIC_CONVEX_URL,
    NEXT_PUBLIC_CONVEX_SITE_URL: process.env.NEXT_PUBLIC_CONVEX_SITE_URL,
    NEXT_PUBLIC_VAPID_PUBLIC_KEY: process.env.NEXT_PUBLIC_VAPID_PUBLIC_KEY,
  },
  emptyStringAsUndefined: true,
});
