import { readFileSync } from "node:fs";
import { join } from "node:path";
import type { Metadata } from "next";
import { getTranslations } from "next-intl/server";
import { openGraph } from "@/lib/metadata";
import { parsePolicy, type Span } from "@/lib/policy";

const path = "/privacy";

export async function generateMetadata(): Promise<Metadata> {
  const t = await getTranslations("Privacy");
  const [title, description] = [t("title"), t("description")];
  return {
    title,
    description,
    alternates: { canonical: path },
    openGraph: await openGraph({ title, description, url: path }),
  };
}

/** The privacy policy, from docs/privacy.md as it was at the build: the apps, both stores and Google link here. */
export default function PrivacyPage() {
  const policy = parsePolicy(
    readFileSync(join(process.cwd(), "..", "..", "docs", "privacy.md"), "utf8"),
  );
  return (
    <article className="mx-auto max-w-2xl space-y-5 px-6 py-12 leading-8 sm:py-20">
      {policy.map((block, index) => {
        // The text is fixed at the build: no block is ever moved, so its place names it.
        const key = index;
        if (block.kind === "list") {
          return (
            <ul key={key} className="list-outside list-disc space-y-2 ps-5">
              {block.items.map((item) => (
                <li key={item.map(({ text }) => text).join("")}>
                  <Spans of={item} />
                </li>
              ))}
            </ul>
          );
        }
        if (block.kind === "paragraph") {
          return (
            <p key={key}>
              <Spans of={block.spans} />
            </p>
          );
        }
        return block.level === 1 ? (
          <h1 key={key} className="text-3xl leading-[1.5] font-bold text-balance">
            <Spans of={block.spans} />
          </h1>
        ) : (
          <h2 key={key} className="pt-4 text-xl leading-[1.5] font-bold text-balance">
            <Spans of={block.spans} />
          </h2>
        );
      })}
    </article>
  );
}

function Spans({ of }: { of: Span[] }) {
  return of.map(({ text, bold, href }) => {
    if (href) {
      return (
        <a key={text} href={href} className="text-primary underline">
          {/* An address reads left to right whatever stands around it. */}
          <bdi>{text}</bdi>
        </a>
      );
    }
    return bold ? <strong key={text}>{text}</strong> : text;
  });
}
