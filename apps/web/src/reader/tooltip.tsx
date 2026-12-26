import { TooltipContent, TooltipTrigger, Tooltip as Whole } from "@ui-sdk/react/tooltip";
import type { ComponentProps, ReactElement } from "react";

/**
 * The tooltip of a control ([Tip] of chrome-tip.tsx), @ui-sdk's. It names the button for screen readers too
 * (`type="label"`), in place of its `aria-label`, so they do not hear the name twice; with [describes] it is the
 * description of a button named by what it shows.
 */
export function Tooltip({
  label,
  describes,
  side,
  hushed,
  children,
}: {
  label: string;
  describes?: boolean;
  side: ComponentProps<typeof TooltipContent>["side"];
  hushed: (reason: string) => boolean;
  children: ReactElement;
}) {
  return (
    <Whole
      type={describes ? "description" : "label"}
      onOpenChange={(open, details) => {
        if (open && hushed(details.reason)) details.cancel();
      }}
    >
      <TooltipTrigger render={children} />
      <TooltipContent side={side} sideOffset={6} className="chrome-tooltip">
        {label}
      </TooltipContent>
    </Whole>
  );
}
