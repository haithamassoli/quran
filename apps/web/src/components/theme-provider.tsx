"use client";

import { ThemeProvider as NextThemesProvider, useTheme } from "next-themes";
import { type ReactNode, useEffect } from "react";

const THEMES = ["light", "dark"] as const;
export const THEME_OPTIONS = ["system", ...THEMES] as const;
export type ThemeOption = (typeof THEME_OPTIONS)[number];

export function isThemeOption(value: unknown): value is ThemeOption {
  return THEME_OPTIONS.some((option) => option === value);
}

/**
 * The web once had a paper theme, "sepia", and a browser or an imported backup can still name it. The page shows it
 * in the light colours, the tokens' default; storing «فاتح» lets the pickers and the next backup say so too.
 */
function RemovedTheme() {
  const { theme, setTheme } = useTheme();
  useEffect(() => {
    if (theme !== undefined && !isThemeOption(theme)) setTheme("light");
  }, [theme, setTheme]);
  return null;
}

export function ThemeProvider({ children }: { children: ReactNode }) {
  return (
    <NextThemesProvider
      attribute="data-theme"
      themes={[...THEMES]}
      defaultTheme="system"
      enableSystem
      disableTransitionOnChange
    >
      <RemovedTheme />
      {children}
    </NextThemesProvider>
  );
}
