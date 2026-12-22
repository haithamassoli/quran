/**
 * How the tajweed index is cut for the browser: the rows of [PART_PAGES] pages at a time, one address each. On its
 * own so that the route (app/api/tajweed), the page's first script (boot.tsx) and qcf.ts agree on it.
 */
export const PART_PAGES = 16;

/** The part with page [page]'s row: its path under /api, also the name boot.tsx keeps its request under. */
export const tajweedPart = (page: number) => `tajweed/${Math.ceil(page / PART_PAGES)}`;
