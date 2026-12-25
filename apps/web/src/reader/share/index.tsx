import { Check, Download, Link2, Share2 } from "lucide-react";
import { useTranslations } from "next-intl";
import { type ReactNode, useEffect, useMemo, useRef, useState } from "react";
import { addressPath, ayahPlace } from "@/lib/address";
import { formatNumber } from "@/lib/format";
import { APP_LINKS } from "@/lib/links";
import { backupSourceOfBook } from "@/lib/quran";
import type { Mode } from "../modes";
import type { Ornaments } from "../ornaments";
import { saveFile } from "../save-file";
import { Segmented } from "../segmented";
import { Sheet } from "../sheet";
import type { Tafsir } from "../study/choices";
import { ReaderSwitch } from "../switch";
import type { Ayah, Catalog } from "../types";
import { useMedia } from "../window-shape";
import { partial, rangeTafsir, type SurahTexts, surahTexts } from "./data";
import { drawShareImage, type ImageAssets, loadAssets, toPng } from "./image";
import { loadOptions, type ShareOptions, saveOptions } from "./options";
import { AyahStepper } from "./stepper";
import {
  fileName,
  fittingAnImage,
  imageTooLong,
  inScript,
  rangeReference,
  type Script,
  type ShareTafsir,
  sample,
  scripts,
  shareText,
  textLimit,
  withFirst,
  withLast,
} from "./text";
import "./share.css";

export interface SharePageProps {
  catalog: Catalog;
  /** The ayah the sheet opened on: the start of the range. */
  ayah: Ayah;
  /** The reader's tafsirs, the bundled and the downloaded books, to send one with the ayahs. */
  tafsir: Tafsir;
  /** The mode the reader is in, which the link may open too. */
  mode: Mode;
  /** The frames of the page, which the picture wears too. */
  ornaments: Ornaments;
  onClose: () => void;
  /** The back arrow and Escape: the reader returns to what the page was opened from. */
  onBack: () => void;
}

type Status =
  | "saved"
  | "saveFailed"
  | "copiedImage"
  | "copiedText"
  | "copiedLink"
  | "copyFailed"
  | "shareError";

const scriptLabels = {
  uthmani: "scriptUthmani",
  full: "scriptFull",
  partial: "scriptPartial",
  none: "scriptNone",
} as const satisfies Record<Script, string>;

/** The sheet's own breakpoint (reader.css): under it a sheet fills the phone, above it the preview has a column. */
const wideQuery = "(width >= 640px)";

/**
 * «مشاركة» (native `study/share/AyahShareContent.kt`): a live preview of what will be sent, then the choices, grouped
 * as the display sheet groups them: «مشاركة كـ» image or text, «الآيات» from and to, and the options of the chosen
 * format. «حفظ» (image only) and the share button stay at the foot. On a phone the page fills the screen; a wide
 * window shows the preview beside the choices.
 *
 * The image goes to the system's share sheet as a PNG where the browser can share files, else onto the clipboard;
 * the text goes to the share sheet, else onto the clipboard, and when neither works it is shown to copy by hand. The
 * link to the ayahs goes with either unless it is turned off, under a picture as its caption; «نسخ الرابط» takes it
 * alone. It is an address of the public site (`QuranLink` in shared/core), so it opens the app where that is
 * installed, and it says nothing of who shared it.
 */
export function SharePage({
  catalog,
  ayah,
  tafsir,
  mode,
  ornaments,
  onClose,
  onBack,
}: SharePageProps) {
  const s = useTranslations("Share");
  const titles = useTranslations("Surah");
  const modeName = useTranslations("Reader");
  const surah = catalog.surahs[ayah.surah - 1];
  const count = surah?.count ?? ayah.ayah;
  const wide = useMedia(wideQuery);
  const [options, setOptions] = useState<ShareOptions>(loadOptions);
  const [range, setRange] = useState<[number, number]>([ayah.ayah, ayah.ayah]);
  const [texts, setTexts] = useState<SurahTexts | null>();
  const [attempt, retry] = useState(0);
  const [status, setStatus] = useState<Status>();
  const [busy, setBusy] = useState(false);
  // The mode is offered for this share only: it is about what is on the page now.
  const [sameMode, openSameMode] = useState(false);
  const image = options.format === "image";
  const [first, last] = range;

  function update(change: Partial<ShareOptions>) {
    const next = { ...options, ...change };
    setOptions(next);
    saveOptions(next);
  }

  // biome-ignore lint/correctness/useExhaustiveDependencies: «إعادة المحاولة» counts its attempts to load again.
  useEffect(() => {
    let current = true;
    setTexts(undefined);
    surahTexts(ayah.surah).then(
      (loaded) => current && setTexts(loaded),
      () => current && setTexts(null),
    );
    return () => {
      current = false;
    };
  }, [ayah.surah, attempt]);
  // The offline fallback gives way to every script as soon as the network is back.
  const offline = texts ? partial(texts) : false;
  useEffect(() => {
    if (!offline) return;
    const reconnect = () => retry((n) => n + 1);
    window.addEventListener("online", reconnect);
    return () => window.removeEventListener("online", reconnect);
  }, [offline]);

  // «حُفظت» and a message are about what was sent: a new choice starts over.
  // biome-ignore lint/correctness/useExhaustiveDependencies: the range and the choices are what resets the message.
  useEffect(() => setStatus(undefined), [first, last, options, sameMode]);
  useEffect(() => {
    if (status !== "saved") return;
    const timer = setTimeout(() => setStatus(undefined), 2000);
    return () => clearTimeout(timer);
  }, [status]);

  const ayahs = useMemo(
    () => texts?.ayahs.filter((a) => a.ayah >= first && a.ayah <= last),
    [texts, first, last],
  );
  const online = texts ? !partial(texts) : false;
  const script: Script = online ? options.script : "uthmani";
  const books = tafsir.available.filter((book) => book.book > 0);
  const book = books.find((b) => b.book === options.tafsir);

  // The chosen tafsir's texts of the range; the texts of another range or book must never be shared with this one.
  const [notes, setNotes] = useState<{ key: string; tafsir: ShareTafsir; failed: boolean }>();
  // The book by its id and name: the list of books is made again on every render.
  const bookId = book?.book;
  const bookName = book?.name ?? "";
  const notesKey = bookId && ayahs?.length ? `${bookId}:${first}-${last}` : undefined;
  useEffect(() => {
    if (!bookId || !ayahs?.length || !notesKey || image) return;
    const controller = new AbortController();
    rangeTafsir(bookId, ayah.surah, ayahs, controller.signal).then(
      (loaded) =>
        setNotes({ key: notesKey, tafsir: { name: bookName, texts: loaded }, failed: false }),
      () => {
        if (!controller.signal.aborted)
          setNotes({ key: notesKey, tafsir: { name: bookName, texts: {} }, failed: true });
      },
    );
    return () => controller.abort();
  }, [bookId, bookName, ayahs, notesKey, image, ayah.surah]);
  const chosenNotes = book ? (notes?.key === notesKey ? notes : undefined) : undefined;

  const text = useMemo(() => {
    if (!ayahs?.length || !surah) return undefined;
    if (book && !chosenNotes) return undefined;
    return shareText(ayahs, { number: surah.surah, name: surah.name }, script, chosenNotes?.tafsir);
  }, [ayahs, surah, book, chosenNotes, script]);
  const reading = tafsir.selected[0]?.book;
  const url =
    APP_LINKS.web +
    addressPath({
      place: ayahPlace(ayah.surah * 1000 + first, last),
      ...(sameMode && {
        mode,
        tafsir:
          mode === "tafsir" && reading !== undefined
            ? (backupSourceOfBook(reading) ?? undefined)
            : undefined,
      }),
    });
  const tooLong = !ayahs ? false : image ? imageTooLong(ayahs) : (text?.length ?? 0) > textLimit;

  // The picture: drawn once its fonts and frame are in, again on every change of what it shows.
  const canvas = useRef<HTMLCanvasElement>(null);
  const [assets, setAssets] = useState<{ theme: string; assets: ImageAssets | null }>();
  useEffect(() => {
    if (!image) return;
    let current = true;
    loadAssets(options.imageTheme === "dark", ornaments).then(
      (loaded) => current && setAssets({ theme: options.imageTheme, assets: loaded }),
      () => current && setAssets({ theme: options.imageTheme, assets: null }),
    );
    return () => {
      current = false;
    };
  }, [image, options.imageTheme, ornaments]);
  const ready = assets?.theme === options.imageTheme ? assets.assets : undefined;
  const png = useRef<Promise<File>>(undefined);
  const name = fileName(ayah.surah, first, last);
  const byApp = s("byApp");
  const surahTitle = titles("name", { name: surah?.name ?? "" });
  useEffect(() => {
    const element = canvas.current;
    png.current = undefined;
    if (!image || !ready || !ayahs?.length || !surah || !element) return;
    drawShareImage(
      element,
      {
        ayahs: fittingAnImage(ayahs),
        surahTitle,
        title: surah.title,
        basmala: texts?.basmala,
        theme: options.imageTheme,
        ornaments,
        showAppName: options.showAppName,
        byApp,
      },
      ready,
    );
    // Made ahead, so that the share sheet opens while the click still counts as the reader's own gesture.
    const timer = setTimeout(() => {
      png.current = toPng(element, name);
      png.current.catch(() => {});
    }, 250);
    return () => clearTimeout(timer);
  }, [
    image,
    ready,
    ayahs,
    surah,
    texts,
    options.imageTheme,
    ornaments,
    options.showAppName,
    name,
    byApp,
    surahTitle,
  ]);
  const imageFile = () =>
    (png.current ??= canvas.current ? toPng(canvas.current, name) : Promise.reject());

  const canShare = !!ayahs?.length && !tooLong && !busy && (image ? !!ready : text !== undefined);

  async function share() {
    if (!ayahs?.length || !surah) return;
    setStatus(undefined);
    setBusy(true);
    try {
      if (image) {
        const file = await imageFile();
        // As its caption: beside a file, most apps leave `url` out. One that takes no caption gets the picture alone.
        const captioned = { files: [file], text: `${reference}\n${url}` };
        const data =
          options.link && navigator.canShare?.(captioned) ? captioned : { files: [file] };
        if (navigator.canShare?.(data)) {
          await navigator.share(data);
          return;
        }
        if (typeof ClipboardItem !== "undefined" && navigator.clipboard?.write) {
          await navigator.clipboard.write([new ClipboardItem({ [file.type]: file })]);
          setStatus("copiedImage");
          return;
        }
      }
      const body = image
        ? shareText(ayahs, { number: surah.surah, name: surah.name }, "uthmani")
        : (text ?? "");
      if (navigator.share) {
        await navigator.share(options.link ? { text: body, url } : { text: body });
      } else {
        await navigator.clipboard.writeText(options.link ? `${body}\n${url}` : body);
        setStatus("copiedText");
      }
    } catch (error) {
      if (!(error instanceof DOMException && error.name === "AbortError")) setStatus("shareError");
    } finally {
      setBusy(false);
    }
  }

  async function copyLink() {
    try {
      await navigator.clipboard.writeText(url);
      setStatus("copiedLink");
    } catch {
      setStatus("copyFailed");
    }
  }

  async function save() {
    setBusy(true);
    try {
      const file = await imageFile();
      saveFile(file, file.name);
      setStatus("saved");
    } catch {
      setStatus("saveFailed");
    } finally {
      setBusy(false);
    }
  }

  const reference = surah ? rangeReference(surah.name, first, last) : "";
  const firstAyah = ayahs?.[0];
  return (
    <Sheet
      title={s("page")}
      onClose={onClose}
      size={wide ? "wide" : "full"}
      back={{ label: s("back"), onBack }}
    >
      <div className="share-page">
        <div className="share-body">
          <section className="share-preview" aria-label={s("preview")}>
            {texts === null ? (
              <div role="alert" className="share-frame flex-col gap-3 text-sm">
                {s("failed")}
                <button className="pill" type="button" onClick={() => retry((n) => n + 1)}>
                  {s("retry")}
                </button>
              </div>
            ) : !ayahs ? (
              <div className="share-frame" role="status">
                {s("loading")}
              </div>
            ) : image ? (
              <div className="share-frame">
                {assets && !ready && assets.theme === options.imageTheme ? (
                  <p role="alert" className="text-destructive text-sm">
                    {s("imageFailed")}
                  </p>
                ) : (
                  <canvas
                    ref={canvas}
                    role="img"
                    aria-label={s("imageAlt", { reference })}
                    data-ready={ready ? "" : undefined}
                    className="share-image"
                  />
                )}
              </div>
            ) : (
              // Fixed in height, as the picture's frame is, so that adding ayahs does not move the choices; the text
              // scrolls inside it, tafsir and all.
              <div className="share-text font-naskh" data-testid="share-text">
                {(
                  text ?? shareText(ayahs, { number: ayah.surah, name: surah?.name ?? "" }, script)
                ).slice(0, 4000)}
                {options.link && (
                  <>
                    {"\n"}
                    <span dir="ltr" className="text-muted-foreground text-sm">
                      {url}
                    </span>
                  </>
                )}
              </div>
            )}
          </section>
          <div className="share-options settings">
            <h3>{s("as")}</h3>
            <Segmented
              label={s("as")}
              value={options.format}
              choices={[
                { value: "image", label: s("formatImage") },
                { value: "text", label: s("formatText") },
              ]}
              onChange={(format) => update({ format })}
            />
            <h3>{s("range")}</h3>
            <div className="grid gap-0.5">
              <AyahStepper
                label={s("from")}
                value={first}
                count={count}
                change={(n) => setRange(withFirst(range, n, count))}
              />
              <AyahStepper
                label={s("to")}
                value={last}
                count={count}
                change={(n) => setRange(withLast(range, n, count))}
              />
            </div>
            {image ? (
              <>
                <h3>{s("image")}</h3>
                <div className="grid gap-0.5">
                  <fieldset className="display-row flex min-h-16 items-center gap-3 bg-card px-4 py-3">
                    <legend className="sr-only">{s("theme")}</legend>
                    <span aria-hidden="true" className="flex-1">
                      {s("theme")}
                    </span>
                    <Segmented
                      className="min-w-44"
                      label={s("theme")}
                      value={options.imageTheme}
                      choices={[
                        { value: "light", label: s("themeLight") },
                        { value: "dark", label: s("themeDark") },
                      ]}
                      onChange={(imageTheme) => update({ imageTheme })}
                    />
                  </fieldset>
                  <label className="display-row flex min-h-16 cursor-pointer items-center justify-between gap-4 bg-card px-4 py-3">
                    <span>
                      {s("showAppName")}
                      <small className="block text-muted-foreground">
                        {s("showAppNameSummary")}
                      </small>
                    </span>
                    <ReaderSwitch
                      checked={options.showAppName}
                      onChange={(on) => update({ showAppName: on })}
                    />
                  </label>
                </div>
              </>
            ) : (
              <>
                {/* A sample of the first ayah in each script: the reader picks by what they see. */}
                <h3 id="share-script">{s("script")}</h3>
                <fieldset aria-labelledby="share-script" className="grid gap-0.5">
                  {scripts.map((value) => {
                    const offline = value !== "uthmani" && !online;
                    return (
                      <label key={value} className="display-row share-script">
                        <input
                          type="radio"
                          name="share-script"
                          className="sr-only"
                          checked={script === value}
                          disabled={offline}
                          onChange={() => update({ script: value })}
                        />
                        <span className="min-w-0 flex-1">
                          <span
                            className={`block truncate text-xl leading-loose ${value === "uthmani" ? "quran-font" : "font-naskh"}`}
                          >
                            {firstAyah && !offline
                              ? sample(inScript(firstAyah, value))
                              : s(scriptLabels[value])}
                          </span>
                          <small className="block text-muted-foreground">
                            {offline ? s("scriptOffline") : s(scriptLabels[value])}
                          </small>
                        </span>
                        <Check
                          aria-hidden="true"
                          className={`text-primary ${script === value ? "" : "invisible"}`}
                        />
                      </label>
                    );
                  })}
                </fieldset>
                <h3>{s("tafsir")}</h3>
                <label className="display-row flex min-h-16 items-center gap-3 bg-card px-4 py-3">
                  <span className="flex-1">{s("tafsirBook")}</span>
                  <select
                    className="share-select"
                    value={book?.book ?? ""}
                    onChange={(e) =>
                      update({ tafsir: e.target.value ? Number(e.target.value) : null })
                    }
                  >
                    <option value="">{s("tafsirNone")}</option>
                    {books.map((b) => (
                      <option key={b.book} value={b.book}>
                        {b.name}
                      </option>
                    ))}
                  </select>
                </label>
                {chosenNotes?.failed && (
                  <p role="status" className="px-3 pt-2 text-destructive text-sm">
                    {s("tafsirFailed")}
                  </p>
                )}
              </>
            )}
            <h3>{s("link")}</h3>
            <div className="grid gap-0.5">
              <label className="display-row flex min-h-16 cursor-pointer items-center justify-between gap-4 bg-card px-4 py-3">
                <span>
                  {s("attachLink")}
                  <small className="block text-muted-foreground">{s("attachLinkSummary")}</small>
                </span>
                <ReaderSwitch checked={options.link} onChange={(link) => update({ link })} />
              </label>
              {mode !== "reading" && (
                <label className="display-row flex min-h-16 cursor-pointer items-center justify-between gap-4 bg-card px-4 py-3">
                  <span>
                    {s("sameMode")}
                    <small className="block text-muted-foreground">{modeName(mode)}</small>
                  </span>
                  <ReaderSwitch checked={sameMode} onChange={openSameMode} />
                </label>
              )}
              <button
                type="button"
                className="display-row flex min-h-16 cursor-pointer items-center gap-3 bg-card px-4 py-3 text-start"
                onClick={copyLink}
              >
                <Link2 aria-hidden="true" className="size-5 shrink-0 text-primary" />
                {s("copyLink")}
              </button>
            </div>
            {tooLong && (
              <p role="status" className="px-3 pt-3 text-destructive text-sm">
                {s(image ? "imageTooLong" : "textTooLong")}
              </p>
            )}
          </div>
        </div>
        <div className="share-foot">
          {status && status !== "saved" && (
            <Message status={status}>
              {status === "shareError" && text && (
                <p className="mt-2 wrap-anywhere select-all whitespace-pre-line">
                  {text}
                  {options.link && `\n${url}`}
                </p>
              )}
              {status === "copyFailed" && (
                <p dir="ltr" className="mt-2 wrap-anywhere select-all">
                  {url}
                </p>
              )}
            </Message>
          )}
          <div className="flex gap-2">
            {image && (
              <button type="button" className="pill share-save" disabled={!canShare} onClick={save}>
                {status === "saved" ? (
                  <Check aria-hidden="true" />
                ) : (
                  <Download aria-hidden="true" />
                )}
                {s(status === "saved" ? "saved" : "save")}
              </button>
            )}
            <button
              type="button"
              className="primary-btn share-send"
              disabled={!canShare}
              onClick={share}
            >
              <Share2 aria-hidden="true" />
              {s("share", { count: last - first + 1, formatted: formatNumber(last - first + 1) })}
            </button>
          </div>
        </div>
      </div>
    </Sheet>
  );
}

function Message({ status, children }: { status: Exclude<Status, "saved">; children: ReactNode }) {
  const s = useTranslations("Share");
  const failed = status === "shareError" || status === "saveFailed" || status === "copyFailed";
  return (
    <div
      role="status"
      className={`rounded-xl bg-card p-3 text-sm ${failed ? "text-destructive" : ""}`}
    >
      {s(status)}
      {children}
    </div>
  );
}
