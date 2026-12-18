import type { MetadataRoute } from "next";
import { getTranslations } from "next-intl/server";

/**
 * What a browser needs to install the site as an app. The PNG icons are drawn from icon.svg (docs/store/icon.svg):
 * Android and Chrome want 192 and 512 px rasters, and the maskable one fills the square to the edge, the letters
 * inside the safe circle, so a launcher can cut it to any shape. The colours are the light theme's, which the
 * splash screen shows before the page has read the chosen theme.
 */
export default async function manifest(): Promise<MetadataRoute.Manifest> {
  const t = await getTranslations({ locale: "ar", namespace: "Site" });

  return {
    // Fixed, so a later change of start_url does not make browsers treat it as another app.
    id: "/",
    name: t("name"),
    short_name: t("name"),
    description: t("description"),
    lang: "ar",
    dir: "rtl",
    start_url: "/",
    scope: "/",
    display: "standalone",
    background_color: "#fff9f2",
    theme_color: "#007330",
    categories: ["books", "education"],
    // A link to the site opens in the installed app's window that is already open, instead of a second one.
    launch_handler: { client_mode: ["navigate-existing", "auto"] },
    icons: [
      { src: "/icon.svg", type: "image/svg+xml", sizes: "any", purpose: "any" },
      { src: "/icons/icon-192.png", type: "image/png", sizes: "192x192", purpose: "any" },
      { src: "/icons/icon-512.png", type: "image/png", sizes: "512x512", purpose: "any" },
      {
        src: "/icons/icon-maskable-512.png",
        type: "image/png",
        sizes: "512x512",
        purpose: "maskable",
      },
    ],
  };
}
