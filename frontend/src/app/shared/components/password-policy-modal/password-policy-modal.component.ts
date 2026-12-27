import { Component, Input, Output, EventEmitter, HostListener } from '@angular/core';
import { CommonModule } from '@angular/common';
import { getPasswordRequirements } from '../../utils/form.utils';

@Component({
  selector: 'app-password-policy-modal',
  standalone: true,
  imports: [CommonModule],
  template: `
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="password-policy-title"
      class="fixed inset-0 z-200 flex items-center justify-center p-4 bg-[#F0F5FC]/72 dark:bg-[#0A0F17]/76 backdrop-blur-[14px] motion-safe:animate-fade-in"
    >
      <button
        type="button"
        aria-label="Close password policy modal"
        class="fixed inset-0 z-0 w-full h-full cursor-default"
        (click)="closed.emit()"
      ></button>
      <div
        class="relative z-10 bg-[var(--m-card)] rounded-[10px] p-5 w-full max-w-[420px] border border-[var(--m-border)] shadow-[0_16px_40px_rgba(0,0,0,0.14)] dark:shadow-[0_16px_40px_rgba(0,0,0,0.5)] motion-safe:animate-scale-up"
      >
        <div class="flex items-center justify-between mb-3.5">
          <h3 id="password-policy-title" class="font-display text-[17px] font-bold text-[var(--m-ink)]">
            Password Policy
          </h3>
          <button
            type="button"
            aria-label="Close password policy modal"
            (click)="closed.emit()"
            class="inline-flex items-center justify-center w-7 h-7 -mr-1.5 rounded-[6px] text-[var(--m-muted)] hover:text-[var(--m-ink)] hover:bg-[var(--m-control)] transition-colors cursor-pointer"
          >
            <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M6 18L18 6M6 6l12 12"></path>
            </svg>
          </button>
        </div>
        <div class="space-y-2.5">
          @for (req of getRequirements(password); track req.label) {
            <div
              class="flex items-center gap-2.5 px-3 py-2 rounded-[6px] text-[13px] font-medium transition-colors"
              [ngClass]="
                req.met
                  ? 'bg-[var(--m-tint-emerald)] text-[var(--m-emerald-text)]'
                  : 'bg-[var(--m-control)] text-[var(--m-muted)]'
              "
            >
              @if (req.met) {
                <svg class="w-3.5 h-3.5 shrink-0" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5" d="M5 13l4 4L19 7"></path>
                </svg>
              } @else {
                <span class="w-1.5 h-1.5 rounded-full bg-current mx-1 shrink-0"></span>
              }
              <span>{{ req.label }}</span>
            </div>
          }
        </div>
        <button
          type="button"
          (click)="closed.emit()"
          class="w-full mt-4 h-[40px] bg-[var(--m-cobalt)] hover:bg-[var(--m-cobalt-hover)] text-white text-[13.5px] font-semibold rounded-[6px] transition-colors cursor-pointer"
        >
          Got it
        </button>
      </div>
    </div>
  `,
})
export class PasswordPolicyModalComponent {
  @Input() password: string | null | undefined = '';
  @Output() closed = new EventEmitter<void>();

  @HostListener('document:keydown.escape')
  onEscape() {
    this.closed.emit();
  }

  getRequirements(pass: string | null | undefined) {
    return getPasswordRequirements(pass);
  }
}
