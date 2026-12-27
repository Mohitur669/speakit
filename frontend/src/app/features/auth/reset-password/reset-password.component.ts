import { Component, inject, signal, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink, ActivatedRoute } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';
import { NavbarComponent } from '../../../shared/components/navbar/navbar.component';
import { ToastService } from '../../../core/services/toast.service';
import { isPasswordValid, OtpInputComponent, PasswordRequirementsComponent, extractQueryEmail } from '../../../shared';
import { PasswordPolicyModalComponent } from '../../../shared/components/password-policy-modal/password-policy-modal.component';

@Component({
  selector: 'app-reset-password',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    RouterLink,
    NavbarComponent,
    PasswordPolicyModalComponent,
    OtpInputComponent,
    PasswordRequirementsComponent
  ],
  template: `
    <div class="min-h-screen bg-[var(--m-bg)] text-[var(--m-ink)] flex flex-col">
      <app-navbar mode="public"></app-navbar>

      <div class="flex-1 flex flex-col lg:flex-row">
        <aside
          class="hidden lg:flex w-[540px] shrink-0 bg-[#111318] p-[56px] flex-col justify-center items-start"
          aria-label="Reset password context"
        >
          <div class="w-full flex flex-col gap-[28px]">
            <div class="inline-flex items-center gap-[10px] w-fit">
              <span class="w-2 h-2 rounded-full bg-[#0D9468]" aria-hidden="true"></span>
              <span class="text-[13px] font-medium text-white">Complete password reset</span>
            </div>
            <div class="flex flex-col gap-[14px]">
              <h2 class="font-display text-[34px] leading-[41px] font-bold text-white">
                Verify your OTP and rotate credentials.
              </h2>
              <p class="text-[15px] leading-[23px] text-[#A3ACB9]">
                Enter your reset code and choose a strong new password. Previous signed-in devices will be signed out automatically.
              </p>
            </div>
          </div>
        </aside>

        <main class="flex-1 flex items-center justify-center px-4 sm:px-8 lg:px-16 py-8 bg-[var(--m-bg)]">
          <div class="w-full max-w-[440px] motion-safe:animate-fade-in">
            <div class="mb-6">
              <h1 class="font-display text-[28px] font-bold text-[var(--m-ink)] mb-1.5">Reset Password</h1>
              <p class="text-[var(--m-muted)] text-[15px]">
                Enter your reset code and choose a new secure password.
              </p>
            </div>

            <form (submit)="onSubmit()" class="space-y-4">
              <div>
                <label for="reset-email" class="block text-xs font-semibold text-[var(--m-muted)] mb-1.5">Email Address</label>
                <input
                  id="reset-email"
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
                ></app-otp-input>
              </div>

              <div>
                <div class="flex justify-between items-center mb-1.5">
                  <label for="reset-new-password" class="block text-xs font-semibold text-[var(--m-muted)]">New Password</label>
                  <button
                    type="button"
                    (click)="showPolicyModal.set(true)"
                    class="text-xs text-[var(--m-cobalt-text)] font-semibold hover:underline"
                  >
                    Password Policy
                  </button>
                </div>
                <input
                  id="reset-new-password"
                  [(ngModel)]="newPassword"
                  name="newPassword"
                  type="password"
                  autocomplete="new-password"
                  required
                  placeholder="••••••••"
                  class="w-full min-h-[42px] px-3.5 py-2.5 rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] text-[var(--m-ink)] text-sm focus:outline-none focus:ring-2 focus:ring-[var(--m-halo)] focus:border-[var(--m-border-cobalt)] transition-colors"
                />
              </div>

              <div>
                <label for="reset-confirm-password" class="block text-xs font-semibold text-[var(--m-muted)] mb-1.5">Confirm New Password</label>
                <input
                  id="reset-confirm-password"
                  [(ngModel)]="confirmPassword"
                  name="confirmPassword"
                  type="password"
                  autocomplete="new-password"
                  required
                  placeholder="••••••••"
                  class="w-full min-h-[42px] px-3.5 py-2.5 rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] text-[var(--m-ink)] text-sm focus:outline-none focus:ring-2 focus:ring-[var(--m-halo)] focus:border-[var(--m-border-cobalt)] transition-colors"
                />
              </div>

              <app-password-requirements
                [password]="newPassword"
                [confirmPassword]="confirmPassword"
              ></app-password-requirements>

              @if (error()) {
                <div role="alert" class="p-3.5 rounded-[6px] bg-[var(--m-tint-danger)] border border-[var(--m-border-danger)]">
                  <p class="text-sm text-[var(--m-danger-text)]">{{ error() }}</p>
                </div>
              }

              <button
                type="submit"
                [disabled]="loading() || !email || otp.length < 6 || !newPassword || newPassword !== confirmPassword || !isPasswordValid(newPassword)"
                class="w-full min-h-[44px] py-2.5 px-6 rounded-[6px] font-semibold text-sm text-white bg-[var(--m-cobalt)] hover:bg-[var(--m-cobalt-hover)] disabled:opacity-50 disabled:cursor-not-allowed transition-colors flex items-center justify-center gap-2"
              >
                @if (loading()) {
                  <svg class="w-4 h-4 animate-spin" fill="none" viewBox="0 0 24 24">
                    <circle class="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4"></circle>
                    <path class="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4z"></path>
                  </svg>
                }
                Reset Password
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

    @if (showPolicyModal()) {
      <app-password-policy-modal [password]="newPassword" (closed)="showPolicyModal.set(false)">
      </app-password-policy-modal>
    }
  `
})
export class ResetPasswordComponent implements OnInit {
  email = '';
  isEmailPrePopulated = false;
  otp = '';
  newPassword = '';
  confirmPassword = '';
  loading = signal(false);
  error = signal('');
  showPolicyModal = signal(false);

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

  isPasswordValid(pass: string): boolean {
    return isPasswordValid(pass);
  }

  onSubmit(): void {
    if (this.newPassword !== this.confirmPassword) {
      this.error.set('Passwords do not match.');
      return;
    }

    this.loading.set(true);
    this.error.set('');

    this.authService.resetPassword({
      email: this.email,
      otp: this.otp,
      newPassword: this.newPassword
    }).subscribe({
      next: () => {
        this.loading.set(false);
        this.toastService.success('Password reset successfully. Please log in.');
        this.router.navigate(['/login']);
      },
      error: (err) => {
        this.error.set(err.error?.message || 'Invalid or expired verification code.');
        this.loading.set(false);
      }
    });
  }
}
