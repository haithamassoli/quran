/**
 * How long the opening page waits for its font host before its line images join the race (boot.tsx, pages.tsx). A
 * host that has answered by then is delivering the font, which is smaller than the images: together they would only
 * hold each other and the reader's code back.
 */
export const LINES_AFTER_MS = 1000;
