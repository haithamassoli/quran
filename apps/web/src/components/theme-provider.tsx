"use client";

import { ThemeProvider as NextThemesProvider } from "next-themes";
import type { ReactNode } from "react";

const THEMES = ["light", "dark", "sepia"] as const;
export const THEME_OPTIONS = ["system", ...THEMES] as const;
export type ThemeOption = (typeof THEME_OPTIONS)[number];

export function isThemeOption(value: unknown): value is ThemeOption {
  return THEME_OPTIONS.some((option) => option === value);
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
      {children}
    </NextThemesProvider>
  );
}
