---
paths:
  - "apps/web/src/app/{about,llms.txt}/**"
  - "apps/web/src/app/surah/page.tsx"
  - "apps/web/src/app/{page,robots,sitemap}.{ts,tsx}"
  - "apps/web/src/lib/{about,structured-data,metadata}.ts"
  - "apps/web/src/components/{surah-article,surah-row,home-intro,site-links,json-ld}.tsx"
---

# What search engines and assistants get

They read the HTML of a page, many of them without running it, and the mushaf comes only with the code and is drawn.
Only the site has this.

## The words beside the mushaf

- **Each page with the mushaf has its words in the HTML**: what the site is on `/`, and the facts and the text of the
  surah on its page. A browser without scripts shows them as the page, and on a site
  without the pack they are in the place of the mushaf.
- They go once the mushaf is open, which has words of its own for a screen reader: they would stay as the reader turns
  on, and read out the ayahs hidden while memorizing.
- They only say what the address shows: at a page, a juz or a hizb the facts of its surah without its text. Words written for search engines alone would count against the site.
- They cost the first visit time, so a long surah is quoted from its beginning only. Measure a surah's page on a slow
  connection before you add to them.
- An ayah, a page, a juz and a hizb are parts of their surah's page for a search engine (`canonical`), so that the
  thousands of ayahs do not compete with the 114 surahs.

## The pages they are led to

- **`/about`**, «مزايا آي وبيان», describes the whole app for who has not opened it, with the questions people ask. The
  foot of each page and «عن التطبيق» in the settings lead to it. It counts the books and the voices from the catalogs;
  a new feature, or one that reaches another platform, has to be written into it.
- **`/surah`** lists the 114 surahs as plain links: the home page is the mushaf and lists none.
- **`/llms.txt`** has the words of `/about` as one text, with its books and its table of the platforms.
- The structured data of a page repeats what it shows, and holds no rating as long as the stores have none.

## Check

- With JavaScript off, `/` and `/surah/18` are pages to read, and lead on to the list of the surahs.
- Turn on from the page that an address opened, and memorize it: a screen reader meets the words of the mushaf alone.
- After a change of the structured data, Google's Rich Results Test on a preview of the deployment.
