import { Component, Input, Output, EventEmitter, HostListener } from '@angular/core';
import { CommonModule } from '@angular/common';

@Component({
  selector: 'app-confirm-modal',
  standalone: true,
  imports: [CommonModule],
  template: `
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="confirm-modal-title"
      class="fixed inset-0 z-[200] flex items-center justify-center p-4 bg-[#F0F5FC]/72 dark:bg-[#0A0F17]/76 backdrop-blur-[14px] motion-safe:animate-fade-in"
    >
      <button
        type="button"
        aria-label="Close confirmation dialog"
        class="fixed inset-0 z-0 w-full h-full cursor-default"
        (click)="cancelled.emit()"
      ></button>
      <div
        class="relative z-10 bg-[var(--m-card)] rounded-[10px] p-5 w-full max-w-[420px] border shadow-[0_16px_40px_rgba(0,0,0,0.14)] dark:shadow-[0_16px_40px_rgba(0,0,0,0.5)] motion-safe:animate-scale-up"
        [ngClass]="isDanger ? 'border-[var(--m-border-danger)]' : 'border-[var(--m-border)]'"
      >
        <!-- Header with top-right close icon -->
        <div class="flex items-start justify-between gap-3 mb-2">
          <h3
            id="confirm-modal-title"
            class="font-display text-[17px] font-bold leading-snug"
            [ngClass]="isDanger ? 'text-[var(--m-danger-text)]' : 'text-[var(--m-ink)]'"
          >
            {{ title }}
          </h3>
          <button
            type="button"
            aria-label="Close dialog"
            (click)="cancelled.emit()"
            class="inline-flex items-center justify-center w-7 h-7 -mt-1 -mr-1.5 rounded-[6px] text-[var(--m-muted)] hover:text-[var(--m-ink)] hover:bg-[var(--m-control)] transition-colors shrink-0 cursor-pointer"
          >
            <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M6 18L18 6M6 6l12 12"></path>
            </svg>
          </button>
        </div>

        <p class="text-[13.5px] text-[var(--m-muted)] leading-relaxed">
          {{ message }}
        </p>

        <!-- Compact right-aligned actions -->
        <div class="flex items-center justify-end gap-2.5 mt-5">
          <button
            type="button"
            (click)="cancelled.emit()"
            class="h-[38px] px-4 bg-[var(--m-control)] hover:bg-[var(--m-sheet)] border border-[var(--m-border)] text-[var(--m-ink)] text-[13px] font-semibold rounded-[6px] transition-colors cursor-pointer"
          >
            {{ cancelText }}
          </button>
          <button
            type="button"
            (click)="confirm.emit()"
            [ngClass]="
              isDanger
                ? 'bg-[var(--m-danger-text)] hover:opacity-90'
                : 'bg-[var(--m-cobalt)] hover:bg-[var(--m-cobalt-hover)]'
            "
            class="h-[38px] px-4 text-white text-[13px] font-semibold rounded-[6px] transition-colors cursor-pointer"
          >
            {{ confirmText }}
          </button>
        </div>
      </div>
    </div>
  `,
})
export class ConfirmModalComponent {
  @Input() title = 'Confirm Action';
  @Input() message = 'Are you sure you want to proceed?';
  @Input() confirmText = 'Confirm';
  @Input() cancelText = 'Cancel';
  @Input() isDanger = false;

  @Output() confirm = new EventEmitter<void>();
  @Output() cancelled = new EventEmitter<void>();

  @HostListener('document:keydown.escape')
  onEscape() {
    this.cancelled.emit();
  }
}
