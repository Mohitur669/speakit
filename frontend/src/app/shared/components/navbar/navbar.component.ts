/**
 * Global navigation bar component with logo, nav links,
 * theme toggle, and authenticated user menu with logout.
 */
import {
  Component,
  inject,
  signal,
  effect,
  Input,
  HostListener,
  ViewChild,
  ElementRef,
  OnDestroy,
} from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink, RouterLinkActive, Router, NavigationEnd } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';
import { ThemeService } from '../../../core/services/theme.service';
import { TtsService, UsageAnalyticsDto } from '../../../core/services/tts.service';
import { formatPlanName } from '../../utils/plan.utils';
import { filter } from 'rxjs/operators';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';

@Component({
  selector: 'app-navbar',
  standalone: true,
  imports: [CommonModule, RouterLink, RouterLinkActive],
  template: `
    <header
      class="sticky top-0 z-50 w-full bg-[var(--m-bg)] border-b border-[var(--m-border)] transition-colors"
    >
      <div
        class="w-full mx-auto"
        [class]="
          isStudioContext()
            ? 'px-4 sm:px-8 h-16'
            : 'max-w-[1440px] px-4 sm:px-8 lg:px-[72px] h-[68px]'
        "
      >
        <div class="flex items-center justify-between h-full gap-4">
          <!-- Left Cluster: Brand + Links (left-aligned per .pen) -->
          <div
            class="flex items-center min-w-0 h-full"
            [class]="isStudioContext() ? 'gap-6 lg:gap-8' : 'gap-6 lg:gap-10'"
          >
            <!-- Hamburger Button (Mobile Only) -->
            <button
              #hamburgerButton
              type="button"
              (click)="toggleMobileMenu($event)"
              class="md:hidden flex flex-col justify-center items-center w-10 h-10 rounded-[6px] border transition-colors shrink-0 focus-visible:outline-2 focus-visible:outline-[var(--m-cobalt-text)] select-none"
              [ngClass]="
                showMobileMenu()
                  ? 'bg-[var(--m-tint-cobalt)] border-[var(--m-border-cobalt)]'
                  : 'bg-[var(--m-card)] border-[var(--m-border)] hover:bg-[var(--m-control)]'
              "
              [attr.aria-expanded]="showMobileMenu()"
              aria-controls="mobile-menu-panel"
              [attr.aria-label]="showMobileMenu() ? 'Close menu' : 'Open menu'"
            >
              <div class="w-5 h-4 flex flex-col justify-between relative overflow-hidden">
                <span
                  class="w-full h-0.5 rounded-full transition-smooth origin-center"
                  [ngClass]="
                    showMobileMenu()
                      ? 'rotate-45 translate-y-[7px] bg-[var(--m-cobalt-text)]'
                      : 'bg-[var(--m-ink)]'
                  "
                ></span>
                <span
                  class="w-full h-0.5 rounded-full transition-smooth origin-center"
                  [ngClass]="
                    showMobileMenu()
                      ? 'translate-x-8 opacity-0 bg-[var(--m-cobalt-text)]'
                      : 'bg-[var(--m-ink)]'
                  "
                ></span>
                <span
                  class="w-full h-0.5 rounded-full transition-smooth origin-center"
                  [ngClass]="
                    showMobileMenu()
                      ? '-rotate-45 -translate-y-[7px] bg-[var(--m-cobalt-text)]'
                      : 'bg-[var(--m-ink)]'
                  "
                ></span>
              </div>
            </button>

            <a routerLink="/" class="flex items-center gap-[10px] shrink-0">
              <div
                class="w-8 h-8 rounded-[6px] bg-[var(--m-logo-bg)] border border-[var(--m-logo-border)] flex items-center justify-center gap-[2px] transition-colors"
                aria-hidden="true"
              >
                <span class="w-[2px] h-2 bg-white rounded-[1px]"></span>
                <span class="w-[2px] h-4 bg-[#60A5FA] rounded-[1px]"></span>
                <span class="w-[2px] h-3 bg-white rounded-[1px]"></span>
                <span class="w-[2px] h-[18px] bg-white rounded-[1px]"></span>
                <span class="w-[2px] h-[9px] bg-white rounded-[1px]"></span>
              </div>
              <span
                class="font-display text-[18px] font-bold text-[var(--m-ink)] tracking-[-0.36px] whitespace-nowrap"
                >SpeakIT</span
              >
            </a>

            <!-- Desktop Nav Links -->
            @if (isStudioContext()) {
              <nav class="hidden md:flex items-center gap-6 h-full" aria-label="Studio navigation">
                <a
                  routerLink="/tts"
                  routerLinkActive="!text-[var(--m-ink)] !font-semibold !border-[var(--m-border-cobalt)]"
                  class="inline-flex items-center h-full text-sm font-medium text-[var(--m-muted)] hover:text-[var(--m-ink)] border-b-2 border-transparent transition-colors whitespace-nowrap"
                >
                  Text to Speech
                </a>
                <a
                  routerLink="/stt"
                  routerLinkActive="!text-[var(--m-ink)] !font-semibold !border-[var(--m-border-cobalt)]"
                  class="inline-flex items-center h-full text-sm font-medium text-[var(--m-muted)] hover:text-[var(--m-ink)] border-b-2 border-transparent transition-colors whitespace-nowrap"
                >
                  Speech to Text
                </a>
                <a
                  routerLink="/audio-tools"
                  routerLinkActive="!text-[var(--m-ink)] !font-semibold !border-[var(--m-border-cobalt)]"
                  class="inline-flex items-center h-full text-sm font-medium text-[var(--m-muted)] hover:text-[var(--m-ink)] border-b-2 border-transparent transition-colors whitespace-nowrap"
                >
                  Audio Tools
                </a>
              </nav>
            } @else {
              <nav class="hidden md:flex items-center gap-7" aria-label="Main navigation">
                @for (link of navLinks; track link) {
                  <a
                    [routerLink]="link.path"
                    [fragment]="link.fragment"
                    routerLinkActive="!text-[var(--m-ink)] !font-semibold"
                    [routerLinkActiveOptions]="{ exact: link.path === '/' && !link.fragment, fragment: 'exact' }"
                    class="text-sm font-medium text-[var(--m-muted)] hover:text-[var(--m-ink)] transition-colors duration-150 whitespace-nowrap"
                  >
                    {{ link.label }}
                  </a>
                }
              </nav>
            }
          </div>

          <!-- Right Actions -->
          <div class="flex items-center gap-3 shrink-0">
            <!-- Quick Theme Switch (matches desktop accessibility without breaking .pen alignment) -->
            <button
              type="button"
              (click)="themeService.toggleTheme()"
              class="hidden sm:inline-flex items-center justify-center w-9 h-9 text-[var(--m-muted)] hover:text-[var(--m-ink)] transition-colors duration-150 cursor-pointer"
              [attr.aria-label]="themeService.isDarkMode() ? 'Switch to light theme' : 'Switch to dark theme'"
              [title]="themeService.isDarkMode() ? 'Light mode' : 'Dark mode'"
            >
              @if (themeService.isDarkMode()) {
                <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path
                    stroke-linecap="round"
                    stroke-linejoin="round"
                    stroke-width="2"
                    d="M12 3v1m0 16v1m9-9h-1M4 12H3m15.364 6.364l-.707-.707M6.343 6.343l-.707-.707m12.728 0l-.707.707M6.343 17.657l-.707.707M16 12a4 4 0 11-8 0 4 4 0 018 0z"
                  ></path>
                </svg>
              }
              @if (!themeService.isDarkMode()) {
                <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path
                    stroke-linecap="round"
                    stroke-linejoin="round"
                    stroke-width="2"
                    d="M20.354 15.354A9 9 0 018.646 3.646 9.003 9.003 0 0012 21a9.003 9.003 0 008.354-5.646z"
                  ></path>
                </svg>
              }
            </button>

            <!-- User Menu -->
            @if (authService.currentUser(); as user) {
              <div class="flex items-center relative" #userMenuContainer>
                <!-- .pen 36x36 Circular Initials Avatar Trigger -->
                <button
                  type="button"
                  (click)="toggleUserMenu($event)"
                  [attr.aria-expanded]="showUserMenu()"
                  aria-haspopup="menu"
                  aria-label="Account menu"
                  class="w-9 h-9 rounded-full bg-[var(--m-dark-surface)] text-white flex items-center justify-center border border-[var(--m-border)] hover:border-[var(--m-border-cobalt)] transition-colors cursor-pointer select-none overflow-hidden"
                >
                  @if (!avatarLoadError() && avatarUrl(); as url) {
                    <img [src]="url" alt="Account avatar" referrerpolicy="no-referrer" (error)="avatarLoadError.set(true)" class="w-full h-full object-cover" />
                  } @else {
                    <span class="text-[13px] font-semibold tracking-tight">{{
                      getInitials(user)
                    }}</span>
                  }
                </button>

                <!-- Popover Menu matching Nz05K.png -->
                @if (showUserMenu()) {
                  <div
                    role="menu"
                    class="absolute top-[calc(100%+8px)] right-0 w-[260px] bg-[var(--m-card)] border border-[var(--m-border)] rounded-[8px] shadow-[var(--shadow-elevated)] z-[100] p-3 flex flex-col gap-2 motion-safe:animate-fade-in origin-top-right"
                  >
                    <!-- Profile Header + Monthly Usage Bar (Figma 28:382 / 45:1354) -->
                    <div class="flex flex-col gap-3 px-1 pt-1 pb-3 border-b border-[var(--m-border)]">
                      <div class="flex items-center justify-between gap-2">
                        <div class="flex items-center gap-2.5 min-w-0">
                          <span class="w-8 h-8 rounded-full bg-[var(--m-dark-surface)] text-white flex items-center justify-center shrink-0 text-xs font-semibold overflow-hidden">
                            @if (!avatarLoadError() && avatarUrl(); as url) {
                              <img [src]="url" alt="Account avatar" referrerpolicy="no-referrer" (error)="avatarLoadError.set(true)" class="w-full h-full object-cover" />
                            } @else {
                              {{ getInitials(user) }}
                            }
                          </span>
                          <div class="flex flex-col min-w-0">
                            <span class="text-[13px] font-semibold text-[var(--m-ink)] truncate">{{ user }}</span>
                            <span class="text-xs text-[var(--m-muted)]">
                              {{ formatPlanName(authService.currentPlanType()) }} Plan
                            </span>
                          </div>
                        </div>
                        @if (authService.currentPlanType() !== 'ENTERPRISE') {
                          <a
                            [routerLink]="getNextPlan() === 'ENTERPRISE' ? '/contact' : '/settings/plan'"
                            class="text-xs font-semibold text-[var(--m-cobalt-text)] hover:underline shrink-0"
                          >
                            Upgrade
                          </a>
                        }
                      </div>

                      @if (usageAnalytics(); as ua) {
                        <div class="flex flex-col gap-1.5">
                          <div class="text-[12px] font-semibold text-[var(--m-ink)] tabular-nums">
                            Usage: {{ ua.charactersUsed | number }} / {{ ua.monthlyLimit | number }} chars
                          </div>
                          <div class="w-full h-[5px] rounded-full bg-[var(--m-control)] overflow-hidden">
                            <div
                              class="h-full rounded-full bg-[var(--m-cobalt)] transition-[width] duration-300"
                              [style.width.%]="Math.min(100, Math.max(0, ua.usagePercentage || 0))"
                            ></div>
                          </div>
                        </div>
                      }
                    </div>

                    <!-- Theme Segmented Switcher -->
                    <div class="px-1 pt-0.5 pb-2.5 border-b border-[var(--m-border)] flex flex-col gap-1.5">
                      <span class="text-[11px] font-semibold text-[var(--m-muted)]">Theme</span>
                      <div
                        class="grid grid-cols-3 gap-0.5 p-0.5 rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)]"
                        role="group"
                        aria-label="Theme mode"
                      >
                        <button
                          type="button"
                          (click)="themeService.setTheme('system')"
                          class="flex items-center justify-center gap-1.5 py-1 text-[11px] rounded-[4px] transition-colors"
                          [ngClass]="
                            themeService.themePreference() === 'system'
                              ? 'bg-[var(--m-card)] text-[var(--m-ink)] font-semibold'
                              : 'text-[var(--m-muted)] hover:text-[var(--m-ink)] font-medium'
                          "
                        >
                          <svg class="w-3 h-3 shrink-0" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                            <rect x="2" y="3" width="20" height="14" rx="2" stroke-width="2"></rect>
                            <path d="M8 21h8M12 17v4" stroke-width="2" stroke-linecap="round"></path>
                          </svg>
                          System
                        </button>
                        <button
                          type="button"
                          (click)="themeService.setTheme('light')"
                          class="flex items-center justify-center gap-1.5 py-1 text-[11px] rounded-[4px] transition-colors"
                          [ngClass]="
                            themeService.themePreference() === 'light'
                              ? 'bg-[var(--m-card)] text-[var(--m-ink)] font-semibold'
                              : 'text-[var(--m-muted)] hover:text-[var(--m-ink)] font-medium'
                          "
                        >
                          <svg class="w-3 h-3 shrink-0" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                            <circle cx="12" cy="12" r="4" stroke-width="2"></circle>
                            <path d="M12 2v2m0 16v2M4.93 4.93l1.41 1.41m11.32 11.32l1.41 1.41M2 12h2m16 0h2M6.34 17.66l-1.41 1.41M19.07 4.93l-1.41 1.41" stroke-width="2" stroke-linecap="round"></path>
                          </svg>
                          Light
                        </button>
                        <button
                          type="button"
                          (click)="themeService.setTheme('dark')"
                          class="flex items-center justify-center gap-1.5 py-1 text-[11px] rounded-[4px] transition-colors"
                          [ngClass]="
                            themeService.themePreference() === 'dark'
                              ? 'bg-[var(--m-card)] text-[var(--m-ink)] font-semibold'
                              : 'text-[var(--m-muted)] hover:text-[var(--m-ink)] font-medium'
                          "
                        >
                          <svg class="w-3 h-3 shrink-0" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                            <path d="M21 12.79A9 9 0 1111.21 3 7 7 0 0021 12.79z" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"></path>
                          </svg>
                          Dark
                        </button>
                      </div>
                    </div>

                    <!-- Navigation Links -->
                    <div class="flex flex-col gap-0.5">
                      <a
                        routerLink="/settings/history"
                        routerLinkActive="bg-[var(--m-control)] !text-[var(--m-cobalt-text)] !font-semibold"
                        role="menuitem"
                        class="px-2.5 py-2 rounded-[5px] text-[13px] text-[var(--m-ink)] hover:bg-[var(--m-control)] transition-colors"
                      >
                        Activity History
                      </a>
                      <a
                        routerLink="/settings/plan"
                        routerLinkActive="bg-[var(--m-control)] !text-[var(--m-cobalt-text)] !font-semibold"
                        role="menuitem"
                        class="px-2.5 py-2 rounded-[5px] text-[13px] text-[var(--m-ink)] hover:bg-[var(--m-control)] transition-colors"
                      >
                        Billing &amp; Plans
                      </a>
                      <a
                        routerLink="/settings/payments"
                        routerLinkActive="bg-[var(--m-control)] !text-[var(--m-cobalt-text)] !font-semibold"
                        role="menuitem"
                        class="px-2.5 py-2 rounded-[5px] text-[13px] text-[var(--m-ink)] hover:bg-[var(--m-control)] transition-colors"
                      >
                        Payment History
                      </a>
                      <a
                        routerLink="/settings/profile"
                        routerLinkActive="bg-[var(--m-control)] !text-[var(--m-cobalt-text)] !font-semibold"
                        role="menuitem"
                        class="px-2.5 py-2 rounded-[5px] text-[13px] text-[var(--m-ink)] hover:bg-[var(--m-control)] transition-colors"
                      >
                        Profile Settings
                      </a>
                      <a
                        routerLink="/settings/profile/password"
                        routerLinkActive="bg-[var(--m-control)] !text-[var(--m-cobalt-text)] !font-semibold"
                        role="menuitem"
                        class="px-2.5 py-2 rounded-[5px] text-[13px] text-[var(--m-ink)] hover:bg-[var(--m-control)] transition-colors"
                      >
                        Change Password
                      </a>
                    </div>

                    <!-- Logout Row -->
                    <div class="pt-2 px-1 border-t border-[var(--m-border)]">
                      <button
                        type="button"
                        role="menuitem"
                        (click)="logout()"
                        class="w-full text-left px-1.5 py-1 text-[13px] font-semibold text-[var(--m-danger-text)] hover:underline"
                      >
                        Log out
                      </button>
                    </div>
                  </div>
                }
              </div>
            } @else {
              <div class="flex items-center gap-4">
                <a
                  routerLink="/login"
                  routerLinkActive="!text-[var(--m-ink)] !font-semibold"
                  class="text-sm font-medium text-[var(--m-muted)] hover:text-[var(--m-ink)] transition-colors whitespace-nowrap"
                >
                  Sign in
                </a>
                <a
                  routerLink="/signup"
                  class="inline-flex items-center justify-center h-[38px] px-4 text-sm font-semibold text-white bg-[var(--m-cobalt)] hover:bg-[var(--m-cobalt-hover)] rounded-[6px] transition-colors whitespace-nowrap"
                >
                  Start Free Trial
                </a>
              </div>
            }
          </div>
        </div>
      </div>

      <!-- Mobile Menu Dropdown Card -->
      @if (showMobileMenu()) {
        <div
          #mobileMenuPanel
          id="mobile-menu-panel"
          class="absolute top-[calc(100%+8px)] left-4 right-4 bg-[var(--m-card)] border border-[var(--m-border)] rounded-[8px] shadow-[var(--shadow-elevated)] p-2.5 z-50 md:hidden motion-safe:animate-mobile-menu"
        >
          <nav class="flex flex-col gap-0.5">
            @for (link of navLinks; track link; let i = $index) {
              <a
                [routerLink]="link.path"
                [fragment]="link.fragment"
                class="flex items-center gap-3.5 px-4 py-3 min-h-[44px] rounded-[6px] text-base font-medium text-[var(--m-muted)] hover:bg-[var(--m-control)] hover:text-[var(--m-ink)] transition-colors"
              >
                @switch (link.label) {
                  @case ('Home') {
                    <svg
                      class="w-5 h-5 text-[var(--m-muted)] shrink-0"
                      width="20"
                      height="20"
                      fill="none"
                      stroke="currentColor"
                      viewBox="0 0 24 24"
                    >
                      <path
                        stroke-linecap="round"
                        stroke-linejoin="round"
                        stroke-width="2"
                        d="M3 12l2-2m0 0l7-7 7 7M5 10v10a1 1 0 001 1h3m10-11l2 2m-2-2v10a1 1 0 01-1 1h-3m-6 0a1 1 0 001-1v-4a1 1 0 011-1h2a1 1 0 011 1v4a1 1 0 001 1m-6 0h6"
                      ></path>
                    </svg>
                  }
                  @case ('Studio') {
                    <svg
                      class="w-5 h-5 text-[var(--m-muted)] shrink-0"
                      width="20"
                      height="20"
                      fill="none"
                      stroke="currentColor"
                      viewBox="0 0 24 24"
                    >
                      <path
                        stroke-linecap="round"
                        stroke-linejoin="round"
                        stroke-width="2"
                        d="M19 11a7 7 0 01-7 7m0 0a7 7 0 01-7-7m7 7v4m0 0H8m4 0h4m-4-8a3 3 0 01-3-3V5a3 3 0 116 0v6a3 3 0 01-3 3z"
                      ></path>
                    </svg>
                  }
                  @case ('Pricing') {
                    <svg
                      class="w-5 h-5 text-[var(--m-muted)] shrink-0"
                      width="20"
                      height="20"
                      fill="none"
                      stroke="currentColor"
                      viewBox="0 0 24 24"
                    >
                      <path
                        stroke-linecap="round"
                        stroke-linejoin="round"
                        stroke-width="2"
                        d="M12 8c-1.657 0-3 .895-3 2s1.343 2 3 2 3 .895 3 2-1.343 2-3 2m0-8c1.11 0 2.08.402 2.599 1M12 8V7m0 1v8m0 0v1m0-1c-1.11 0-2.08-.402-2.599-1M21 12a9 9 0 11-18 0 9 9 0 0118 0z"
                      ></path>
                    </svg>
                  }
                  @case ('Compare') {
                    <svg
                      class="w-5 h-5 text-[var(--m-muted)] shrink-0"
                      width="20"
                      height="20"
                      fill="none"
                      stroke="currentColor"
                      viewBox="0 0 24 24"
                    >
                      <path
                        stroke-linecap="round"
                        stroke-linejoin="round"
                        stroke-width="2"
                        d="M9 19v-6a2 2 0 00-2-2H5a2 2 0 00-2 2v6a2 2 0 002 2h2a2 2 0 002-2zm0 0V9a2 2 0 012-2h2a2 2 0 012 2v10m-6 0a2 2 0 002 2h2a2 2 0 002-2m0 0V5a2 2 0 012-2h2a2 2 0 012 2v14a2 2 0 002 2h2a2 2 0 002-2z"
                      ></path>
                    </svg>
                  }
                  @default {
                    <svg
                      class="w-5 h-5 text-[var(--m-muted)] shrink-0"
                      width="20"
                      height="20"
                      fill="none"
                      stroke="currentColor"
                      viewBox="0 0 24 24"
                    >
                      <path
                        stroke-linecap="round"
                        stroke-linejoin="round"
                        stroke-width="2"
                        d="M3 8l7.89 5.26a2 2 0 002.22 0L21 8M5 19h14a2 2 0 002-2V7a2 2 0 00-2-2H5a2 2 0 00-2 2v10a2 2 0 002 2z"
                      ></path>
                    </svg>
                  }
                }
                {{ link.label }}
              </a>
            }
            <!-- Theme Toggle inside Mobile Menu (Mobile Only) -->
            <div
              class="sm:hidden border-t border-[var(--m-border)] mt-1.5 pt-1.5"
            >
              <button
                type="button"
                (click)="themeService.toggleTheme(); showMobileMenu.set(false)"
                class="w-full flex items-center gap-3.5 px-4 py-3 min-h-[44px] rounded-[6px] text-base font-medium text-[var(--m-ink)] hover:bg-[var(--m-control)] transition-colors text-left"
              >
                @if (themeService.isDarkMode()) {
                  <svg
                    class="w-5 h-5 text-[var(--m-muted)] shrink-0"
                    width="20"
                    height="20"
                    fill="none"
                    stroke="currentColor"
                    viewBox="0 0 24 24"
                  >
                    <path
                      stroke-linecap="round"
                      stroke-linejoin="round"
                      stroke-width="2"
                      d="M12 3v1m0 16v1m9-9h-1M4 12H3m15.364 6.364l-.707-.707M6.343 6.343l-.707-.707m12.728 0l-.707.707M6.343 17.657l-.707.707M16 12a4 4 0 11-8 0 4 4 0 018 0z"
                    ></path>
                  </svg>
                }
                @if (!themeService.isDarkMode()) {
                  <svg
                    class="w-5 h-5 text-[var(--m-muted)] shrink-0"
                    width="20"
                    height="20"
                    fill="none"
                    stroke="currentColor"
                    viewBox="0 0 24 24"
                  >
                    <path
                      stroke-linecap="round"
                      stroke-linejoin="round"
                      stroke-width="2"
                      d="M20.354 15.354A9 9 0 018.646 3.646 9.003 9.003 0 0012 21a9.003 9.003 0 008.354-5.646z"
                    ></path>
                  </svg>
                }
                <span>{{
                  themeService.isDarkMode() ? 'Switch to Light Mode' : 'Switch to Dark Mode'
                }}</span>
              </button>
            </div>
          </nav>
        </div>
      }
    </header>
  `,
  styles: [
    `
      @keyframes slideDown {
        from {
          opacity: 0;
          transform: translateY(-10px);
        }
        to {
          opacity: 1;
          transform: translateY(0);
        }
      }
      .animate-mobile-menu {
        animation: slideDown 0.2s cubic-bezier(0.16, 1, 0.3, 1) forwards;
      }
      /* Enforce SVG icon sizes in mobile menu */
      #mobile-menu-panel svg {
        width: 1.25rem !important;
        height: 1.25rem !important;
        flex-shrink: 0 !important;
      }
      @media (prefers-reduced-motion: reduce) {
        .animate-mobile-menu {
          animation: none;
        }
      }
    `,
  ],
})
export class NavbarComponent implements OnDestroy {
  @Input() mode: 'auto' | 'public' | 'studio' = 'auto';

  authService = inject(AuthService);
  themeService = inject(ThemeService);
  private router = inject(Router);
  private elementRef = inject(ElementRef<HTMLElement>);

  showUserMenu = signal(false);
  showMobileMenu = signal(false);

  isStudioContext(): boolean {
    if (this.mode === 'studio') return true;
    if (this.mode === 'public') return false;
    const url = this.router.url || '';
    return (
      Boolean(this.authService.currentUser()) &&
      (url.startsWith('/tts') || url.startsWith('/stt') || url.startsWith('/audio-tools') || url.startsWith('/settings'))
    );
  }

  getInitials(name: string): string {
    const cleaned = (name || '').trim();
    if (!cleaned) return 'U';
    const parts = cleaned.split(/\s+/);
    if (parts.length >= 2) {
      return (parts[0][0] + parts[1][0]).toUpperCase();
    }
    return cleaned.slice(0, 2).toUpperCase();
  }

  @ViewChild('hamburgerButton', { read: ElementRef })
  hamburgerButton!: ElementRef<HTMLButtonElement>;
  @ViewChild('userMenuContainer', { read: ElementRef })
  userMenuContainer?: ElementRef<HTMLElement>;
  @ViewChild('mobileMenuPanel', { read: ElementRef })
  mobileMenuPanel?: ElementRef<HTMLElement>;

  navLinks = [
    { label: 'Home', path: '/' },
    { label: 'Studio', path: '/tts' },
    { label: 'Pricing', path: '/', fragment: 'pricing' },
    { label: 'Compare', path: '/', fragment: 'compare' },
    { label: 'Contact Us', path: '/contact' },
  ];

  constructor() {
    // Close menus on route change
    this.router.events
      .pipe(
        filter((event) => event instanceof NavigationEnd),
        takeUntilDestroyed(),
      )
      .subscribe(() => {
        this.showMobileMenu.set(false);
        this.showUserMenu.set(false);
      });

    effect(() => {
      this.avatarUrl();
      this.avatarLoadError.set(false);
    });

    if (
      typeof this.authService.isLoggedIn === 'function' &&
      this.authService.isLoggedIn() &&
      !this.avatarUrl() &&
      typeof this.authService.refreshStatus === 'function'
    ) {
      this.authService.refreshStatus().subscribe({
        next: () => this.avatarLoadError.set(false),
        error: () => {},
      });
    }
  }

  ngOnDestroy(): void {
    document.body.style.overflow = '';
  }

  @HostListener('document:click', ['$event'])
  closeMenus(event: MouseEvent): void {
    const target = event.target as HTMLElement | null;
    if (!target) {
      this.showUserMenu.set(false);
      this.showMobileMenu.set(false);
      return;
    }

    if (target.closest('a[href]')) {
      this.showUserMenu.set(false);
      this.showMobileMenu.set(false);
      return;
    }

    if (
      this.showUserMenu() &&
      this.userMenuContainer &&
      !this.userMenuContainer.nativeElement.contains(target)
    ) {
      this.showUserMenu.set(false);
    }

    if (
      this.showMobileMenu() &&
      this.mobileMenuPanel &&
      !this.mobileMenuPanel.nativeElement.contains(target) &&
      !this.hamburgerButton?.nativeElement.contains(target)
    ) {
      this.showMobileMenu.set(false);
    }
  }

  @HostListener('document:keydown', ['$event'])
  handleKeyDown(event: KeyboardEvent): void {
    if (!this.showMobileMenu()) return;

    if (event.key === 'Escape') {
      this.showMobileMenu.set(false);
      setTimeout(() => {
        this.hamburgerButton?.nativeElement?.focus();
      }, 0);
      return;
    }

    if (event.key === 'Tab') {
      const panel = document.getElementById('mobile-menu-panel');
      if (!panel) return;

      const focusableSelectors =
        'a[href], button, input, textarea, select, [tabindex]:not([tabindex="-1"])';
      const focusables = Array.from(panel.querySelectorAll(focusableSelectors)) as HTMLElement[];

      if (focusables.length === 0) return;

      const firstEl = focusables[0];
      const lastEl = focusables[focusables.length - 1];
      const activeEl = document.activeElement as HTMLElement;

      if (!event.shiftKey) {
        if (activeEl === lastEl || !focusables.includes(activeEl)) {
          firstEl.focus();
          event.preventDefault();
        }
      } else {
        if (activeEl === firstEl || !focusables.includes(activeEl)) {
          lastEl.focus();
          event.preventDefault();
        }
      }
    }
  }

  private ttsService = inject(TtsService);
  usageAnalytics = signal<UsageAnalyticsDto | null>(null);
  protected readonly Math = Math;
  protected readonly formatPlanName = formatPlanName;
  avatarLoadError = signal(false);

  avatarUrl(): string | null {
    const fn = (this.authService as { currentUserAvatarUrl?: () => string | null }).currentUserAvatarUrl;
    return typeof fn === 'function' ? fn() : null;
  }

  toggleUserMenu(event: Event): void {
    event.stopPropagation();
    const opening = !this.showUserMenu();
    this.showUserMenu.set(opening);
    this.showMobileMenu.set(false);
    if (opening && this.authService.isLoggedIn()) {
      this.ttsService.getUsageAnalytics().subscribe({
        next: (data) => this.usageAnalytics.set(data),
        error: () => {},
      });
    }
  }

  toggleMobileMenu(event: Event): void {
    event.stopPropagation();
    const willOpen = !this.showMobileMenu();
    this.showMobileMenu.set(willOpen);
    this.showUserMenu.set(false);

    if (willOpen) {
      setTimeout(() => {
        const panel = document.getElementById('mobile-menu-panel');
        const firstFocusable = panel?.querySelector(
          'a[href], button, [tabindex]:not([tabindex="-1"])',
        ) as HTMLElement;
        firstFocusable?.focus();
      }, 50);
    } else {
      setTimeout(() => {
        this.hamburgerButton?.nativeElement?.focus();
      }, 0);
    }
  }

  logout(): void {
    this.authService.logout();
    this.showUserMenu.set(false);
    this.showMobileMenu.set(false);
  }

  getNextPlan(): string {
    const current = this.authService.currentPlanType();
    if (current === 'FREE') return 'PRO';
    if (current === 'PRO') return 'PRO_PLUS';
    return 'ENTERPRISE';
  }

  getUpgradeText(): string {
    const current = this.authService.currentPlanType();
    if (current === 'FREE') return 'Upgrade to Pro';
    if (current === 'PRO') return 'Upgrade to Pro Plus';
    return 'Get Enterprise';
  }
}
