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
    <div class="min-h-screen bg-primary-50 dark:bg-primary-950">
      <app-navbar></app-navbar>

      <div class="flex items-center justify-center px-4 py-16">
        <div class="w-full max-w-md motion-safe:animate-fade-in">
          <div class="bg-white dark:bg-primary-900 rounded-2xl border border-primary-200 dark:border-primary-700 shadow-xl overflow-hidden">
            <div class="p-8 pb-0">
              <h1 class="text-2xl font-bold text-primary-900 dark:text-white mb-2">Reset Password</h1>
              <p class="text-primary-600 dark:text-primary-400 text-sm">
                Enter your reset code and choose a new secure password.
              </p>
            </div>

            <div class="p-8">
              <form (submit)="onSubmit()" class="space-y-5">
                <div>
                  <label for="reset-email" class="block text-sm font-medium text-primary-700 dark:text-primary-300 mb-2">Email Address</label>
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
                    class="w-full min-h-[44px] px-4 py-3 rounded-xl bg-primary-50 dark:bg-primary-800 border border-primary-200 dark:border-primary-700 text-primary-900 dark:text-white placeholder-primary-400 focus:outline-none focus:ring-2 focus:ring-[#6366F1]/50 focus:border-[#6366F1] transition-colors lowercase"
                  />
                </div>

                <div>
                  <span class="block text-sm font-medium text-primary-700 dark:text-primary-300 mb-2">Verification Code</span>
                  <app-otp-input
                    [disabled]="loading()"
                    [hasError]="!!error()"
                    (valueChange)="otp = $event"
                  ></app-otp-input>
                </div>

                <div>
                  <div class="flex justify-between items-center mb-2">
                    <label for="reset-new-password" class="block text-sm font-medium text-primary-700 dark:text-primary-300">New Password</label>
                    <button
                      type="button"
                      (click)="showPolicyModal.set(true)"
                      class="text-xs text-[#6366F1] dark:text-indigo-400 font-semibold hover:underline"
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
                    class="w-full min-h-[44px] px-4 py-3 rounded-xl bg-primary-50 dark:bg-primary-800 border border-primary-200 dark:border-primary-700 text-primary-900 dark:text-white placeholder-primary-400 focus:outline-none focus:ring-2 focus:ring-[#6366F1]/50 focus:border-[#6366F1] transition-colors"
                  />
                </div>

                <div>
                  <label for="reset-confirm-password" class="block text-sm font-medium text-primary-700 dark:text-primary-300 mb-2">Confirm New Password</label>
                  <input
                    id="reset-confirm-password"
                    [(ngModel)]="confirmPassword"
                    name="confirmPassword"
                    type="password"
                    autocomplete="new-password"
                    required
                    placeholder="••••••••"
                    class="w-full min-h-[44px] px-4 py-3 rounded-xl bg-primary-50 dark:bg-primary-800 border border-primary-200 dark:border-primary-700 text-primary-900 dark:text-white placeholder-primary-400 focus:outline-none focus:ring-2 focus:ring-[#6366F1]/50 focus:border-[#6366F1] transition-colors"
                  />
                </div>

                <app-password-requirements
                  [password]="newPassword"
                  [confirmPassword]="confirmPassword"
                ></app-password-requirements>

                @if (error()) {
                  <div role="alert" class="p-4 rounded-xl bg-red-50 dark:bg-red-900/20 border border-red-200 dark:border-red-800/30">
                    <p class="text-sm text-red-600 dark:text-red-400">{{ error() }}</p>
                  </div>
                }

                <button
                  type="submit"
                  [disabled]="loading() || !email || otp.length < 6 || !newPassword || newPassword !== confirmPassword || !isPasswordValid(newPassword)"
                  class="w-full min-h-[44px] py-3 px-6 rounded-xl font-semibold text-white bg-[#6366F1] hover:bg-[#4F46E5] disabled:opacity-50 disabled:cursor-not-allowed transition-colors shadow-sm active:scale-[0.98] flex items-center justify-center gap-2"
                >
                  @if (loading()) {
                    <svg class="w-5 h-5 animate-spin" fill="none" viewBox="0 0 24 24">
                      <circle class="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4"></circle>
                      <path class="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4z"></path>
                    </svg>
                  }
                  Reset Password
                </button>
              </form>

              <div class="mt-6 text-center">
                <a routerLink="/login" class="inline-flex items-center min-h-[44px] px-3 text-sm text-[#6366F1] dark:text-indigo-400 font-semibold hover:underline transition-colors">
                  Back to Sign in
                </a>
              </div>
            </div>
          </div>
        </div>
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
