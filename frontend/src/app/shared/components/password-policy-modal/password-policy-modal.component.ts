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
      class="fixed inset-0 z-200 flex items-center justify-center p-4 bg-black/50 backdrop-blur-sm motion-safe:animate-fade-in"
    >
      <button
        type="button"
        aria-label="Close password policy modal"
        class="fixed inset-0 z-0 w-full h-full cursor-default"
        (click)="closed.emit()"
      ></button>
      <div
        class="relative z-10 bg-[var(--m-card)] rounded-[8px] p-6 w-full max-w-xs border border-[var(--m-border)] shadow-[var(--shadow-elevated)] motion-safe:animate-scale-up"
      >
        <div class="flex items-center justify-between mb-4">
          <h3 id="password-policy-title" class="font-display text-sm font-bold text-[var(--m-ink)]">
            Password Policy
          </h3>
          <button
            type="button"
            aria-label="Close password policy modal"
            (click)="closed.emit()"
            class="inline-flex items-center justify-center min-w-[36px] min-h-[36px] -mr-1.5 rounded-[6px] hover:bg-[var(--m-control)] transition-colors"
          >
            <svg
              class="w-4 h-4 text-[var(--m-muted)]"
              fill="none"
              stroke="currentColor"
              viewBox="0 0 24 24"
            >
              <path
                stroke-linecap="round"
                stroke-linejoin="round"
                stroke-width="2"
                d="M6 18L18 6M6 6l12 12"
              ></path>
            </svg>
          </button>
        </div>
        <div class="space-y-3">
          @for (req of getRequirements(password); track req.label) {
            <div class="flex items-center gap-3">
              <div
                class="w-5 h-5 rounded-full flex items-center justify-center transition-colors"
                [ngClass]="
                  req.met
                    ? 'bg-[var(--m-tint-emerald)] text-[var(--m-emerald-text)]'
                    : 'bg-[var(--m-control)] border border-[var(--m-border)] text-[var(--m-muted)]'
                "
              >
                @if (req.met) {
                  <svg class="w-3 h-3" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                    <path
                      stroke-linecap="round"
                      stroke-linejoin="round"
                      stroke-width="2.5"
                      d="M5 13l4 4L19 7"
                    ></path>
                  </svg>
                }
                @if (!req.met) {
                  <svg class="w-3 h-3" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                    <path
                      stroke-linecap="round"
                      stroke-linejoin="round"
                      stroke-width="2"
                      d="M12 15v2m0 0v2m0-2h2m-2 0H10m1-11a4 4 0 00-4 4v3H5v7h14v-7h-2V8a4 4 0 00-4-4z"
                    ></path>
                  </svg>
                }
              </div>
              <span
                class="text-xs font-medium"
                [ngClass]="
                  req.met
                    ? 'text-[var(--m-emerald-text)] font-semibold'
                    : 'text-[var(--m-muted)]'
                "
                >{{ req.label }}</span
              >
            </div>
          }
        </div>
        <button
          type="button"
          (click)="closed.emit()"
          class="w-full mt-6 py-2.5 min-h-[42px] bg-[var(--m-cobalt)] hover:bg-[var(--m-cobalt-hover)] text-white text-sm font-semibold rounded-[6px] transition-colors"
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
