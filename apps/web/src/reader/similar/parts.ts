/** The two copies of the scholars' table that the server has (app/api/similar), on their own so that it can name them. */
export const similarParts = ["places", "table"] as const;
export type SimilarPart = (typeof similarParts)[number];
export const similarUrl = (part: SimilarPart) => `/api/similar/${part}`;
