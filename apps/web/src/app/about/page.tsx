import { buttonVariants } from "@aywabayan/ui/components/button-variants";
import type { Metadata } from "next";
import { getTranslations } from "next-intl/server";
import type { ReactNode } from "react";
import hero from "@/assets/about/hero.webp";
import hifz from "@/assets/about/hifz.webp";
import recite from "@/assets/about/recite.webp";
import study from "@/assets/about/study.webp";
import { JsonLd } from "@/components/json-ld";
import { aboutFigures, bookShelves, featureNames, questionNames } from "@/lib/about";
import { textPageMetadata } from "@/lib/metadata";
import { appData, questionsData, siteData, trailData } from "@/lib/structured-data";

export async function generateMetadata(): Promise<Metadata> {
  const t = await getTranslations("About");
  return textPageMetadata("About", "/about", t("metaTitle"));
}

// Pictures of docs/store/app-store/iphone, 560 px wide.
const shots = { hero, study, recite, hifz };

/** What each kind of device has: the message that says so where it is more than a yes or a no. */
const platforms = [
  { row: "mushaf", phones: "yes", web: "yes" },
  { row: "tafsir", phones: "yes", web: "yes" },
  { row: "recite", phones: "yes", web: "yes" },
  { row: "hifz", phones: "yes", web: "yes" },
  { row: "listening", phones: "yes", web: "yes" },
  { row: "offline", phones: "yes", web: "offlineWeb" },
  { row: "reminders", phones: "yes", web: "remindersWeb" },
  { row: "widgets", phones: "yes", web: "no" },
  { row: "car", phones: "yes", web: "no" },
] as const;

/**
 * What the app is, for who has not opened it: the one page of the site that describes it whole, so the one that search
 * engines and assistants are led to (structured-data.ts, llms.txt). What it claims of a platform has to hold there.
 */
export default async function AboutPage() {
  const t = await getTranslations();
  const figures = aboutFigures();

  return (
    <div className="mx-auto max-w-5xl px-4 py-10 sm:px-6 sm:py-16 lg:px-8">
      <JsonLd
        data={[
          ...(await siteData()),
          await appData(),
          await questionsData(),
          await trailData({ name: t("About.title"), path: "/about" }),
        ]}
      />

      <header className="mx-auto max-w-3xl text-center">
        {/* biome-ignore lint/performance/noImgElement: a fixed 80 px SVG, which next/image would not shrink. */}
        <img
          src="/icon.svg"
          alt=""
          width={80}
          height={80}
          className="mx-auto size-20 rounded-3xl"
        />
        <h1 className="mt-6 text-3xl leading-[1.5] font-bold text-balance sm:text-5xl sm:leading-[1.5]">
          {t("About.heading")}
        </h1>
        <p className="mt-4 text-lg leading-9 text-pretty text-muted-foreground">
          {t("About.lead")}
        </p>
        <div className="mt-8 flex flex-wrap justify-center gap-3">
          {/* Not a Link, either of them: the reader starts with a page of its own, and /app sends a phone to a store. */}
          <a href="/" className={buttonVariants({ size: "lg", className: "h-12 px-6 text-base" })}>
            {t("About.read")}
          </a>
          <a
            href="/app"
            className="inline-flex h-12 items-center rounded-lg border px-6 font-medium transition-colors hover:bg-muted"
          >
            {t("About.get")}
          </a>
        </div>
      </header>

      <dl
        aria-label={t("About.numbers")}
        className="mt-12 grid grid-cols-2 gap-y-6 border-y py-6 text-center sm:grid-cols-4"
      >
        {(["pages", "books", "recitations", "themes"] as const).map((name) => (
          <div key={name} className="flex flex-col-reverse justify-end gap-1 px-3">
            <dt className="text-sm text-muted-foreground">{t(`About.number.${name}`)}</dt>
            <dd className="text-3xl font-bold text-primary">{figures[name]}</dd>
          </div>
        ))}
      </dl>

      <ul className="mt-10 grid grid-cols-2 gap-3 sm:grid-cols-4 sm:gap-4">
        {(["hero", "study", "recite", "hifz"] as const).map((name) => (
          <li key={name}>
            {/* biome-ignore lint/performance/noImgElement: a WebP of its own size, 70 KB at the most. */}
            <img
              src={shots[name].src}
              alt={t(`About.shots.${name}`)}
              width={shots[name].width}
              height={shots[name].height}
              loading="lazy"
              className="h-auto w-full rounded-2xl border"
            />
          </li>
        ))}
      </ul>

      <Part id="features" title={t("About.features")}>
        <div className="grid gap-x-12 gap-y-10 md:grid-cols-2">
          {featureNames.map((name) => (
            <article key={name}>
              <h3 className="text-xl leading-[1.6] font-bold">
                {t(`About.feature.${name}.title`)}
              </h3>
              <p className="mt-2 leading-8">{t(`About.feature.${name}.body`, figures)}</p>
              <ul className="mt-3 list-outside list-disc space-y-1.5 ps-5 leading-7 text-muted-foreground">
                {t(`About.feature.${name}.points`, figures)
                  .split("\n")
                  .map((point) => (
                    <li key={point}>{point}</li>
                  ))}
              </ul>
            </article>
          ))}
        </div>
      </Part>

      <Part id="books" title={t("About.shelves")}>
        <p className="max-w-3xl leading-8 text-muted-foreground">{t("About.shelvesBody")}</p>
        <dl className="mt-6 divide-y border-y">
          {bookShelves().map(({ category, names }) => (
            <div key={category} className="grid gap-x-8 gap-y-1 py-4 sm:grid-cols-[14rem_1fr]">
              <dt>
                <span className="block font-bold">{t(`Study.category.${category}`)}</span>
                <span className="block text-sm leading-6 text-muted-foreground">
                  {t(`Study.categoryAbout.${category}`)}
                </span>
              </dt>
              <dd className="leading-8">{names.map((name) => t(name)).join("، ")}</dd>
            </div>
          ))}
        </dl>
      </Part>

      <Part id="platforms" title={t("About.platforms")}>
        <table className="w-full border-y text-start">
          <thead>
            <tr className="border-b">
              <th scope="col" className="py-3 pe-4 text-start font-bold">
                {t("About.platform.feature")}
              </th>
              <th scope="col" className="py-3 pe-4 text-start font-bold">
                {t("About.platform.phones")}
              </th>
              <th scope="col" className="py-3 text-start font-bold">
                {t("About.platform.web")}
              </th>
            </tr>
          </thead>
          <tbody className="divide-y">
            {platforms.map(({ row, phones, web }) => (
              <tr key={row}>
                <th scope="row" className="py-3 pe-4 text-start leading-7 font-medium">
                  {t(`About.row.${row}`)}
                </th>
                <td className="py-3 pe-4 leading-7 text-muted-foreground">
                  {t(`About.${phones}`)}
                </td>
                <td className="py-3 leading-7 text-muted-foreground">{t(`About.${web}`)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </Part>

      <Part id="faq" title={t("About.faq")}>
        <div className="grid gap-x-12 gap-y-8 md:grid-cols-2">
          {questionNames.map((name) => (
            <article key={name}>
              <h3 className="text-lg leading-[1.6] font-bold">{t(`About.question.${name}.q`)}</h3>
              <p className="mt-2 leading-8 text-muted-foreground">
                {t(`About.question.${name}.a`, figures)}
              </p>
            </article>
          ))}
        </div>
      </Part>
    </div>
  );
}

function Part({ id, title, children }: { id: string; title: string; children: ReactNode }) {
  return (
    <section aria-labelledby={id} className="mt-16">
      <h2 id={id} className="mb-6 text-2xl leading-[1.5] font-bold text-balance sm:text-3xl">
        {title}
      </h2>
      {children}
    </section>
  );
}
