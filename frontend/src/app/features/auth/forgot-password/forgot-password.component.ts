import { Component, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';
import { NavbarComponent } from '../../../shared/components/navbar/navbar.component';
import { ToastService } from '../../../core/services/toast.service';

@Component({
  selector: 'app-forgot-password',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, NavbarComponent],
  template: `
    <div class="min-h-screen bg-[var(--m-bg)] text-[var(--m-ink)] flex flex-col">
      <app-navbar mode="public"></app-navbar>

      <div class="flex-1 flex flex-col lg:flex-row">
        <aside
          class="hidden lg:flex w-[540px] shrink-0 bg-[#111318] p-[56px] flex-col justify-center items-start"
          aria-label="Password recovery context"
        >
          <div class="w-full flex flex-col gap-[28px]">
            <div class="inline-flex items-center gap-[10px] w-fit">
              <span class="w-2 h-2 rounded-full bg-[#0D9468]" aria-hidden="true"></span>
              <span class="text-[13px] font-medium text-white">Credential recovery</span>
            </div>
            <div class="flex flex-col gap-[14px]">
              <h2 class="font-display text-[34px] leading-[41px] font-bold text-white">
                Request a reset verification code.
              </h2>
              <p class="text-[15px] leading-[23px] text-[#A3ACB9]">
                Enter the email registered with your SpeakIT workspace to receive a 6-digit password reset code.
              </p>
            </div>
          </div>
        </aside>

        <main class="flex-1 flex items-center justify-center px-4 sm:px-8 lg:px-16 py-8 bg-[var(--m-bg)]">
          <div class="w-full max-w-[440px] motion-safe:animate-fade-in">
            <div class="mb-6">
              <h1 class="font-display text-[28px] font-bold text-[var(--m-ink)] mb-1.5">Forgot Password</h1>
              <p class="text-[var(--m-muted)] text-[15px]">
                Enter your email address and we'll send you an OTP to reset your password.
              </p>
            </div>

            <form (submit)="onSubmit()" class="space-y-5">
              <div>
                <label for="forgot-email" class="block text-xs font-semibold text-[var(--m-muted)] mb-1.5">Email Address</label>
                <input
                  id="forgot-email"
                  [(ngModel)]="email"
                  name="email"
                  type="email"
                  autocomplete="email"
                  required
                  placeholder="you@example.com"
                  class="w-full min-h-[42px] px-3.5 py-2.5 rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] text-[var(--m-ink)] text-sm focus:outline-none focus:ring-2 focus:ring-[var(--m-halo)] focus:border-[var(--m-border-cobalt)] transition-colors lowercase"
                />
              </div>

              @if (error()) {
                <div role="alert" class="p-3.5 rounded-[6px] bg-[var(--m-tint-danger)] border border-[var(--m-border-danger)]">
                  <p class="text-sm text-[var(--m-danger-text)]">{{ error() }}</p>
                </div>
              }

              <button
                type="submit"
                [disabled]="loading() || !email"
                class="w-full min-h-[44px] py-2.5 px-6 rounded-[6px] font-semibold text-sm text-white bg-[var(--m-cobalt)] hover:bg-[var(--m-cobalt-hover)] disabled:opacity-50 disabled:cursor-not-allowed transition-colors flex items-center justify-center gap-2"
              >
                @if (loading()) {
                  <svg class="w-4 h-4 animate-spin" fill="none" viewBox="0 0 24 24">
                    <circle class="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4"></circle>
                    <path class="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4z"></path>
                  </svg>
                }
                Send OTP Code
              </button>
            </form>

            <div class="mt-6 text-center">
              <a routerLink="/login" class="inline-flex items-center min-h-[40px] px-3 text-sm text-[var(--m-cobalt-text)] font-semibold hover:underline transition-colors">
                Back to Sign in
              </a>
            </div>
          </div>
        </main>
      </div>
    </div>
  `
})
export class ForgotPasswordComponent {
  email = '';
  loading = signal(false);
  error = signal('');

  private authService = inject(AuthService);
  private toastService = inject(ToastService);
  private router = inject(Router);

  onSubmit(): void {
    this.loading.set(true);
    this.error.set('');
    this.authService.forgotPassword(this.email).subscribe({
      next: () => {
        this.loading.set(false);
        this.toastService.success('If the email is registered, we have sent a reset OTP code.');
        // Redirect to Reset Password page
        this.router.navigate(['/reset-password'], { queryParams: { email: this.email } });
      },
      error: (err) => {
        this.error.set(err.error?.message || 'Failed to request reset. Please try again.');
        this.loading.set(false);
      }
    });
  }
}
