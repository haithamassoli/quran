import { Check } from "lucide-react";
import { type ReactNode, useLayoutEffect, useRef } from "react";
import { AppMenuContent, AppMenuItem, Menu, MenuTrigger } from "@/components/menu";
import { useFirstTranslations } from "@/i18n/use-first";
import { Tip } from "./chrome-tip";
import { ModeIcon } from "./mode-icon";
import { type Mode, modeList, modes } from "./modes";

/**
 * The menu of the six modes, the chosen one ticked and filled, on the button that shows the mode (chrome.tsx
 * `ModeButton`): under the title of the top bar, or beside a rail (native `ModeRailButton`).
 *
 * [asked]: the button stood alone until a tap asked for this menu (chrome-parts.ts), which it opens with.
 */
export function ModeMenu({
  mode,
  rail,
  label,
  className,
  asked,
  onChoose,
  onMenu,
  children,
}: {
  mode: Mode;
  rail?: boolean;
  label: string;
  className: string;
  asked: boolean;
  onChoose: (mode: Mode) => void;
  onMenu: (open: boolean) => void;
  /** What the button shows. */
  children: ReactNode;
}) {
  const t = useFirstTranslations("Reader");
  const trigger = useRef<HTMLButtonElement>(null);
  // The button that was tapped has gone. This one is pressed for it, which opens the menu as every later tap does, the
  // first mode in focus and the focus back here when it closes. Not if the bars have hidden since.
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
        className="w-64 rounded-3xl p-2"
      >
        {modeList.map((value) => {
          const { summary } = modes[value];
          const chosen = mode === value;
          return (
            <AppMenuItem
              key={value}
              data-chosen={chosen ? "" : undefined}
              className="mode-item py-1"
              onSelect={() => onChoose(value)}
            >
              <ModeIcon mode={value} className="size-5" />
              <span className="flex-1">
                {t(value)}
                {summary && <small className="block text-muted-foreground">{t(summary)}</small>}
              </span>
              {chosen && <Check aria-hidden="true" className="size-5" />}
            </AppMenuItem>
          );
        })}
      </AppMenuContent>
    </Menu>
  );
}
