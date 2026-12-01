import { Component } from '@angular/core';

import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-locked-feature-card',
  standalone: true,
  imports: [RouterLink],
  template: `
    <div
      class="flex flex-col items-center justify-center p-12 text-center bg-white dark:bg-primary-900 rounded-3xl border border-primary-300 dark:border-primary-700 shadow-xl max-w-2xl mx-auto motion-safe:animate-fade-in"
    >
      <div
        class="w-20 h-20 bg-[#6366F1]/10 rounded-full flex items-center justify-center mb-6"
      >
        <svg
          class="w-10 h-10 text-[#6366F1] dark:text-indigo-400"
          fill="none"
          stroke="currentColor"
          viewBox="0 0 24 24"
        >
          <path
            stroke-linecap="round"
            stroke-linejoin="round"
            stroke-width="2"
            d="M12 15v2m-6 4h12a2 2 0 002-2v-6a2 2 0 00-2-2H6a2 2 0 00-2 2v6a2 2 0 002 2zm10-10V7a4 4 0 00-8 0v4h8z"
          ></path>
        </svg>
      </div>

      <h2 class="text-2xl font-bold text-primary-900 dark:text-white mb-4">
        Speech-to-Text is a Pro Plus feature
      </h2>
      <p class="text-primary-600 dark:text-primary-400 mb-8 max-w-md">
        Upgrade to a premium plan to unlock high-accuracy transcription powered by Indian and
        International AI.
      </p>

      <a
        routerLink="/stt"
        [queryParams]="{ autostart: 'PRO_PLUS' }"
        class="inline-flex items-center justify-center min-h-[48px] px-8 py-3.5 bg-[#6366F1] hover:bg-[#4F46E5] text-white font-bold rounded-2xl shadow-sm active:scale-[0.98] transition-colors"
      >
        Upgrade to Unlock
      </a>
    </div>
  `,
})
export class LockedFeatureCardComponent {}
