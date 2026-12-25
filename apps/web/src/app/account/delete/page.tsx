import { buttonVariants } from "@aywabayan/ui/components/button-variants";
import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { getTranslations } from "next-intl/server";
import { server } from "@/account/present";
import { FEEDBACK_ADDRESS } from "@/lib/feedback";
import { openGraph } from "@/lib/metadata";

const path = "/account/delete";

export async function generateMetadata(): Promise<Metadata> {
  const t = await getTranslations("DeleteAccount");
  const [title, description] = [t("title"), t("description")];
  return {
    title,
    description,
    alternates: { canonical: path },
    openGraph: await openGraph({ title, description, url: path }),
  };
}

/**
 * How to delete an account and what goes with it: the address the stores ask for of an app with accounts, which has to
 * work for someone who no longer has the app. The deletion itself is in Settings, once the reader signed in.
 */
export default async function DeleteAccountPage() {
  if (!server) notFound();
  const t = await getTranslations("DeleteAccount");

  return (
    <article className="mx-auto max-w-xl space-y-5 px-6 py-12 leading-8 sm:py-20">
      <h1 className="text-3xl leading-[1.5] font-bold text-balance">{t("title")}</h1>
      <p>{t("intro")}</p>
      <ol className="list-inside list-[arabic-indic] space-y-2">
        <li>{t("step1")}</li>
        <li>{t("step2")}</li>
      </ol>
      <p>
        {/* A page load, not a Link: the reader reads why it was opened from the address as it starts. */}
        <a
          href="/?account=open"
          className={buttonVariants({ size: "lg", className: "h-auto min-h-11 px-5 py-2" })}
        >
          {t("open")}
        </a>
      </p>
      <p>{t("removed")}</p>
      <p>{t("stays")}</p>
      <p className="text-sm text-muted-foreground">
        {t("help")}{" "}
        <a href={`mailto:${FEEDBACK_ADDRESS}`} dir="ltr" className="text-primary underline">
          {FEEDBACK_ADDRESS}
        </a>
      </p>
    </article>
  );
}
