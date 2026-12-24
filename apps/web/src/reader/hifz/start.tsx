import { BookOpen, ListPlus, RotateCcw, Sprout } from "lucide-react";
import { useTranslations } from "next-intl";
import type { Path } from "./model";
import { Lead } from "./parts";

const paths = { begin: Sprout, continue: ListPlus, restore: RotateCcw, maintain: BookOpen };

/** «أين أنت من الحفظ؟»: the one question everything else follows from. */
export function Start({ choose }: { choose: (path: Path) => void }) {
  const t = useTranslations("Hifz");
  return (
    <div className="mx-auto w-full max-w-3xl pb-4">
      <h3 className="px-1 text-3xl leading-tight font-bold">{t("start")}</h3>
      <p className="mt-2 mb-6 px-1 text-muted-foreground">{t("startHint")}</p>
      <div className="grid gap-3 @2xl:grid-cols-2">
        {(Object.keys(paths) as Path[]).map((path) => {
          const Icon = paths[path];
          return (
            <button key={path} type="button" className="hifz-door" onClick={() => choose(path)}>
              <span className="hifz-tile">
                <Icon aria-hidden />
              </span>
              <span className="min-w-0 flex-1">
                <span className="block font-semibold">{t(`path.${path}`)}</span>
                <span className="block text-sm text-muted-foreground">{t(`pathHint.${path}`)}</span>
              </span>
              <Lead />
            </button>
          );
        })}
      </div>
    </div>
  );
}
