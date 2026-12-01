import { Component, Input, Output, EventEmitter } from '@angular/core';

@Component({
  selector: 'app-upgrade-card',
  standalone: true,
  imports: [],
  template: `
    <div
      class="hidden md:block bg-white dark:bg-primary-900 p-4 rounded-xl border border-accent-500/20 transition-colors group hover:border-accent-500/50"
    >
      <div class="flex items-center gap-2.5 mb-3">
        <div
          class="w-7 h-7 rounded-lg bg-accent-500/10 flex items-center justify-center text-accent-600 dark:text-accent-400 shrink-0"
        >
          <svg class="w-3.5 h-3.5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
            <path
              stroke-linecap="round"
              stroke-linejoin="round"
              stroke-width="2"
              d="M13 10V3L4 14h7v7l9-11h-7z"
            ></path>
          </svg>
        </div>
        <h3 class="text-xs font-bold text-primary-900 dark:text-white">
          {{ title }}
        </h3>
      </div>

      <p class="text-xs leading-relaxed text-primary-500 dark:text-primary-400 mb-4">
        {{ description }}
      </p>

      <button
        type="button"
        (click)="upgrade.emit(nextPlan)"
        class="w-full min-h-[40px] py-2 px-4 rounded-lg bg-accent-600 hover:bg-accent-700 text-white text-xs font-bold transition-colors active:scale-[0.98]"
      >
        {{ buttonText }}
      </button>
    </div>
  `,
})
export class UpgradeCardComponent {
  @Input() currentPlan = 'FREE';
  @Output() upgrade = new EventEmitter<string>();

  get title(): string {
    if (this.currentPlan === 'FREE') return 'Go Pro';
    if (this.currentPlan === 'PRO') return 'Go Pro Plus';
    return 'Get Enterprise';
  }

  get description(): string {
    if (this.currentPlan === 'FREE') return 'Unlock Indian AI voices and higher character limits.';
    if (this.currentPlan === 'PRO') return 'Unlock International Natural AI and 20k character limit.';
    return 'Tailored character limits and dedicated SLA for large scale.';
  }

  get nextPlan(): string {
    if (this.currentPlan === 'FREE') return 'PRO';
    if (this.currentPlan === 'PRO') return 'PRO_PLUS';
    return 'ENTERPRISE';
  }

  get buttonText(): string {
    if (this.currentPlan === 'FREE') return 'Upgrade to Pro';
    if (this.currentPlan === 'PRO') return 'Upgrade to Pro Plus';
    return 'Get Enterprise';
  }
}
