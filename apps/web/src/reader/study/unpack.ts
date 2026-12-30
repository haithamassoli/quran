// No byte for this long means that the connection is gone. A slow one may take as long as it needs: the largest
// book is 180 MB.
const stall = 30_000;

/**
 * Downloads the gzip file at [url], of a host that offers it to web pages, and hands it to [take] piece by piece as it
 * arrives, so a book of 930 MB never is in memory. [progress] stops at 95: what is done with the pieces is not over.
 */
export async function unpack(
  url: string,
  take: (piece: Uint8Array<ArrayBuffer>) => Promise<void> | void,
  progress: (percent: number) => void,
) {
  const controller = new AbortController();
  let timer = setTimeout(() => controller.abort(), stall);
  try {
    // The reader's page is nobody's business there.
    const response = await fetch(url, {
      credentials: "omit",
      referrerPolicy: "no-referrer",
      signal: controller.signal,
    });
    if (!response.ok || !response.body) throw new Error("Download failed");
    const total = Number(response.headers.get("content-length"));
    let loaded = 0;
    const counted = response.body.pipeThrough(
      new TransformStream<Uint8Array<ArrayBuffer>, Uint8Array<ArrayBuffer>>({
        transform(chunk, stream) {
          clearTimeout(timer);
          timer = setTimeout(() => controller.abort(), stall);
          loaded += chunk.length;
          if (total) progress(Math.min(95, Math.round((95 * loaded) / total)));
          stream.enqueue(chunk);
        },
      }),
    );
    const reader = counted.pipeThrough(new DecompressionStream("gzip")).getReader();
    for (let piece = await reader.read(); !piece.done; piece = await reader.read()) {
      await take(piece.value);
    }
  } catch (error) {
    // The answer may be a refusal or a piece may be useless, and the rest would go on arriving.
    controller.abort();
    throw error;
  } finally {
    clearTimeout(timer);
  }
}
