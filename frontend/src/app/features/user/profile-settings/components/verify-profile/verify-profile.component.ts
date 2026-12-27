import { Component, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { AuthService } from '../../../../../core/auth/auth.service';
import { ToastService } from '../../../../../core/services/toast.service';
import { NavbarComponent } from '../../../../../shared/components/navbar/navbar.component';
import { subscribeOtpAction } from '../../../../../shared';

@Component({
  selector: 'app-verify-profile',
  standalone: true,
  imports: [CommonModule, FormsModule, NavbarComponent],
  template: `
    <div class="min-h-screen bg-[var(--m-sheet)] text-[var(--m-ink)] flex flex-col font-sans antialiased">
      <app-navbar mode="studio"></app-navbar>

      <div class="flex-1 flex items-center justify-center p-4 sm:p-8">
        <div class="w-full max-w-[420px] bg-[var(--m-card)] rounded-[8px] border border-[var(--m-border)] p-[28px] flex flex-col gap-[18px]">
          <div class="flex flex-col gap-1.5">
            <h2 class="font-display text-[22px] font-bold text-[var(--m-ink)] leading-tight">Verify Changes</h2>
            <p class="text-[13px]/[20px] text-[var(--m-muted)]">
              Enter the 6-digit verification code sent to your new email address to confirm your profile update.
            </p>
          </div>

          <form (submit)="onSubmit()" class="flex flex-col gap-[18px]">
            <div class="flex flex-col gap-1.5">
              <label for="vp-otp" class="text-[12px] font-semibold text-[var(--m-muted)]">
                Verification Code
              </label>
              <input
                id="vp-otp"
                [(ngModel)]="otp"
                name="otp"
                type="text"
                inputmode="numeric"
                autocomplete="one-time-code"
                required
                maxlength="6"
                placeholder="000000"
                class="w-full h-[48px] px-4 rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] text-[var(--m-ink)] placeholder-[var(--m-muted)] focus:outline-none focus:ring-2 focus:ring-[var(--m-halo)] focus:border-[var(--m-border-cobalt)] transition-colors text-center tracking-[0.45em] text-[18px] font-display font-semibold tabular-nums"
              />
            </div>

            @if (error()) {
              <div role="alert" class="p-3 rounded-[6px] bg-[var(--m-tint-danger)] border border-[var(--m-border-danger)] text-[var(--m-danger-text)] text-sm">
                {{ error() }}
              </div>
            }

            <div class="flex gap-[10px]">
              <button
                type="button"
                (click)="onCancel()"
                class="flex-1 h-[42px] px-[18px] rounded-[6px] bg-[var(--m-card)] border border-[var(--m-border)] text-[14px] font-medium text-[var(--m-ink)] hover:bg-[var(--m-control)] transition-colors cursor-pointer"
              >
                Discard Updates
              </button>
              <button
                type="submit"
                [disabled]="loading() || otp.length !== 6"
                class="flex-1 h-[42px] px-[18px] rounded-[6px] bg-[#0F52BA] hover:bg-[#1967D2] disabled:opacity-50 disabled:cursor-not-allowed text-white text-[14px] font-semibold transition-colors flex justify-center items-center gap-2 cursor-pointer"
              >
                @if (loading()) {
                  <svg class="w-4 h-4 animate-spin" fill="none" viewBox="0 0 24 24">
                    <circle class="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4"></circle>
                    <path class="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4z"></path>
                  </svg>
                }
                Confirm Changes
              </button>
            </div>
          </form>

          <div class="pt-4 border-t border-[var(--m-border)] flex items-center justify-center text-[13px] text-[var(--m-muted)]">
            <span>Didn't receive the code?</span>
            <button
              type="button"
              (click)="onResend()"
              [disabled]="resendCooldown() > 0 || resending()"
              class="px-2 text-[var(--m-cobalt-text)] hover:underline font-semibold disabled:opacity-50 disabled:cursor-not-allowed cursor-pointer"
            >
              {{ resendCooldown() > 0 ? 'Resend in ' + resendCooldown() + 's' : 'Resend Code' }}
            </button>
          </div>
        </div>
      </div>

      <!-- Discard Confirmation Modal -->
      @if (showDiscardModal()) {
        <div role="dialog" aria-modal="true" aria-labelledby="discard-updates-title" class="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/50 backdrop-blur-sm motion-safe:animate-fade-in">
          <div class="bg-[var(--m-card)] rounded-[8px] shadow-[var(--shadow-elevated)] max-w-[400px] w-full overflow-hidden border border-[var(--m-border)] p-6 motion-safe:animate-slide-up">
            <h3 id="discard-updates-title" class="font-display text-[16px] font-bold text-[var(--m-danger-text)] mb-2">Discard Profile Updates?</h3>
            <p class="text-[13px]/[19px] text-[var(--m-muted)] mb-5">
              Are you sure you want to discard your profile changes? This action cannot be undone.
            </p>
            <div class="flex justify-end gap-2.5">
              <button
                type="button"
                (click)="showDiscardModal.set(false)"
                class="h-[36px] px-4 rounded-[6px] bg-[var(--m-card)] border border-[var(--m-border)] text-[12px] text-[var(--m-ink)] font-semibold hover:bg-[var(--m-control)] transition-colors cursor-pointer"
              >
                Keep Editing
              </button>
              <button
                type="button"
                (click)="confirmCancel()"
                class="h-[36px] px-4 rounded-[6px] bg-[var(--m-danger-text)] text-white text-[12px] font-semibold hover:opacity-90 transition-opacity cursor-pointer"
              >
                Discard
              </button>
            </div>
          </div>
        </div>
      }
    </div>
  `
})
export class VerifyProfileComponent {
  otp = '';
  loading = signal(false);
  resending = signal(false);
  error = signal('');
  resendCooldown = signal(0);
  showDiscardModal = signal(false);
  private timerId?: any;

  private authService = inject(AuthService);
  private router = inject(Router);
  private toastService = inject(ToastService);

  onSubmit(): void {
    if (this.otp.length !== 6) return;

    subscribeOtpAction(
      this.authService.verifyEmailChange(this.otp),
      this.loading,
      this.error,
      'Invalid or expired verification code.',
      () => {
        this.toastService.success('Email verified and profile updated successfully.');
        this.router.navigate(['/settings/profile']);
      }
    );
  }

  onResend(): void {
    subscribeOtpAction(
      this.authService.resendProfileOtp(),
      this.resending,
      this.error,
      'Failed to resend code. Please try again.',
      () => {
        this.toastService.success('Verification code resent successfully.');
        this.startCooldown();
      }
    );
  }

  onCancel(): void {
    this.showDiscardModal.set(true);
  }

  confirmCancel(): void {
    this.showDiscardModal.set(false);
    this.loading.set(true);
    this.error.set('');

    this.authService.cancelProfileChanges().subscribe({
      next: () => {
        this.loading.set(false);
        this.toastService.success('Profile updates cancelled.');
        this.router.navigate(['/settings/profile']);
      },
      error: (err) => {
        this.error.set(err.error?.message || 'Failed to cancel updates.');
        this.loading.set(false);
      }
    });
  }

  private startCooldown(): void {
    this.resendCooldown.set(60);
    clearInterval(this.timerId);
    this.timerId = setInterval(() => {
      const current = this.resendCooldown();
      if (current > 0) {
        this.resendCooldown.set(current - 1);
      } else {
        clearInterval(this.timerId);
      }
    }, 1000);
  }
}
