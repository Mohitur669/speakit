import { Component, inject, signal, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';
import { NavbarComponent } from '../../../shared/components/navbar/navbar.component';
import { ToastService } from '../../../core/services/toast.service';

@Component({
  selector: 'app-security-verify',
  standalone: true,
  imports: [CommonModule, FormsModule, NavbarComponent],
  template: `
    <div class="min-h-screen bg-[var(--m-sheet)] text-[var(--m-ink)] flex flex-col font-sans antialiased">
      <app-navbar mode="studio"></app-navbar>

      <div class="flex-1 flex items-center justify-center p-4 sm:p-8">
        <div class="w-full max-w-[420px] bg-[var(--m-card)] rounded-[8px] border border-[var(--m-border)] p-[28px] flex flex-col gap-[18px]">
          <div class="flex flex-col gap-1.5">
            <h2 class="font-display text-[22px] font-bold text-[var(--m-ink)] leading-tight">Security Verification</h2>
            <p class="text-[13px]/[20px] text-[var(--m-muted)]">
              Enter your current password and the 6-digit OTP sent to verify profile or email updates.
            </p>
          </div>

          <form (submit)="onSubmit()" class="flex flex-col gap-[18px]">
            <div class="flex flex-col gap-1.5">
              <label for="sec-current-pass" class="text-[12px] font-semibold text-[var(--m-muted)]">
                Current Password
              </label>
              <div class="relative">
                <input
                  id="sec-current-pass"
                  [(ngModel)]="currentPassword"
                  name="currentPassword"
                  [type]="showPass ? 'text' : 'password'"
                  autocomplete="current-password"
                  required
                  placeholder="Enter current password"
                  class="w-full h-[42px] pl-[14px] pr-11 rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] text-[14px] text-[var(--m-ink)] placeholder-[var(--m-muted)] focus:outline-none focus:ring-2 focus:ring-[var(--m-halo)] focus:border-[var(--m-border-cobalt)] transition-colors"
                />
                <button
                  type="button"
                  (click)="showPass = !showPass"
                  [attr.aria-label]="showPass ? 'Hide password' : 'Show password'"
                  class="absolute right-1 top-1/2 -translate-y-1/2 w-9 h-9 flex items-center justify-center text-[var(--m-muted)] hover:text-[var(--m-ink)]"
                >
                  <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                    @if (!showPass) {
                      <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M15 12a3 3 0 11-6 0 3 3 0 016 0z M2.458 12C3.732 7.943 7.523 5 12 5c4.478 0 8.268 2.943 9.542 7-1.274 4.057-5.064 7-9.542 7-4.477 0-8.268-2.943-9.542-7z"></path>
                    }
                    @if (showPass) {
                      <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M13.875 18.825A10.05 10.05 0 0112 19c-4.478 0-8.268-2.943-9.543-7a9.97 9.97 0 011.563-3.029m5.858.908a3 3 0 114.243 4.243M9.878 9.878l4.242 4.242M9.88 9.88l-3.29-3.29m7.532 7.532l3.29 3.29M3 3l18 18"></path>
                    }
                  </svg>
                </button>
              </div>
            </div>

            <div class="flex flex-col gap-1.5">
              <label for="sec-otp" class="text-[12px] font-semibold text-[var(--m-muted)]">
                Verification Code
              </label>
              <input
                id="sec-otp"
                [(ngModel)]="otp"
                name="otp"
                type="text"
                inputmode="numeric"
                autocomplete="one-time-code"
                required
                placeholder="Enter 6-digit OTP"
                class="w-full h-[42px] px-[14px] rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] text-[16px] font-display font-semibold tracking-[0.25em] text-[var(--m-ink)] placeholder:font-sans placeholder:text-[14px] placeholder:font-normal placeholder:tracking-normal placeholder-[var(--m-muted)] focus:outline-none focus:ring-2 focus:ring-[var(--m-halo)] focus:border-[var(--m-border-cobalt)] transition-colors tabular-nums"
              />
            </div>

            @if (error()) {
              <div role="alert" class="p-3 rounded-[6px] bg-[var(--m-tint-danger)] border border-[var(--m-border-danger)] text-[var(--m-danger-text)] text-sm">
                {{ error() }}
              </div>
            }

            <div class="flex gap-[10px] pt-1">
              <button
                type="button"
                (click)="goBack()"
                class="flex-1 h-[42px] px-[18px] rounded-[6px] bg-[var(--m-card)] border border-[var(--m-border)] text-[14px] font-medium text-[var(--m-ink)] hover:bg-[var(--m-control)] transition-colors"
              >
                Discard Updates
              </button>
              <button
                type="submit"
                [disabled]="loading() || !currentPassword || !otp"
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
        </div>
      </div>
    </div>
  `
})
export class SecurityVerifyComponent implements OnInit {
  currentPassword = '';
  otp = '';
  showPass = false;
  loading = signal(false);
  error = signal('');

  private pendingData: any = null;

  private router = inject(Router);
  private authService = inject(AuthService);
  private toastService = inject(ToastService);

  ngOnInit() {
    const navigation = this.router.getCurrentNavigation();
    if (navigation?.extras?.state) {
      this.pendingData = navigation.extras.state;
    } else {
      this.pendingData = history.state;
    }

    if (!this.pendingData || !this.pendingData.profileData) {
      this.router.navigate(['/settings/profile']);
      return;
    }
  }

  goBack() {
    this.router.navigate(['/settings/profile']);
  }

  onSubmit() {
    if (!this.currentPassword || !this.otp) return;

    this.loading.set(true);
    this.error.set('');

    const request = {
      username: this.pendingData.profileData.username,
      email: this.pendingData.profileData.email,
      phoneNumber: this.pendingData.profileData.phoneNumber,
      currentPassword: this.currentPassword,
      otp: this.otp,
    };

    this.authService.updateProfile(request).subscribe({
      next: (res) => {
        this.loading.set(false);
        this.toastService.success('Profile updated successfully.');
        this.router.navigate(['/settings/profile']);
      },
      error: (err) => {
        this.error.set(
          err.error?.message || 'Incorrect password, OTP, or failed to update profile.'
        );
        this.loading.set(false);
      },
    });
  }
}
