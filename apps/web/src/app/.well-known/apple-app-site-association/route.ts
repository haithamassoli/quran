/**
 * Lets the iPhone and iPad app open the site's links itself (Universal Links). Apple's servers fetch this file and
 * hand it to the devices, so a change takes up to a day to reach them.
 *
 * Only the addresses of a place in the mushaf (`QuranLink` in shared/core). The home page stays with the browser,
 * where one reads without the app, but for the ayahs and pages older links name in its hash.
 */
const components = [
  ...["surah", "page", "juz", "hizb"].map((place) => ({ "/": `/${place}/*` })),
  { "/": "/", "#": "ayah-*" },
  { "/": "/", "#": "page-*" },
];

export const GET = () =>
  Response.json({
    applinks: {
      details: [
        {
          appIDs: [
            "U3C6DM4QX4.com.haithamassoli.aywabayan",
            // The debug build has an id of its own, to live beside the one from the App Store.
            "U3C6DM4QX4.com.haithamassoli.aywabayan.debug",
          ],
          components,
        },
      ],
    },
  });
