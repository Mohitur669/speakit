import { Component, Input } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { formatPlanName } from '../../../../shared/utils/plan.utils';

@Component({
  selector: 'app-usage-stats',
  standalone: true,
  imports: [DecimalPipe],
  template: `
    <div class="pt-5 border-t border-[var(--m-border)] w-full flex flex-col gap-2.5">
      <div class="flex items-center justify-between gap-2">
        <span class="text-[13px] font-semibold text-[var(--m-ink)]">
          {{ displayPlanName }} Quota
        </span>
        <span class="text-[12px] text-[var(--m-muted)] tabular-nums">
          {{ textLength | number }} / {{ maxChars | number }} chars
        </span>
      </div>

      <div class="w-full h-[6px] bg-[var(--m-control)] rounded-[3px] overflow-hidden">
        <div
          class="bg-[var(--m-cobalt)] h-full rounded-[3px] transition-[width] duration-300"
          [style.width.%]="progress"
        ></div>
      </div>

      <p class="text-[12px] text-[var(--m-muted)] leading-snug">
        @if (textLength > maxChars) {
          <span class="text-[var(--m-danger-text)] font-medium">
            {{ textLength - maxChars | number }} characters over single-request cap
          </span>
        } @else {
          {{ maxChars - textLength | number }} characters remaining in active script
        }
      </p>
    </div>
  `,
})
export class UsageStatsComponent {
  @Input() planType = 'FREE';
  @Input() textLength = 0;
  @Input() maxChars = 3000;

  get displayPlanName(): string {
    return formatPlanName(this.planType);
  }

  get progress(): number {
    if (!this.maxChars) return 0;
    return Math.min(100, Math.max(0, (this.textLength / this.maxChars) * 100));
  }
}
