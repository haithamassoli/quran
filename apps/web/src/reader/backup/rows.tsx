import { useTranslations } from "next-intl";
import { useRef, useState, useSyncExternalStore } from "react";
import { hasAccount } from "@/account/present";
import { subscribeAccount } from "@/account/session";
import { formatNumber } from "@/lib/format";
import { LinkRow } from "../link-row";
import { notify } from "../notice";
import { Sheet } from "../sheet";
import type { Catalog } from "../types";
import { type Backup, checked } from "./convert";
import { applyBackup, downloadBackup, maxBackupBytes, readFile } from "./storage";

function Summary({ backup }: { backup: Backup }) {
  const t = useTranslations("Backup");
  const counts = {
    // Count the same sections as the phones, including unplaced bookmarks and note-only passages.
    bookmarks: backup.bookmarks.length,
    stars: backup.saved.filter((row) => row.note === null).length,
    notes: backup.saved.filter((row) => row.note !== null).length,
    highlights: backup.annotations.length,
  };
  return (
    <>
      <p>
        {t("from", {
          platform: t(backup.source),
          date: new Date(backup.exportedAt).toLocaleDateString("ar-u-nu-arab", {
            dateStyle: "long",
          }),
        })}
      </p>
      <ul className="rounded-2xl bg-card px-4 py-3">
        {(["bookmarks", "stars", "notes", "highlights"] as const).map((key) => (
          <li key={key}>{t(key, { n: formatNumber(counts[key]) })}</li>
        ))}
      </ul>
      <p>{t("replace")}</p>
    </>
  );
}

type Confirmation =
  | { action: "export" | "undo" }
  | { action: "import"; file: ReturnType<typeof checked> };

/** [undo]: there is an import to take back (`hasUndo`), which the search of Settings needs to know as well. */
export function BackupRows({ catalog, undo }: { catalog: Catalog; undo: boolean }) {
  const t = useTranslations("Backup");
  const cancel = useTranslations("Navigation")("cancel");
  const input = useRef<HTMLInputElement>(null);
  const signedIn = useSyncExternalStore(subscribeAccount, hasAccount, () => false);
  const [dialog, show] = useState<Confirmation>();
  const [busy, setBusy] = useState(false);

  async function choose(file: File) {
    if (file.size > maxBackupBytes) return notify(t("invalid"));
    setBusy(true);
    try {
      show({ action: "import", file: checked(await readFile(file)) });
    } catch (error) {
      const problem = error instanceof Error ? error.message : "";
      notify(
        t(
          problem === "newer-version"
            ? "newer"
            : problem === "not-json" || problem === "not-a-backup"
              ? "invalid"
              : "damaged",
        ),
      );
    } finally {
      setBusy(false);
    }
  }
  async function confirm(choice: Confirmation) {
    setBusy(true);
    try {
      if (choice.action === "export") await downloadBackup(catalog);
      else await applyBackup(catalog, choice.action === "import" ? choice.file.json : undefined);
      show(undefined);
    } catch {
      show(undefined);
      notify(t(`${choice.action}Error`));
    } finally {
      setBusy(false);
    }
  }
  return (
    <>
      <div className="settings-group">
        <LinkRow
          setting="BACKUP_EXPORT"
          title={t("export")}
          summary={t("exportSummary")}
          disabled={busy}
          onClick={() => show({ action: "export" })}
        />
        <LinkRow
          setting="BACKUP_IMPORT"
          title={t("import")}
          summary={t("importSummary")}
          disabled={busy}
          onClick={() => input.current?.click()}
        />
        {undo && (
          <LinkRow
            setting="BACKUP_UNDO"
            title={t("undo")}
            summary={t("undoSummary")}
            disabled={busy}
            onClick={() => show({ action: "undo" })}
          />
        )}
      </div>
      <input
        hidden
        ref={input}
        type="file"
        accept=".json,*/*"
        onChange={(event) => {
          const file = event.target.files?.[0];
          event.target.value = "";
          if (file) void choose(file);
        }}
      />
      {dialog && (
        <Sheet
          title={t(
            dialog.action === "export"
              ? "export"
              : dialog.action === "undo"
                ? "undoTitle"
                : "importTitle",
          )}
          onClose={() => {
            if (!busy) show(undefined);
          }}
        >
          <div className="grid gap-4 p-4">
            {dialog.action === "import" ? (
              <Summary backup={dialog.file.backup} />
            ) : (
              <p>{t(dialog.action === "export" ? "exportBody" : "undoBody")}</p>
            )}
            {/* The sync takes both for changes the reader made here. */}
            {signedIn && dialog.action !== "export" && <p>{t("everywhere")}</p>}
            <div className="flex flex-wrap gap-2">
              <button
                type="button"
                className="primary-btn"
                disabled={busy}
                onClick={() => void confirm(dialog)}
              >
                {t(`${dialog.action}Button`)}
              </button>
              <button
                type="button"
                className="pill"
                disabled={busy}
                onClick={() => show(undefined)}
              >
                {cancel}
              </button>
            </div>
          </div>
        </Sheet>
      )}
    </>
  );
}
