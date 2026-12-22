import { useTranslations } from "next-intl";
import { useState } from "react";
import { Downloads } from "../listening/downloads";
import { reciterName } from "../listening/reciters";
import { Sheet } from "../sheet";
import { type Tafsir, useBookName } from "../study/choices";
import { Manager } from "../study/manager";
import type { Catalog } from "../types";
import type { Receipt } from "./tabs";

/** Show only missing downloads. The usual download sheets still ask the reader to start each one. */
export function DownloadOffer({
  receipt,
  catalog,
  tafsir,
  onClose,
}: {
  receipt: Receipt & { message: string };
  catalog: Catalog;
  tafsir: Tafsir;
  onClose: () => void;
}) {
  const t = useTranslations();
  const bookName = useBookName(catalog);
  const [open, setOpen] = useState<"books" | "voices">();
  const close = () => setOpen(undefined);
  return (
    <>
      <Sheet title={t("Backup.downloads")} onClose={onClose}>
        <div className="grid gap-4 p-4">
          <p role="status">{receipt.message}</p>
          {receipt.books.length > 0 && (
            <div>
              <p className="mb-2">{receipt.books.map(bookName).join("، ")}</p>
              <button type="button" className="pill" onClick={() => setOpen("books")}>
                {t("Study.manager")}
              </button>
            </div>
          )}
          {receipt.reciters.length > 0 && (
            <div>
              <p className="mb-2">{receipt.reciters.map(reciterName).join("، ")}</p>
              <button type="button" className="pill" onClick={() => setOpen("voices")}>
                {t("Audio.downloads")}
              </button>
            </div>
          )}
        </div>
      </Sheet>
      {open === "books" && <Manager catalog={catalog} tafsir={tafsir} onClose={close} />}
      {open === "voices" && (
        <Downloads catalog={catalog} reader={receipt.reciters[0] ?? ""} onClose={close} />
      )}
    </>
  );
}
