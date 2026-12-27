import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-locked-feature-card',
  standalone: true,
  imports: [RouterLink],
  template: `
    <div
      class="w-full max-w-[640px] mx-auto p-8 bg-[var(--m-card)] rounded-[8px] border border-[var(--m-border)] flex flex-col items-start gap-4 motion-safe:animate-fade-in"
    >
      <div
        class="w-[44px] h-[44px] bg-[var(--m-control)] border border-[var(--m-border)] rounded-[6px] flex items-center justify-center shrink-0"
      >
        <svg
          class="w-5 h-5 text-[var(--m-cobalt-text)]"
          fill="none"
          stroke="currentColor"
          stroke-width="2"
          viewBox="0 0 24 24"
        >
          <path
            stroke-linecap="round"
            stroke-linejoin="round"
            d="M12 15v2m-6 4h12a2 2 0 002-2v-6a2 2 0 00-2-2H6a2 2 0 00-2 2v6a2 2 0 002 2zm10-10V7a4 4 0 00-8 0v4h8z"
          ></path>
        </svg>
      </div>

      <h2 class="font-display text-[22px] font-bold text-[var(--m-ink)]">
        Speech-to-Text is a Pro Plus feature
      </h2>
      <p class="text-[14px]/[22px] text-[var(--m-muted)]">
        Upgrade to unlock live microphone dictation, long document audiobooks, and instant subtitle exports.
      </p>

      <a
        routerLink="/stt"
        [queryParams]="{ autostart: 'PRO_PLUS' }"
        class="inline-flex items-center justify-center h-[42px] px-5 bg-[#0F52BA] hover:bg-[#1967D2] text-white text-[14px] font-semibold rounded-[6px] transition-colors"
      >
        Upgrade to Unlock
      </a>
    </div>
  `,
})
export class LockedFeatureCardComponent {}
