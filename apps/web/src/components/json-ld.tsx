/** What the page is in schema.org's terms, for search engines (Next.js's JSON-LD guide): one or several things. */
export function JsonLd({ data }: { data: Record<string, unknown> | Record<string, unknown>[] }) {
  const json = JSON.stringify({
    "@context": "https://schema.org",
    ...(Array.isArray(data) ? { "@graph": data } : data),
  });
  return (
    <script
      type="application/ld+json"
      // biome-ignore lint/security/noDangerouslySetInnerHtml: JSON with every `<` escaped, so no text can close the tag.
      dangerouslySetInnerHTML={{ __html: json.replace(/</g, "\\u003c") }}
    />
  );
}
