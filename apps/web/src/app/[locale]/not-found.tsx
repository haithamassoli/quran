import { buttonVariants } from "@aywabayan/ui/components/button";
import { getTranslations } from "next-intl/server";
import { Link } from "@/i18n/navigation";

export default async function NotFound() {
  const t = await getTranslations("NotFound");

  return (
    <div className="mx-auto max-w-3xl px-6 py-20 sm:px-8">
      <h1 className="font-naskh text-4xl leading-[1.5] font-bold">{t("title")}</h1>
      <p className="mt-2 text-muted-foreground">{t("body")}</p>
      <Link href="/" className={buttonVariants({ size: "lg", className: "mt-6 px-4" })}>
        {t("back")}
      </Link>
    </div>
  );
}
