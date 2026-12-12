import { Component, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';
import { ToastService } from '../../../core/services/toast.service';
import { NavbarComponent } from '../../../shared/components/navbar/navbar.component';
import { PasswordRequirementsComponent, isPasswordValid } from '../../../shared';
import { PasswordPolicyModalComponent } from '../../../shared/components/password-policy-modal/password-policy-modal.component';

@Component({
  selector: 'app-change-password',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    RouterLink,
    NavbarComponent,
    PasswordRequirementsComponent,
    PasswordPolicyModalComponent
  ],
  template: `
    <div class="min-h-screen bg-[var(--m-sheet)] text-[var(--m-ink)] flex flex-col font-sans antialiased">
      <app-navbar mode="studio"></app-navbar>

      <div class="flex-1 flex items-center justify-center p-4 sm:p-8">
        <div class="w-full max-w-[420px] bg-[var(--m-card)] rounded-[8px] border border-[var(--m-border)] p-[28px] flex flex-col gap-[18px]">
          <div class="flex flex-col gap-1.5">
            <h1 class="font-display text-[22px] font-bold text-[var(--m-ink)] leading-tight">
              Change Password
            </h1>
            <p class="text-[13px] text-[var(--m-muted)]">
              Choose a new secure password meeting all policy rules.
            </p>
          </div>

          <form (submit)="onSubmit()" class="flex flex-col gap-[18px]">
            <div class="flex flex-col gap-1.5">
              <label for="cp-current-pass" class="text-[12px] font-semibold text-[var(--m-muted)]">Current Password</label>
              <div class="relative">
                <input
                  id="cp-current-pass"
                  [(ngModel)]="currentPassword"
                  name="currentPassword"
                  [type]="showCurrPass ? 'text' : 'password'"
                  autocomplete="current-password"
                  required
                  placeholder="Enter current password"
                  class="w-full h-[42px] pl-[14px] pr-11 rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] text-[14px] text-[var(--m-ink)] placeholder-[var(--m-muted)] focus:outline-none focus:ring-2 focus:ring-[var(--m-halo)] focus:border-[var(--m-border-cobalt)] transition-colors"
                />
                <button
                  type="button"
                  (click)="showCurrPass = !showCurrPass"
                  [attr.aria-label]="showCurrPass ? 'Hide current password' : 'Show current password'"
                  class="absolute right-1 top-1/2 -translate-y-1/2 w-9 h-9 flex items-center justify-center text-[var(--m-muted)] hover:text-[var(--m-ink)]"
                >
                  <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                    @if (!showCurrPass) {
                      <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M15 12a3 3 0 11-6 0 3 3 0 016 0z M2.458 12C3.732 7.943 7.523 5 12 5c4.478 0 8.268 2.943 9.542 7-1.274 4.057-5.064 7-9.542 7-4.477 0-8.268-2.943-9.542-7z"></path>
                    }
                    @if (showCurrPass) {
                      <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M13.875 18.825A10.05 10.05 0 0112 19c-4.478 0-8.268-2.943-9.543-7a9.97 9.97 0 011.563-3.029m5.858.908a3 3 0 114.243 4.243M9.878 9.878l4.242 4.242M9.88 9.88l-3.29-3.29m7.532 7.532l3.29 3.29M3 3l18 18"></path>
                    }
                  </svg>
                </button>
              </div>
            </div>

            <div class="flex flex-col gap-1.5">
              <div class="flex items-center justify-between">
                <label for="cp-new-pass" class="text-[12px] font-semibold text-[var(--m-muted)]">New Password</label>
                <button
                  type="button"
                  (click)="showPolicyModal.set(true)"
                  class="text-[12px] font-semibold text-[var(--m-cobalt-text)] hover:underline"
                >
                  Password Policy
                </button>
              </div>
              <div class="relative">
                <input
                  id="cp-new-pass"
                  [(ngModel)]="newPassword"
                  name="newPassword"
                  [type]="showNewPass ? 'text' : 'password'"
                  autocomplete="new-password"
                  placeholder="Enter your new password"
                  class="w-full h-[42px] pl-[14px] pr-11 rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] text-[14px] text-[var(--m-ink)] placeholder-[var(--m-muted)] focus:outline-none focus:ring-2 focus:ring-[var(--m-halo)] focus:border-[var(--m-border-cobalt)] transition-colors"
                />
                <button
                  type="button"
                  (click)="showNewPass = !showNewPass"
                  [attr.aria-label]="showNewPass ? 'Hide new password' : 'Show new password'"
                  class="absolute right-1 top-1/2 -translate-y-1/2 w-9 h-9 flex items-center justify-center text-[var(--m-muted)] hover:text-[var(--m-ink)]"
                >
                  <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                    <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M15 12a3 3 0 11-6 0 3 3 0 016 0z M2.458 12C3.732 7.943 7.523 5 12 5c4.478 0 8.268 2.943 9.542 7-1.274 4.057-5.064 7-9.542 7-4.477 0-8.268-2.943-9.542-7z"></path>
                  </svg>
                </button>
              </div>
            </div>

            <div class="flex flex-col gap-1.5">
              <label for="cp-confirm-pass" class="text-[12px] font-semibold text-[var(--m-muted)]">Confirm New Password</label>
              <div class="relative">
                <input
                  id="cp-confirm-pass"
                  [(ngModel)]="confirmPassword"
                  name="confirmPassword"
                  [type]="showConfirmPass ? 'text' : 'password'"
                  autocomplete="new-password"
                  placeholder="Confirm your new password"
                  class="w-full h-[42px] pl-[14px] pr-11 rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] text-[14px] text-[var(--m-ink)] placeholder-[var(--m-muted)] focus:outline-none focus:ring-2 focus:ring-[var(--m-halo)] focus:border-[var(--m-border-cobalt)] transition-colors"
                />
                <button
                  type="button"
                  (click)="showConfirmPass = !showConfirmPass"
                  [attr.aria-label]="showConfirmPass ? 'Hide confirm password' : 'Show confirm password'"
                  class="absolute right-1 top-1/2 -translate-y-1/2 w-9 h-9 flex items-center justify-center text-[var(--m-muted)] hover:text-[var(--m-ink)]"
                >
                  <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                    <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M15 12a3 3 0 11-6 0 3 3 0 016 0z M2.458 12C3.732 7.943 7.523 5 12 5c4.478 0 8.268 2.943 9.542 7-1.274 4.057-5.064 7-9.542 7-4.477 0-8.268-2.943-9.542-7z"></path>
                  </svg>
                </button>
              </div>
            </div>

            <app-password-requirements
              [password]="newPassword"
              [confirmPassword]="confirmPassword"
            ></app-password-requirements>

            @if (error()) {
              <div role="alert" class="p-3 rounded-[6px] bg-[var(--m-tint-danger)] border border-[var(--m-border-danger)] text-[var(--m-danger-text)] text-sm">
                {{ error() }}
              </div>
            }

            <div class="flex items-center gap-[10px] pt-1">
              <a
                routerLink="/settings/profile"
                class="flex-1 inline-flex items-center justify-center h-[42px] px-[18px] rounded-[6px] bg-[var(--m-card)] border border-[var(--m-border)] text-[14px] font-medium text-[var(--m-ink)] hover:bg-[var(--m-control)] transition-colors"
              >
                Cancel
              </a>
              <button
                type="submit"
                [disabled]="loading() || !currentPassword || !newPassword || !isPasswordValid(newPassword) || newPassword !== confirmPassword"
                class="flex-1 h-[42px] px-[18px] rounded-[6px] bg-[#0F52BA] hover:bg-[#1967D2] disabled:opacity-50 disabled:cursor-not-allowed text-white text-[14px] font-semibold transition-colors flex items-center justify-center gap-2 cursor-pointer"
              >
                @if (loading()) {
                  <svg class="w-4 h-4 animate-spin" fill="none" viewBox="0 0 24 24">
                    <circle class="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4"></circle>
                    <path class="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4z"></path>
                  </svg>
                }
                Update Password
              </button>
            </div>
          </form>
        </div>
      </div>
    </div>

    @if (showPolicyModal()) {
      <app-password-policy-modal [password]="newPassword" (closed)="showPolicyModal.set(false)"></app-password-policy-modal>
    }
  `
})
export class ChangePasswordPageComponent {
  currentPassword = '';
  newPassword = '';
  confirmPassword = '';
  showCurrPass = false;
  showNewPass = false;
  showConfirmPass = false;
  showPolicyModal = signal(false);
  loading = signal(false);
  error = signal('');

  private router = inject(Router);
  private authService = inject(AuthService);
  private toastService = inject(ToastService);

  isPasswordValid(pass: string): boolean {
    return isPasswordValid(pass);
  }

  onSubmit() {
    if (!this.currentPassword || !this.newPassword || !this.isPasswordValid(this.newPassword) || this.newPassword !== this.confirmPassword) {
      return;
    }
    
    this.loading.set(true);
    this.error.set('');

    const request = {
      currentPassword: this.currentPassword,
      newPassword: this.newPassword,
    };

    this.authService.changePassword(request).subscribe({
      next: () => {
        this.loading.set(false);
        this.router.navigate(['/settings/profile']);
      },
      error: (err) => {
        this.error.set(
          err.error?.message || 'Incorrect current password or failed to change password.'
        );
        this.loading.set(false);
      },
    });
  }
}
