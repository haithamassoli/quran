/** No byte for this long means that the connection is gone. A slow one may take as long as it needs. */
const stall = 30_000;

/**
 * Fetches [url], and ends the request with [signal] or once the network has brought nothing for [stall]. The time that
 * the bytes wait to be read does not count: a slow disk is no lost connection.
 */
export async function fetchUntilStall(url: string, signal: AbortSignal, init?: RequestInit) {
  signal.throwIfAborted();
  // Not `AbortSignal.any`: WebKit may collect the signal it makes while the answer still arrives, and then nothing ends
  // the request any more (seen in WebKit of macOS 27.3).
  const controller = new AbortController();
  const stop = () => controller.abort(signal.reason);
  signal.addEventListener("abort", stop);
  const over = () => signal.removeEventListener("abort", stop);
  const within = async <T>(wait: Promise<T>) => {
    const timer = setTimeout(() => controller.abort(new Error("Nothing arrives")), stall);
    try {
      return await wait;
    } catch (error) {
      over();
      throw error;
    } finally {
      clearTimeout(timer);
    }
  };
  const response = await within(fetch(url, { ...init, signal: controller.signal }));
  if (!response.body) {
    over();
    return response;
  }
  const reader = response.body.getReader();
  const body = new ReadableStream<Uint8Array<ArrayBuffer>>({
    async pull(stream) {
      const { done, value } = await within(reader.read());
      if (!done) return stream.enqueue(value);
      over();
      stream.close();
    },
    cancel(reason) {
      over();
      return reader.cancel(reason);
    },
  });
  return new Response(body, { status: response.status, headers: response.headers });
}
