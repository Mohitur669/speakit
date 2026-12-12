/**
 * Manages application theme preference ('system' | 'light' | 'dark'),
 * persists user preference to localStorage, and syncs .dark and [data-theme].
 */
import { Injectable, signal, computed, effect } from '@angular/core';

export type ThemePreference = 'system' | 'light' | 'dark';

@Injectable({ providedIn: 'root' })
export class ThemeService {
  private mediaQuery =
    typeof window !== 'undefined' && window.matchMedia
      ? window.matchMedia('(prefers-color-scheme: dark)')
      : null;

  private systemPrefersDark = signal<boolean>(this.mediaQuery?.matches ?? false);

  themePreference = signal<ThemePreference>(this.readInitialPreference());

  isDarkMode = computed<boolean>(
    () =>
      this.themePreference() === 'dark' ||
      (this.themePreference() === 'system' && this.systemPrefersDark()),
  );

  constructor() {
    this.mediaQuery?.addEventListener('change', (e) => {
      this.systemPrefersDark.set(e.matches);
    });

    effect(() => {
      const pref = this.themePreference();
      const isDark = this.isDarkMode();
      const root = document.documentElement;

      root.classList.toggle('dark', isDark);
      root.setAttribute('data-theme', isDark ? 'dark' : 'light');

      if (pref === 'system') {
        localStorage.removeItem('theme');
      } else {
        localStorage.setItem('theme', pref);
      }
    });
  }

  setTheme(pref: ThemePreference): void {
    this.themePreference.set(pref);
  }

  toggleTheme(): void {
    this.themePreference.set(this.isDarkMode() ? 'light' : 'dark');
  }

  private readInitialPreference(): ThemePreference {
    const saved = typeof localStorage !== 'undefined' ? localStorage.getItem('theme') : null;
    if (saved === 'light' || saved === 'dark') {
      return saved;
    }
    return 'system';
  }
}