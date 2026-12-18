/**
 * «ملاحظات واقتراحات»: a message to the developer for the reader's mail app, as the native app writes it
 * (`shared/ui/.../settings/Feedback.kt`): the subject and the greeting written, and under a line what helps with a
 * problem, the system and the browser by name and major version. Not the whole user agent, nor anything that names
 * the reader or the device; the reader sees it and can delete it before sending.
 */
export const FEEDBACK_ADDRESS = "haitham.b.assoli@gmail.com";

/**
 * As a `mailto:` link (RFC 6068): the subject and the body percent-encoded as UTF-8 once each (spaces as %20, never
 * `+`), line breaks as CRLF.
 */
export function mailtoLink(to: string, subject: string, body: string): string {
  const crlf = body.replace(/\r?\n/g, "\r\n");
  return `mailto:${to}?subject=${encodeURIComponent(subject)}&body=${encodeURIComponent(crlf)}`;
}

/** The system and the browser of [userAgent], each with its major version where it says one. */
export function browserDetails(userAgent: string): { system: string; browser: string } {
  const version = (pattern: RegExp) => userAgent.match(pattern)?.[1]?.replace(/_/g, ".");
  const ios = version(/(?:iPhone|iPad|iPod).*? OS (\d+)/);
  const android = version(/Android (\d+)/);
  const system =
    (ios && `iOS ${ios}`) ||
    (android && `Android ${android}`) ||
    (/Windows/.test(userAgent) && "Windows") ||
    (/Mac OS X|Macintosh/.test(userAgent) && "macOS") ||
    (/CrOS/.test(userAgent) && "ChromeOS") ||
    (/Linux/.test(userAgent) && "Linux") ||
    "?";
  // In this order: Edge and Opera say Chrome too, Chrome says Safari, and every iOS browser is Safari underneath.
  const browsers: [string, RegExp][] = [
    ["Edge", /Edg(?:e|A|iOS)?\/(\d+)/],
    ["Opera", /OPR\/(\d+)/],
    ["Samsung Internet", /SamsungBrowser\/(\d+)/],
    ["Firefox", /(?:Firefox|FxiOS)\/(\d+)/],
    ["Chrome", /(?:Chrome|CriOS)\/(\d+)/],
    ["Safari", /Version\/(\d+).*Safari/],
  ];
  for (const [name, pattern] of browsers) {
    const major = version(pattern);
    if (major) return { system, browser: `${name} ${major}` };
  }
  return { system, browser: "?" };
}
