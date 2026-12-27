/**
 * How long the opening page waits for its font host, once its own data is here, before its line images join the race
 * (boot.tsx, pages.tsx). A host that has answered by then is delivering the font, which is smaller than the images:
 * together they would only hold each other and the reader's code back. Counted from the data, which measures the
 * connection: the host is another one to open, and on a slow phone network that alone took more than the second it had
 * when it was counted from the request.
 */
export const LINES_AFTER_MS = 1000;
