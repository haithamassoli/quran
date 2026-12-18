import { describe, expect, it } from "vitest";
import { browserDetails, mailtoLink } from "./feedback";

describe("feedback", () => {
  it("encodes Arabic text, spaces and line breaks the way mail apps read them", () => {
    // A `+` for a space would stay a plus sign in the message; a bare `&` would end the body.
    expect(mailtoLink("a@b.c", "سلام & شكر", "أهلًا\nإصدار 1.2?")).toBe(
      "mailto:a@b.c?subject=%D8%B3%D9%84%D8%A7%D9%85%20%26%20%D8%B4%D9%83%D8%B1" +
        "&body=%D8%A3%D9%87%D9%84%D9%8B%D8%A7%0D%0A%D8%A5%D8%B5%D8%AF%D8%A7%D8%B1%201.2%3F",
    );
  });

  it("names the browser under the ones that imitate it", () => {
    const edge =
      "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36 Edg/131.0.0.0";
    expect(browserDetails(edge)).toEqual({ system: "Windows", browser: "Edge 131" });
    const chromeIos =
      "Mozilla/5.0 (iPhone; CPU iPhone OS 18_2 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) CriOS/131.0.6778.73 Mobile/15E148 Safari/604.1";
    expect(browserDetails(chromeIos)).toEqual({ system: "iOS 18", browser: "Chrome 131" });
    const safari =
      "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.2 Safari/605.1.15";
    expect(browserDetails(safari)).toEqual({ system: "macOS", browser: "Safari 18" });
  });
});
