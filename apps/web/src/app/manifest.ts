import type { MetadataRoute } from "next";
import { routing } from "@/i18n/routing";

export default function manifest(): MetadataRoute.Manifest {
  return {
    name: "القرآن الكريم",
    short_name: "القرآن",
    description: "فهرس سور القرآن الكريم",
    lang: routing.defaultLocale,
    dir: "rtl",
    start_url: `/${routing.defaultLocale}`,
    scope: "/",
    display: "standalone",
    background_color: "#f7f9f6",
    theme_color: "#1d5c4f",
    icons: [{ src: "/icon.svg", type: "image/svg+xml", sizes: "any", purpose: "any" }],
  };
}
