import { Component, inject, signal, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink, ActivatedRoute } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';
import { NavbarComponent } from '../../../shared/components/navbar/navbar.component';
import { ToastService } from '../../../core/services/toast.service';
import { OtpInputComponent, runResendCooldown, extractQueryEmail, subscribeOtpAction } from '../../../shared';

@Component({
  selector: 'app-verify-email',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, NavbarComponent, OtpInputComponent],
  template: `
    <div class="min-h-screen bg-[var(--m-bg)] text-[var(--m-ink)] flex flex-col">
      <app-navbar mode="public"></app-navbar>

      <div class="flex-1 flex flex-col lg:flex-row">
        <aside
          class="hidden lg:flex w-[540px] shrink-0 bg-[#111318] p-[56px] flex-col justify-center items-start"
          aria-label="Email verification context"
        >
          <div class="w-full flex flex-col gap-[28px]">
            <div class="inline-flex items-center gap-[10px] w-fit">
              <span class="w-2 h-2 rounded-full bg-[#0D9468]" aria-hidden="true"></span>
              <span class="text-[13px] font-medium text-white">Email ownership verification</span>
            </div>
            <div class="flex flex-col gap-[14px]">
              <h2 class="font-display text-[34px] leading-[41px] font-bold text-white">
                Confirm your inbox to activate SpeakIT.
              </h2>
              <p class="text-[15px] leading-[23px] text-[#A3ACB9]">
                Enter the 6-digit code sent to your inbox to confirm your email and activate your workspace.
              </p>
            </div>
          </div>
        </aside>

        <main class="flex-1 flex items-center justify-center px-4 sm:px-8 lg:px-16 py-8 bg-[var(--m-bg)]">
          <div class="w-full max-w-[440px] motion-safe:animate-fade-in">
            <div class="mb-6">
              <h1 class="font-display text-[28px] font-bold text-[var(--m-ink)] mb-1.5">Verify your email</h1>
              <p class="text-[var(--m-muted)] text-[15px]">
                Enter the 6-digit verification code sent to @if (isEmailPrePopulated) { <strong class="text-[var(--m-ink)]">{{ email }}</strong> } @else { your email }.
              </p>
            </div>

            <form (submit)="onSubmit()" class="space-y-5">
              <div>
                <label for="verify-email-input" class="block text-xs font-semibold text-[var(--m-muted)] mb-1.5">Email Address</label>
                <input
                  id="verify-email-input"
                  [(ngModel)]="email"
                  name="email"
                  type="email"
                  autocomplete="email"
                  required
                  [readonly]="isEmailPrePopulated"
                  [class.opacity-60]="isEmailPrePopulated"
                  [class.cursor-not-allowed]="isEmailPrePopulated"
                  placeholder="you@example.com"
                  class="w-full min-h-[42px] px-3.5 py-2.5 rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] text-[var(--m-ink)] text-sm focus:outline-none focus:ring-2 focus:ring-[var(--m-halo)] focus:border-[var(--m-border-cobalt)] transition-colors lowercase"
                />
              </div>

              <div>
                <span class="block text-xs font-semibold text-[var(--m-muted)] mb-2">Verification Code</span>
                <app-otp-input
                  [disabled]="loading()"
                  [hasError]="!!error()"
                  (valueChange)="otp = $event"
                  (complete)="otp = $event; onSubmit()"
                ></app-otp-input>
              </div>

              @if (error()) {
                <div role="alert" class="p-3.5 rounded-[6px] bg-[var(--m-tint-danger)] border border-[var(--m-border-danger)]">
                  <p class="text-sm text-[var(--m-danger-text)]">{{ error() }}</p>
                </div>
              }

              <button
                type="submit"
                [disabled]="loading() || !email || otp.length < 6"
                class="w-full min-h-[44px] py-2.5 px-6 rounded-[6px] font-semibold text-sm text-white bg-[var(--m-cobalt)] hover:bg-[var(--m-cobalt-hover)] disabled:opacity-50 disabled:cursor-not-allowed transition-colors flex items-center justify-center gap-2"
              >
                @if (loading()) {
                  <svg class="w-4 h-4 animate-spin" fill="none" viewBox="0 0 24 24">
                    <circle class="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4"></circle>
                    <path class="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4z"></path>
                  </svg>
                }
                Verify Account
              </button>
            </form>

            <div class="mt-6 flex flex-col items-center justify-center gap-2">
              <button
                type="button"
                (click)="onResend()"
                [disabled]="resending() || resendCooldown() > 0"
                class="min-h-[40px] px-3 text-sm font-semibold text-[var(--m-cobalt-text)] hover:underline disabled:opacity-50 transition-colors"
              >
                {{ resending() ? 'Resending...' : resendCooldown() > 0 ? 'Resend code in ' + resendCooldown() + 's' : 'Resend verification code' }}
              </button>
              <a routerLink="/login" class="inline-flex items-center min-h-[40px] px-3 text-sm text-[var(--m-muted)] hover:text-[var(--m-ink)] transition-colors">
                Back to Sign in
              </a>
            </div>
          </div>
        </main>
      </div>
    </div>
  `
})
export class VerifyEmailComponent implements OnInit {
  email = '';
  otp = '';
  isEmailPrePopulated = false;
  loading = signal(false);
  resending = signal(false);
  error = signal('');
  resendCooldown = signal(0);
  private timerId?: any;

  private authService = inject(AuthService);
  private toastService = inject(ToastService);
  private router = inject(Router);
  private route = inject(ActivatedRoute);

  ngOnInit(): void {
    const emailParam = extractQueryEmail(this.route);
    this.email = emailParam;
    if (emailParam) {
      this.isEmailPrePopulated = true;
    }
  }

  onSubmit(): void {
    subscribeOtpAction(
      this.authService.verifyEmail(this.email, this.otp),
      this.loading,
      this.error,
      'Invalid or expired verification code.',
      () => {
        this.toastService.success('Email verified successfully! Welcome.');
        this.router.navigate(['/tts']);
      }
    );
  }

  onResend(): void {
    subscribeOtpAction(
      this.authService.resendOtp(this.email),
      this.resending,
      this.error,
      'Failed to resend code. Please try again.',
      () => {
        this.toastService.success('Verification code resent.');
        this.startCooldown();
      }
    );
  }

  private startCooldown(): void {
    runResendCooldown(
      this.resendCooldown,
      () => this.timerId,
      (id) => this.timerId = id
    );
  }
}
