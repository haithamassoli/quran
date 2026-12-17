import { describe, expect, it } from "vitest";
import { readLimited } from "./body";

const streamed = (...parts: string[]) =>
  new Response(
    new ReadableStream({
      start(controller) {
        for (const part of parts) controller.enqueue(new TextEncoder().encode(part));
        controller.close();
      },
    }),
  );

describe("readLimited", () => {
  it("reads a body within the limit whole", async () => {
    const body = await readLimited(streamed('{"ayas":', "[]}"), 11);
    expect(new TextDecoder().decode(body ?? undefined)).toBe('{"ayas":[]}');
  });

  it("drops a body that streams past the limit", async () => {
    expect(await readLimited(streamed("12345", "67890", "1"), 10)).toBeNull();
  });

  it("drops a body whose declared length is past the limit without reading it", async () => {
    const response = new Response("short", { headers: { "Content-Length": "4096" } });
    expect(await readLimited(response, 1024)).toBeNull();
  });
});
