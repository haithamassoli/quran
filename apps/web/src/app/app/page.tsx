import type { Metadata } from "next";
import Link from "next/link";
import { getTranslations } from "next-intl/server";
import appStore from "@/assets/app/app-store.svg";
import googlePlay from "@/assets/app/google-play.png";
import qr from "@/assets/app/qr.svg";
import { IpadToStore } from "@/components/ipad-to-store";
import { APP_LINKS } from "@/lib/links";
import { textPageMetadata } from "@/lib/metadata";

export async function generateMetadata(): Promise<Metadata> {
  const metadata = await textPageMetadata("GetApp", "/app");
  // The title names the app itself, for the preview in a chat: the site's name after it would say it twice.
  return { ...metadata, title: { absolute: String(metadata.title) } };
}

/**
 * Where the app is had, for a computer: a phone that opens this address goes on to its store without seeing the page
 * (next.config.ts), an iPad once the page has loaded. The badges are the stores' own Arabic artwork, Google's without
 * the margin around it: the gap keeps free the quarter of a badge's height that its guidelines ask for. The QR code
 * holds APP_LINKS.app, so the camera of a phone ends in its store; it was made once, since the address is fixed:
 * `uvx segno --error=m --border=4 --light=white --no-size --title=… --output=qr.svg <address>`.
 */
export default async function GetAppPage() {
  const t = await getTranslations("GetApp");

  return (
    <div className="mx-auto flex max-w-2xl flex-col items-center px-6 py-12 text-center sm:py-16">
      <IpadToStore />
      {/* biome-ignore lint/performance/noImgElement: a fixed 80 px SVG, which next/image would not shrink. */}
      <img src="/icon.svg" alt="" width={80} height={80} className="size-20 rounded-3xl" />
      <h1 className="mt-6 text-3xl leading-[1.5] font-bold text-balance">{t("title")}</h1>
      <p className="mt-2 leading-8 text-pretty text-muted-foreground">{t("description")}</p>
      <div className="mt-8 flex flex-wrap items-center justify-center gap-4">
        <a href={APP_LINKS.ios} className="rounded-lg">
          {/* biome-ignore lint/performance/noImgElement: an SVG, which next/image would not shrink. */}
          <img
            src={appStore.src}
            alt={t("appStore")}
            width={168}
            height={56}
            className="h-14 w-auto"
          />
        </a>
        <a href={APP_LINKS.android} className="rounded-lg">
          {/* biome-ignore lint/performance/noImgElement: 7 KB at three times its size, for every screen. */}
          <img
            src={googlePlay.src}
            alt={t("googlePlay")}
            width={188}
            height={56}
            className="h-14 w-auto"
          />
        </a>
      </div>
      <Link
        href="/"
        className="mt-4 inline-flex h-11 items-center rounded-lg border px-5 font-medium transition-colors hover:bg-muted"
      >
        {t("web")}
      </Link>
      <Link href="/about" className="mt-4 text-primary underline">
        {t("features")}
      </Link>
      {/* A phone cannot scan its own screen. */}
      <figure className="mt-10 hidden flex-col items-center gap-3 sm:flex">
        {/* White in every theme, with the margin the code needs in the picture: cameras miss an inverted one. It is 37
            modules wide, five pixels each, so that no edge is blurred. */}
        {/* biome-ignore lint/performance/noImgElement: an SVG, which next/image would not shrink. */}
        <img
          src={qr.src}
          alt={t("qr")}
          width={185}
          height={185}
          className="size-[185px] rounded-2xl ring-1 ring-border"
        />
        <figcaption className="text-sm text-muted-foreground">{t("scan")}</figcaption>
      </figure>
    </div>
  );
}
