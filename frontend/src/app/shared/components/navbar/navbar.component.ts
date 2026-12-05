/**
 * Global navigation bar component with logo, nav links,
 * theme toggle, and authenticated user menu with logout.
 */
import {
  Component,
  inject,
  signal,
  HostListener,
  ViewChild,
  ElementRef,
  OnDestroy,
  effect,
} from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink, Router, NavigationEnd } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';
import { ThemeService } from '../../../core/services/theme.service';
import { filter } from 'rxjs/operators';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';

@Component({
  selector: 'app-navbar',
  standalone: true,
  imports: [CommonModule, RouterLink],
  template: `
    <header
      class="sticky top-0 z-50 w-full bg-white dark:bg-primary-900 border-b border-primary-200 dark:border-primary-800"
    >
      <div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
        <div class="flex items-center justify-between h-16 gap-4">
          <!-- Logo -->
          <div class="flex items-center gap-1.5 sm:gap-2 min-w-0">
            <!-- Hamburger Button (Mobile Only) -->
            <button
              #hamburgerButton
              type="button"
              (click)="toggleMobileMenu($event)"
              class="md:hidden flex flex-col justify-center items-center w-11 h-11 rounded-xl border transition-colors shrink-0 focus-visible:outline-2 focus-visible:outline-[#6366F1] select-none active:scale-[0.95]"
              [ngClass]="
                showMobileMenu()
                  ? 'bg-[#6366F1]/10 dark:bg-[#6366F1]/20 border-[#6366F1]/40 dark:border-[#6366F1]/50 shadow-sm'
                  : 'bg-white dark:bg-primary-900 border-primary-200 dark:border-primary-800 hover:bg-primary-50 dark:hover:bg-primary-800 hover:border-primary-300 dark:hover:border-primary-700'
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
                      ? 'rotate-45 translate-y-[7px] bg-[#6366F1]'
                      : 'bg-primary-600 dark:bg-primary-300'
                  "
                ></span>
                <span
                  class="w-full h-0.5 rounded-full transition-smooth origin-center"
                  [ngClass]="
                    showMobileMenu()
                      ? 'translate-x-8 opacity-0 bg-[#6366F1]'
                      : 'bg-primary-600 dark:bg-primary-300'
                  "
                ></span>
                <span
                  class="w-full h-0.5 rounded-full transition-smooth origin-center"
                  [ngClass]="
                    showMobileMenu()
                      ? '-rotate-45 -translate-y-[7px] bg-[#6366F1]'
                      : 'bg-primary-600 dark:bg-primary-300'
                  "
                ></span>
              </div>
            </button>

            <a routerLink="/" class="flex items-center gap-2 sm:gap-3 group shrink-0">
              <div
                class="w-9 h-9 rounded-lg bg-[#6366F1] flex items-center justify-center shadow-sm group-hover:shadow-md transition-shadow"
              >
                <svg
                  class="w-4 h-4 text-white"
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
              </div>
              <span
                class="text-base sm:text-lg font-semibold text-primary-900 dark:text-white tracking-tight"
                >SpeakIT</span
              >
            </a>
          </div>

          <!-- Desktop Nav -->
          <nav class="hidden md:flex items-center gap-6 lg:gap-8">
            @for (link of navLinks; track link) {
              <a
                [routerLink]="link.path"
                [fragment]="link.fragment"
                class="text-sm font-medium text-primary-500 hover:text-primary-900 dark:text-primary-400 dark:hover:text-white transition-colors"
              >
                {{ link.label }}
              </a>
            }
          </nav>

          <!-- Actions -->
          <div class="flex items-center gap-2 sm:gap-3 shrink-0">
            <!-- Theme Toggle (Hidden on mobile/smaller screens) -->
            <button
              type="button"
              (click)="themeService.toggleTheme()"
              class="hidden sm:inline-flex items-center justify-center min-w-[44px] min-h-[44px] p-2 rounded-lg text-primary-500 hover:text-primary-900 hover:bg-primary-50 dark:text-primary-400 dark:hover:text-white dark:hover:bg-primary-800 transition-colors"
              aria-label="Toggle theme"
            >
              @if (themeService.isDarkMode()) {
                <svg class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path
                    stroke-linecap="round"
                    stroke-linejoin="round"
                    stroke-width="2"
                    d="M12 3v1m0 16v1m9-9h-1M4 12H3m15.364 6.364l-.707-.707M6.343 6.343l-.707-.707m12.728 0l-.707.707M6.343 17.657l-.707.707M16 12a4 4 0 11-8 0 4 4 0 018 0z"
                  ></path>
                </svg>
              }
              @if (!themeService.isDarkMode()) {
                <svg class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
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
              <!-- Minimal Desktop Upgrade Link -->
              @if (authService.currentPlanType() !== 'ENTERPRISE') {
                <a
                  [routerLink]="getNextPlan() === 'ENTERPRISE' ? '/contact' : '/tts'"
                  [queryParams]="
                    getNextPlan() === 'ENTERPRISE'
                      ? { topic: 'enterprise' }
                      : { autostart: getNextPlan() }
                  "
                  class="hidden sm:flex items-center gap-1 px-2.5 py-2 min-h-[44px] text-accent-600 dark:text-accent-400 hover:text-accent-700 dark:hover:text-accent-300 transition-colors text-xs font-bold"
                >
                  <svg
                    class="w-3.5 h-3.5"
                    fill="none"
                    stroke="currentColor"
                    viewBox="0 0 24 24"
                  >
                    <path
                      stroke-linecap="round"
                      stroke-linejoin="round"
                      stroke-width="2"
                      d="M13 10V3L4 14h7v7l9-11h-7z"
                    ></path>
                  </svg>
                  <span>{{ getUpgradeText() }}</span>
                </a>
              }
              <div class="flex items-center gap-2 sm:gap-3 relative" #userMenuContainer>
                <!-- User Avatar + Menu Trigger -->
                <button
                  type="button"
                  (click)="toggleUserMenu($event)"
                  [attr.aria-expanded]="showUserMenu()"
                  aria-haspopup="menu"
                  aria-label="Account menu"
                  class="flex items-center justify-center gap-2 sm:gap-2.5 min-h-[44px] px-3 rounded-full bg-primary-50 dark:bg-primary-800 border border-primary-200 dark:border-primary-700 cursor-pointer hover:border-[#6366F1]/50 transition-colors select-none"
                  [ngClass]="{
                    'bg-accent-50 dark:bg-accent-500/10 border-accent-200 dark:border-accent-500/30':
                      authService.currentPlanType() !== 'FREE',
                  }"
                >
                  <span
                    class="w-6 h-6 rounded-full bg-[#6366F1] flex items-center justify-center shrink-0"
                  >
                    <span class="text-[10px] font-bold text-white">{{
                      user.charAt(0).toUpperCase()
                    }}</span>
                  </span>
                  <span
                    class="text-xs font-semibold text-primary-900 dark:text-white truncate max-w-[120px]"
                    >{{ user }}</span
                  >
                  <svg
                    class="w-4 h-4 text-primary-400 transition-transform"
                    [class.rotate-180]="showUserMenu()"
                    fill="none"
                    stroke="currentColor"
                    viewBox="0 0 24 24"
                  >
                    <path
                      stroke-linecap="round"
                      stroke-linejoin="round"
                      stroke-width="2"
                      d="M19 9l-7 7-7-7"
                    ></path>
                  </svg>
                </button>
                <!-- Dropdown Menu -->
                @if (showUserMenu()) {
                  <div
                    role="menu"
                    class="absolute top-[calc(100%+8px)] right-0 w-[250px] bg-white dark:bg-primary-950 border border-primary-200 dark:border-primary-800 rounded-2xl shadow-xl z-[100] py-2 motion-safe:animate-fade-in origin-top-right"
                  >
                    <!-- Plan Details Badge -->
                    <div
                      class="px-3.5 py-2.5 mx-2.5 mt-1.5 bg-primary-50 dark:bg-primary-900 border border-primary-200 dark:border-primary-800 rounded-xl mb-2 flex items-center justify-between gap-2"
                    >
                      <div class="flex flex-col min-w-0">
                        <span
                          class="text-xs font-medium text-primary-500 dark:text-primary-400"
                          >Current Plan</span
                        >
                        <div class="flex items-center gap-1.5 mt-0.5">
                          <span class="text-xs font-extrabold text-primary-900 dark:text-white">
                            {{
                              authService.currentPlanType() === 'FREE'
                                ? 'Basic'
                                : authService.currentPlanType() === 'PRO'
                                  ? 'Pro'
                                  : 'Pro Plus'
                            }}
                          </span>
                          @if (authService.currentPlanType() !== 'FREE') {
                            <span class="px-1.5 py-0.5 text-[10px] font-semibold rounded bg-emerald-50 dark:bg-emerald-950/60 text-emerald-700 dark:text-emerald-300 border border-emerald-200 dark:border-emerald-800">Active</span>
                          }
                        </div>
                      </div>
                      <!-- Inline Upgrade Link -->
                      @if (authService.currentPlanType() !== 'ENTERPRISE') {
                        <a
                          [routerLink]="getNextPlan() === 'ENTERPRISE' ? '/contact' : '/tts'"
                          [queryParams]="
                            getNextPlan() === 'ENTERPRISE'
                              ? { topic: 'enterprise' }
                              : { autostart: getNextPlan() }
                          "
                          class="flex items-center gap-1 px-2 py-1.5 min-h-[36px] text-accent-600 dark:text-accent-400 hover:text-accent-700 dark:hover:text-accent-300 transition-colors text-xs font-bold shrink-0"
                        >
                          <svg
                            class="w-3.5 h-3.5"
                            fill="none"
                            stroke="currentColor"
                            viewBox="0 0 24 24"
                          >
                            <path
                              stroke-linecap="round"
                              stroke-linejoin="round"
                              stroke-width="2"
                              d="M13 10V3L4 14h7v7l9-11h-7z"
                            ></path>
                          </svg>
                          <span>{{ getUpgradeText() }}</span>
                        </a>
                      }
                    </div>
                    <!-- Navigation Settings Links -->
                    <div class="p-1 space-y-0.5">
                      <a
                        routerLink="/settings/profile"
                        role="menuitem"
                        class="flex items-center gap-3 px-3 py-2.5 min-h-[44px] rounded-xl text-sm font-semibold text-primary-700 dark:text-primary-200 hover:bg-primary-50 dark:hover:bg-primary-900/60 transition-colors"
                      >
                        <svg
                          class="w-4 h-4 text-primary-400 shrink-0"
                          fill="none"
                          stroke="currentColor"
                          viewBox="0 0 24 24"
                        >
                          <path
                            stroke-linecap="round"
                            stroke-linejoin="round"
                            stroke-width="2"
                            d="M16 7a4 4 0 11-8 0 4 4 0 018 0zM12 14a7 7 0 00-7 7h14a7 7 0 00-7-7z"
                          ></path>
                        </svg>
                        Profile Settings
                      </a>
                      <a
                        routerLink="/settings/profile/password"
                        role="menuitem"
                        class="flex items-center gap-3 px-3 py-2.5 min-h-[44px] rounded-xl text-sm font-semibold text-primary-700 dark:text-primary-200 hover:bg-primary-50 dark:hover:bg-primary-900/60 transition-colors"
                      >
                        <svg class="w-4 h-4 text-primary-400 shrink-0" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                          <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 15v2m-6 4h12a2 2 0 002-2v-6a2 2 0 00-2-2H6a2 2 0 00-2 2v6a2 2 0 002 2zm10-10V7a4 4 0 00-8 0v4h8z"></path>
                        </svg>
                        Change Password
                      </a>
                      <a
                        routerLink="/settings/history"
                        role="menuitem"
                        class="flex items-center gap-3 px-3 py-2.5 min-h-[44px] rounded-xl text-sm font-semibold text-primary-700 dark:text-primary-200 hover:bg-primary-50 dark:hover:bg-primary-900/60 transition-colors"
                      >
                        <svg
                          class="w-4 h-4 text-primary-400 shrink-0"
                          fill="none"
                          stroke="currentColor"
                          viewBox="0 0 24 24"
                        >
                          <path
                            stroke-linecap="round"
                            stroke-linejoin="round"
                            stroke-width="2"
                            d="M12 8v4l3 3m6-3a9 9 0 11-18 0 9 9 0 0118 0z"
                          ></path>
                        </svg>
                        Chat History
                      </a>
                      <a
                        routerLink="/settings/plan"
                        role="menuitem"
                        class="flex items-center gap-3 px-3 py-2.5 min-h-[44px] rounded-xl text-sm font-semibold text-primary-700 dark:text-primary-200 hover:bg-primary-50 dark:hover:bg-primary-900/60 transition-colors"
                      >
                        <svg
                          class="w-4 h-4 text-primary-400 shrink-0"
                          fill="none"
                          stroke="currentColor"
                          viewBox="0 0 24 24"
                        >
                          <path
                            stroke-linecap="round"
                            stroke-linejoin="round"
                            stroke-width="2"
                            d="M3 10h18M7 15h1m4 0h1m-7 4h12a3 3 0 003-3V8a3 3 0 00-3-3H6a3 3 0 00-3 3v8a3 3 0 003 3z"
                          ></path>
                        </svg>
                        Billing & Plans
                      </a>
                    </div>
                    <!-- Sign Out footer -->
                    <div class="p-1 border-t border-primary-100 dark:border-primary-800/60 mt-1">
                      <button
                        type="button"
                        role="menuitem"
                        (click)="logout()"
                        class="w-full flex items-center gap-3 px-3 py-2.5 min-h-[44px] rounded-xl text-sm font-semibold text-red-500 hover:bg-red-50 dark:hover:bg-red-950/20 transition-colors text-left"
                      >
                        <svg
                          class="w-4 h-4 shrink-0"
                          fill="none"
                          stroke="currentColor"
                          viewBox="0 0 24 24"
                        >
                          <path
                            stroke-linecap="round"
                            stroke-linejoin="round"
                            stroke-width="2"
                            d="M17 16l4-4m0 0l-4-4m4 4H7m6 4v1a3 3 0 01-3 3H6a3 3 0 01-3-3V7a3 3 0 013-3h4a3 3 0 013 3v1"
                          ></path>
                        </svg>
                        Sign Out
                      </button>
                    </div>
                  </div>
                }
              </div>
            } @else {
              <div class="flex items-center gap-1 sm:gap-2">
                <a
                  routerLink="/login"
                  class="inline-flex items-center min-h-[44px] px-3 sm:px-4 py-2 text-xs sm:text-sm font-medium text-primary-600 hover:text-primary-900 hover:bg-primary-50 dark:text-primary-300 dark:hover:text-white dark:hover:bg-primary-800 rounded-lg transition-colors"
                >
                  Sign in
                </a>
                <a
                  routerLink="/signup"
                  class="inline-flex items-center min-h-[44px] px-4 py-2 text-xs sm:text-sm font-bold text-white bg-[#6366F1] hover:bg-[#4F46E5] rounded-lg shadow-sm transition-colors whitespace-nowrap"
                >
                  Get Started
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
          class="absolute top-[calc(100%+8px)] left-4 right-4 bg-white dark:bg-primary-900 border border-primary-200 dark:border-primary-800 rounded-2xl shadow-2xl p-2.5 z-50 md:hidden motion-safe:animate-mobile-menu"
        >
          <nav class="flex flex-col gap-0.5">
            @for (link of navLinks; track link; let i = $index) {
              <a
                [routerLink]="link.path"
                [fragment]="link.fragment"
                class="flex items-center gap-3.5 px-4 py-3 min-h-[44px] rounded-xl text-base font-semibold text-primary-600 dark:text-primary-300 hover:bg-primary-50 dark:hover:bg-primary-800/60 hover:text-primary-900 dark:hover:text-white transition-colors"
              >
                @switch (link.label) {
                  @case ('Home') {
                    <svg
                      class="w-5 h-5 text-primary-400 dark:text-primary-500 shrink-0"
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
                      class="w-5 h-5 text-primary-400 dark:text-primary-500 shrink-0"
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
                      class="w-5 h-5 text-primary-400 dark:text-primary-500 shrink-0"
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
                      class="w-5 h-5 text-primary-400 dark:text-primary-500 shrink-0"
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
                      class="w-5 h-5 text-primary-400 dark:text-primary-500 shrink-0"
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
              class="sm:hidden border-t border-primary-100 dark:border-primary-800/60 mt-1.5 pt-1.5"
            >
              <button
                type="button"
                (click)="themeService.toggleTheme(); showMobileMenu.set(false)"
                class="w-full flex items-center gap-3.5 px-4 py-3 min-h-[44px] rounded-xl text-base font-semibold text-primary-600 dark:text-primary-300 hover:bg-primary-50 dark:hover:bg-primary-800/60 hover:text-primary-900 dark:hover:text-white transition-colors text-left"
              >
                @if (themeService.isDarkMode()) {
                  <svg
                    class="w-5 h-5 text-primary-400 dark:text-primary-500 shrink-0"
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
                    class="w-5 h-5 text-primary-400 dark:text-primary-500 shrink-0"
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
  authService = inject(AuthService);
  themeService = inject(ThemeService);
  private router = inject(Router);
  private elementRef = inject(ElementRef<HTMLElement>);

  showUserMenu = signal(false);
  showMobileMenu = signal(false);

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

  toggleUserMenu(event: Event): void {
    event.stopPropagation();
    this.showUserMenu.update((v) => !v);
    this.showMobileMenu.set(false);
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
