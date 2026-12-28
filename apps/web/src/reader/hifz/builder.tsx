import { Bookmark, Check, Play } from "lucide-react";
import { type ReactNode, useId, useState } from "react";
import { formatNumber } from "@/lib/format";
import { hifzScopeRequest } from "@/lib/quran";
import { typedDirection } from "@/lib/typed-direction";
import { Segmented } from "../segmented";
import { Sheet } from "../sheet";
import { ReaderSwitch } from "../switch";
import type { Catalog } from "../types";
import { chosenParts, everything, From, type Parts, pickingOf } from "./from";
import type { Examiner, Goal, Marking, QuestionKind, Request, SavedTest } from "./model";
import { Picks, Section } from "./parts";
import type { Setup } from "./setup";
import type { Hifz } from "./store";
import { useWords, type Words } from "./words";

const kinds: QuestionKind[] = [
  "continue",
  "complete",
  "previous",
  "first",
  "join",
  "surahs",
  "order",
  "place",
  "similar",
];
/** «منوّعة»: what most readers are asked, without the kinds that need a page or a surah known by its number. */
const mixed: QuestionKind[] = ["continue", "complete", "previous", "join", "order", "similar"];
type Asked = "continue" | "mixed" | "own";
type Until = "count" | "minutes" | "endless";

/** What the reader has chosen so far. A choice left for another keeps its answer, for the way back to it. */
interface Draft {
  scope: Parts;
  until: Until;
  count: number;
  minutes: number;
  lines: number;
  asked: Asked;
  own: QuestionKind[];
  examiner: Examiner;
  marking: Marking;
}

const same = (a: QuestionKind[], b: QuestionKind[]) =>
  a.length === b.length && a.every((kind) => b.includes(kind));

function draftOf(exam: boolean, goal: Goal | null, test?: SavedTest): Draft {
  if (!test)
    return {
      // An exam to prepare for is of its own pages until the reader says otherwise.
      scope:
        exam && goal
          ? { ...everything, pages: [{ first: goal.firstPage, last: goal.lastPage }] }
          : everything,
      until: "count",
      count: 5,
      minutes: 10,
      lines: exam ? 15 : 3,
      asked: "continue",
      own: [],
      examiner: "app",
      marking: { prompt: 50, opening: 100 },
    };
  const { scope, count, minutes, endless, lines = 3, kinds } = test.request;
  const asked = same(kinds, ["continue"]) ? "continue" : same(kinds, mixed) ? "mixed" : "own";
  return {
    scope: scope ? { juzs: scope.juzs, surahs: scope.surahs, pages: scope.pages } : everything,
    until: endless ? "endless" : minutes ? "minutes" : "count",
    count,
    minutes: minutes || 10,
    lines,
    asked,
    own: asked === "own" ? kinds : [],
    examiner: test.examiner ?? "app",
    marking: test.marking ?? { prompt: 50, opening: 100 },
  };
}

const kindsOf = ({ asked, own }: Draft): QuestionKind[] =>
  asked === "continue" ? ["continue"] : asked === "mixed" ? mixed : own;

/** «قصير», «متوسط» and «صفحة», in lines. */
const lengths = [3, 7, 15];
/** The numbers to choose from, with the one a kept test [has] when another version of the app offered it. */
const offered = (choices: number[], has?: number) =>
  !has || choices.includes(has) ? choices : [...choices, has].sort((a, b) => a - b);

/** What a test is made of, but for its name: the same choices always read the same. */
function made(draft: Draft, exam: boolean): Pick<SavedTest, "request" | "marking" | "examiner"> {
  const { scope, until, count, minutes, lines, marking, examiner } = draft;
  const asked: QuestionKind[] = exam ? ["continue"] : kindsOf(draft);
  const request: Request = {
    ...JSON.parse(hifzScopeRequest(JSON.stringify(scope), JSON.stringify(asked), count, lines)),
    minutes: !exam && until === "minutes" ? minutes : 0,
    endless: !exam && until === "endless",
    // As an examiner picks: from anywhere, not from where the reader is weak.
    leaning: !exam,
  };
  return exam ? { request, marking, examiner } : { request };
}

/** The name of a test, which the reader can take as it is proposed. */
function NameField({
  label,
  name,
  onChange,
}: {
  label: string;
  name: string;
  onChange: (name: string) => void;
}) {
  return (
    <label className="grid gap-2">
      <span className="font-semibold">{label}</span>
      <input
        type="text"
        dir={typedDirection(name)}
        maxLength={60}
        className="min-h-12 rounded-xl border border-input bg-card px-3"
        value={name}
        onChange={(event) => onChange(event.target.value)}
      />
    </label>
  );
}

/** Asks what to call the test, and keeps it. */
function Keep({
  proposed,
  words: { t },
  keep,
  onClose,
}: {
  proposed: string;
  words: Words;
  keep: (name: string) => void;
  onClose: () => void;
}) {
  const [name, setName] = useState(proposed);
  return (
    <Sheet title={t("keepTest")} onClose={onClose}>
      <form
        className="grid gap-4 p-5"
        onSubmit={(event) => {
          event.preventDefault();
          if (name.trim()) keep(name.trim());
        }}
      >
        <NameField label={t("testName")} name={name} onChange={setName} />
        <button type="submit" className="primary-btn hifz-main w-full" disabled={!name.trim()}>
          {t("save")}
        </button>
      </form>
    </Sheet>
  );
}

/** «من يسمّع لك؟» and what a mistake costs. */
function ExamFields({
  examiner,
  marking,
  words: { t },
  onChange,
}: Pick<Draft, "examiner" | "marking"> & {
  words: Words;
  onChange: (change: Partial<Draft>) => void;
}) {
  const mark = (value: number) => ({ value, label: t(`mark.${String(value) as "25"}`) });
  return (
    <>
      <Section title={t("examiner")}>
        <Segmented
          label={t("examiner")}
          className="plan-tabs"
          value={examiner}
          choices={(["app", "person"] as const).map((value) => ({
            value,
            label: t(`examinerIs.${value}`),
          }))}
          onChange={(examiner) => onChange({ examiner })}
        />
        <p className="mt-2 px-1 text-sm text-muted-foreground">{t(`examinerHint.${examiner}`)}</p>
      </Section>
      <Section title={t("markPrompt")}>
        <Picks
          label={t("markPrompt")}
          choices={[25, 50, 100].map(mark)}
          chosen={(prompt) => prompt === marking.prompt}
          onPick={(prompt) => onChange({ marking: { ...marking, prompt } })}
        />
      </Section>
      <Section title={t("markOpening")}>
        <Picks
          label={t("markOpening")}
          choices={[50, 100, 200].map(mark)}
          chosen={(opening) => opening === marking.opening}
          onPick={(opening) => onChange({ marking: { ...marking, opening } })}
        />
      </Section>
    </>
  );
}

/**
 * A test put together on one page, to take now, to keep in «اختباراتي», or both. For an [exam] it asks who listens and
 * what a mistake costs instead of the kinds. With [test] it changes one that is kept.
 */
export function Builder({
  catalog,
  hifz: { record, send },
  exam,
  test,
  start,
  close,
}: {
  catalog: Catalog;
  hifz: Hifz;
  exam: boolean;
  test?: SavedTest;
  start: (setup: Setup) => void;
  close: () => void;
}) {
  const words = useWords(catalog);
  const { t, n } = words;
  const id = useId();
  const [draft, setDraft] = useState(() => draftOf(exam, record.plan.goal, test));
  const [name, setName] = useState(test?.name ?? "");
  const [picking, setPicking] = useState(() => pickingOf(draft.scope, record));
  const [trial, setTrial] = useState(test?.dry ?? false);
  const [naming, setNaming] = useState(false);
  const set = (change: Partial<Draft>) => setDraft((draft) => ({ ...draft, ...change }));
  const { scope, until, asked, own, examiner, marking } = draft;
  const chosen = chosenParts(scope, picking, record);
  const ready = !!chosen && (exam || kindsOf(draft).length > 0);
  const parts = made({ ...draft, scope: chosen ?? scope }, exam);
  /** Keeps it, and goes back to where it stands then. */
  const save = (as: string, id?: number) => {
    const at = Date.now();
    if (send({ type: "save", test: { ...parts, id: id ?? at, name: as, at, dry: trial } })) close();
  };
  const go = () => {
    const kind = exam ? "exam" : "practice";
    start({
      kind,
      title: t(`test.${kind}`),
      request: parts.request,
      ...(exam && { marking, examiner }),
      trial,
    });
  };

  let long: ReactNode;
  if (exam || until === "count")
    long = (
      <Picks
        label={t("howMuch")}
        choices={offered([3, 5, 10, 20], test?.request.count).map((value) => ({
          value,
          label: exam ? t("questions", n(value)) : formatNumber(value),
        }))}
        chosen={(count) => count === draft.count}
        onPick={(count) => set({ count })}
      />
    );
  else if (until === "minutes")
    long = (
      <Picks
        label={t("howMuch")}
        choices={offered([5, 10, 15, 30], test?.request.minutes).map((value) => ({
          value,
          label: t("minutesOf", n(value)),
        }))}
        chosen={(minutes) => minutes === draft.minutes}
        onPick={(minutes) => set({ minutes })}
      />
    );
  else long = <p className="px-1 text-muted-foreground">{t("endlessHint")}</p>;

  return (
    <div className="hifz-form hifz-wide hifz-builder">
      <div className="hifz-builder-from">
        {test && (
          <div className="px-1">
            <NameField label={t("testName")} name={name} onChange={setName} />
          </div>
        )}
        <From
          record={record}
          scope={scope}
          picking={picking}
          words={words}
          onPicking={setPicking}
          onChange={(scope) => set({ scope })}
        />
      </div>
      <div className="hifz-builder-how">
        <Section title={t("howMuch")}>
          <div className="flex flex-col gap-2">
            {!exam && (
              <Segmented
                label={t("howMuch")}
                className="plan-tabs"
                value={until}
                choices={(["count", "minutes", "endless"] as const).map((value) => ({
                  value,
                  label: t(`until.${value}`),
                }))}
                onChange={(until) => set({ until })}
              />
            )}
            {long}
          </div>
        </Section>
        {(exam || kindsOf(draft).includes("continue")) && (
          <Section title={t("howLong")}>
            <Picks
              label={t("howLong")}
              choices={offered(lengths, test?.request.lines).map((value) => ({
                value,
                label: lengths.includes(value)
                  ? t(`length.${String(value) as "3"}`)
                  : t("lines", n(value)),
              }))}
              chosen={(lines) => lines === draft.lines}
              onPick={(lines) => set({ lines })}
            />
          </Section>
        )}
        {!exam && (
          <Section title={t("whichKinds")}>
            <div className="flex flex-col gap-2">
              <Picks
                label={t("whichKinds")}
                choices={(["continue", "mixed", "own"] as const).map((value) => ({
                  value,
                  label: value === "continue" ? t("kind.continue") : t(`kindsOf.${value}`),
                }))}
                chosen={(value) => value === asked}
                // The kinds to choose from begin with those there were.
                onPick={(value) =>
                  set({ asked: value, own: value === "own" && !own.length ? kindsOf(draft) : own })
                }
              />
              {asked === "own" && (
                <div className="hifz-field">
                  <Picks
                    label={t("kindsOf.own")}
                    choices={kinds.map((value) => ({ value, label: t(`kind.${value}`) }))}
                    chosen={(kind) => own.includes(kind)}
                    onPick={(one) =>
                      set({ own: kinds.filter((kind) => own.includes(kind) !== (kind === one)) })
                    }
                  />
                </div>
              )}
            </div>
          </Section>
        )}
        {exam && <ExamFields examiner={examiner} marking={marking} words={words} onChange={set} />}
      </div>
      <label className="hifz-row hifz-builder-trial cursor-pointer">
        <span className="min-w-0 flex-1">
          <span className="block font-medium">{t("trial")}</span>
          <span id={`${id}-trial`} className="block text-sm text-muted-foreground">
            {t("trialHint")}
          </span>
        </span>
        <ReaderSwitch checked={trial} onChange={setTrial} aria-describedby={`${id}-trial`} />
      </label>
      <div className="plan-foot">
        {test ? (
          <button
            type="button"
            className="primary-btn hifz-main flex-1"
            disabled={!ready || !name.trim()}
            onClick={() => save(name.trim(), test.id)}
          >
            <Check aria-hidden />
            {t("saveEdit")}
          </button>
        ) : (
          <>
            <button
              type="button"
              className="primary-btn hifz-main flex-1"
              disabled={!ready}
              onClick={go}
            >
              <Play className="fill-current" aria-hidden />
              {t("startTest")}
            </button>
            <button
              type="button"
              className="hifz-keep"
              aria-label={t("keepTest")}
              title={t("keepTest")}
              disabled={!ready}
              onClick={() => setNaming(true)}
            >
              <Bookmark aria-hidden />
            </button>
          </>
        )}
      </div>
      {naming && (
        <Keep
          proposed={words.about(parts.request)}
          words={words}
          keep={save}
          onClose={() => setNaming(false)}
        />
      )}
    </div>
  );
}
