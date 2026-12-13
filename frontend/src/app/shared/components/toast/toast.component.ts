/**
 * Reusable toast notification component for displaying
 * success and error messages with auto-dismiss.
 */
import { Component, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ToastService } from '../../../core/services/toast.service';

@Component({
  selector: 'app-toast',
  standalone: true,
  imports: [CommonModule],
  template: `
    @if (toastService.toastState().visible) {
      <div
        role="status"
        aria-live="polite"
        class="fixed bottom-5 right-4 sm:bottom-6 sm:right-6 z-[9999] max-w-[342px] sm:max-w-[360px] motion-safe:animate-slide-up"
      >
        <div
          [ngClass]="{
            'flex items-center gap-2 px-3 py-2 rounded-[8px] shadow-[var(--shadow-elevated)] border font-medium text-[13px] leading-[18px]': true,
            'bg-[var(--m-tint-emerald)] border-[var(--m-emerald-text)]/30 text-[var(--m-emerald-text)]':
              toastService.toastState().type === 'success',
            'bg-[var(--m-tint-danger)] border-[var(--m-border-danger)] text-[var(--m-danger-text)]':
              toastService.toastState().type === 'error',
            'bg-[var(--m-tint-cobalt)] border-[var(--m-border-cobalt)]/35 text-[var(--m-cobalt-text)]':
              toastService.toastState().type === 'info',
          }"
        >
          @if (toastService.toastState().type === 'success') {
            <span class="w-5 h-5 rounded-full bg-[var(--m-emerald-text)] text-white flex items-center justify-center shrink-0">
              <svg class="w-3 h-3" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5" d="M5 13l4 4L19 7"></path>
              </svg>
            </span>
          }
          @if (toastService.toastState().type === 'error') {
            <span class="w-5 h-5 rounded-full bg-[var(--m-danger-text)] text-white flex items-center justify-center shrink-0">
              <svg class="w-3 h-3" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5" d="M12 8v4m0 4h.01"></path>
              </svg>
            </span>
          }
          @if (toastService.toastState().type === 'info') {
            <span class="w-5 h-5 rounded-full bg-[var(--m-cobalt)] text-white flex items-center justify-center shrink-0">
              <svg class="w-3 h-3" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5" d="M12 16v-4m0-4h.01"></path>
              </svg>
            </span>
          }
          <span class="flex-1 min-w-0">{{ toastService.toastState().message }}</span>
          <button
            type="button"
            aria-label="Dismiss notification"
            (click)="toastService.hide()"
            class="w-5 h-5 flex items-center justify-center rounded-[4px] opacity-70 hover:opacity-100 transition-opacity shrink-0 cursor-pointer"
          >
            <svg class="w-3.5 h-3.5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M6 18L18 6M6 6l12 12"></path>
            </svg>
          </button>
        </div>
      </div>
    }
  `,
})
export class ToastComponent {
  toastService = inject(ToastService);
}
