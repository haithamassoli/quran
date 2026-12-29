import { Check, type LucideIcon } from "lucide-react";
import { Fragment, type ReactNode, useLayoutEffect, useRef } from "react";
import { AppMenuContent, AppMenuItem, Menu, MenuTrigger } from "@/components/menu";
import { useFirstTranslations } from "@/i18n/use-first";
import { Tip } from "./chrome-tip";
import { ModeIcon } from "./mode-icon";
import { isSession, type Mode, modeList, modes } from "./modes";
import { type PageSize, pageSizes } from "./page-size";

interface MenuProps {
  label: string;
  className: string;
  /** The button stands in a rail, which its menu opens beside, rather than in the top bar. */
  rail?: boolean;
  /** The button stood alone until a tap asked for this menu (chrome-parts.ts), which it opens with. */
  asked: boolean;
  onMenu: (open: boolean) => void;
  /** What the button shows. */
  children: ReactNode;
}

/** A button of the bars and the menu it opens, with a line between its [groups]. */
function ChromeMenu({
  label,
  className,
  rail,
  asked,
  onMenu,
  groups,
  width,
  children,
}: MenuProps & { groups: ReactNode[]; width: string }) {
  const trigger = useRef<HTMLButtonElement>(null);
  // The button that was tapped has gone. This one is pressed for it, which opens the menu as every later tap does, the
  // first choice in focus and the focus back here when it closes. Not if the bars have hidden since.
  const press = useRef(asked);
  useLayoutEffect(() => {
    if (!press.current) return;
    press.current = false;
    const button = trigger.current;
    if (button && !button.closest("[inert]")) button.click();
  }, []);
  return (
    <Menu onOpenChange={(open) => onMenu(open)}>
      <Tip label={label}>
        <MenuTrigger ref={trigger} aria-label={label} className={className}>
          {children}
        </MenuTrigger>
      </Tip>
      <AppMenuContent
        side={rail ? "inline-end" : "bottom"}
        align={rail ? "end" : "start"}
        sideOffset={rail ? 12 : undefined}
        className={`${width} max-w-[calc(100vw-1rem)] rounded-3xl p-2`}
      >
        {groups.map((group, i) => (
          // biome-ignore lint/suspicious/noArrayIndexKey: the groups of a menu never move.
          <Fragment key={i}>
            {i > 0 && <hr className="mx-3 my-1.5 border-border" />}
            {group}
          </Fragment>
        ))}
      </AppMenuContent>
    </Menu>
  );
}

function Choice({
  icon,
  name,
  summary,
  chosen,
  onChoose,
}: {
  icon: ReactNode;
  name: string;
  summary?: string;
  chosen: boolean;
  onChoose: () => void;
}) {
  return (
    <AppMenuItem
      data-chosen={chosen ? "" : undefined}
      className="mode-item py-1"
      onSelect={onChoose}
    >
      {icon}
      <span className="flex-1">
        {name}
        {summary && <small className="block text-muted-foreground">{summary}</small>}
      </span>
      {chosen && <Check aria-hidden="true" className="size-5" />}
    </AppMenuItem>
  );
}

/**
 * The menu of the six modes, the chosen one ticked and filled, on the button that shows the mode (chrome.tsx
 * `ModeButton`): under the title of the top bar, or beside a rail (native `ModeRailButton`). It says how the page
 * looks, the four views over the two sessions; what the reader does is in «الأدوات».
 */
export function ModeMenu({
  mode,
  onChoose,
  ...menu
}: MenuProps & { mode: Mode; onChoose: (mode: Mode) => void }) {
  const t = useFirstTranslations("Reader");
  const choice = (value: Mode) => {
    const { summary } = modes[value];
    return (
      <Choice
        key={value}
        icon={<ModeIcon mode={value} className="size-5" />}
        name={t(value)}
        summary={summary && t(summary)}
        chosen={mode === value}
        onChoose={() => onChoose(value)}
      />
    );
  };
  return (
    <ChromeMenu
      {...menu}
      width="w-64"
      groups={[
        modeList.filter((value) => !isSession(value)).map(choice),
        modeList.filter(isSession).map(choice),
      ]}
    />
  );
}

/** «حجم الصفحة» of a rail: the sizes that make a difference in this window (page-size.tsx). */
export function SizeMenu({
  size,
  sizes,
  onChoose,
  ...menu
}: MenuProps & { size: PageSize; sizes: PageSize[]; onChoose: (size: PageSize) => void }) {
  const t = useFirstTranslations("Reader");
  return (
    <ChromeMenu
      {...menu}
      rail
      width="w-60"
      groups={[
        sizes.map((value) => {
          const Icon: LucideIcon = pageSizes[value].icon;
          return (
            <Choice
              key={value}
              icon={<Icon aria-hidden="true" className="size-5" />}
              name={t(pageSizes[value].name)}
              chosen={size === value}
              onChoose={() => onChoose(value)}
            />
          );
        }),
      ]}
    />
  );
}
