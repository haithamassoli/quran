"use client";

/**
 * The choice of theme in the site header (theme-menu.tsx), loaded once its button can be seen. The header is on every
 * page, but the reader hides it: its menu, with the library that places it, would be 30 KB of the reader's first load
 * for a button nobody sees there. The same button stands in for it meanwhile, and a press on it opens the menu as
 * soon as it has come, unless the reader has gone on to something else by then.
 */
import { buttonVariants } from "@aywabayan/ui/components/button-variants";
import { SunMoon } from "lucide-react";
import { useEffect, useRef, useState } from "react";
import { useFirstTranslations } from "@/i18n/use-first";
import type { ThemeMenu } from "./theme-menu";

export function ThemeSwitcher() {
  const t = useFirstTranslations("Header");
  const ref = useRef<HTMLButtonElement>(null);
  const [menu, setMenu] = useState<{
    Menu: typeof ThemeMenu;
    focused: boolean;
  }>();
  const [pressed, press] = useState(false);
  // A failed load leaves the button as it is, and its next press tries again.
  const load = useRef(() => {
    import("./theme-menu").then(
      (m) => setMenu({ Menu: m.ThemeMenu, focused: document.activeElement === ref.current }),
      () => press(false),
    );
  });
  useEffect(() => {
    const button = ref.current;
    if (!button) return;
    const observer = new IntersectionObserver((entries) => {
      if (!entries.some((entry) => entry.isIntersecting)) return;
      observer.disconnect();
      load.current();
    });
    observer.observe(button);
    return () => observer.disconnect();
  }, []);
  if (menu) return <menu.Menu focused={menu.focused} pressed={pressed} />;
  return (
    <button
      ref={ref}
      type="button"
      className={buttonVariants({ variant: "ghost", size: "icon-lg" })}
      aria-label={t("theme")}
      aria-haspopup="menu"
      onClick={() => {
        press(true);
        load.current();
      }}
      onBlur={() => press(false)}
      onKeyDown={(e) => e.key === "Escape" && press(false)}
    >
      <SunMoon aria-hidden="true" />
    </button>
  );
}
