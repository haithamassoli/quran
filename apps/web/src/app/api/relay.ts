/**
 * Asks an upstream host for the browser: no redirect leads elsewhere, and it ends with the browser's own request or
 * after [timeout] milliseconds. Of the browser's headers it gets [headers] alone.
 */
export const askUpstream = (
  request: Request,
  url: string,
  timeout: number,
  headers?: Record<string, string>,
) =>
  fetch(url, {
    headers,
    redirect: "error",
    signal: AbortSignal.any([request.signal, AbortSignal.timeout(timeout)]),
  });

/** What the browser gets of the answer: [body] as [type] and nothing else, to keep for [maxAge] seconds. */
export const relayed = (body: BodyInit | null, type: string, maxAge: number, status = 200) =>
  new Response(body, {
    status,
    headers: {
      "Content-Type": type,
      "Cache-Control": `public, max-age=${maxAge}`,
      "X-Content-Type-Options": "nosniff",
    },
  });
