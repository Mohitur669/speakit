import { Component, inject, signal, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, ActivatedRoute } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';
import { NavbarComponent } from '../../../shared/components/navbar/navbar.component';
import { PasswordFieldGroupComponent } from './components/password-field-group/password-field-group.component';
import { PasswordPolicyModalComponent } from '../../../shared/components/password-policy-modal/password-policy-modal.component';
import { isPasswordValid } from '../../../shared';

@Component({
  selector: 'app-signup-password',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    NavbarComponent,
    PasswordFieldGroupComponent,
    PasswordPolicyModalComponent,
  ],
  template: `
    <div class="min-h-screen bg-[var(--m-bg)] text-[var(--m-ink)] flex flex-col">
      <app-navbar mode="public"></app-navbar>

      <div class="flex-1 flex flex-col lg:flex-row">
        <!-- Studio Context Panel (540px per .pen zakPa) -->
        <aside
          class="hidden lg:flex w-[540px] shrink-0 bg-[#111318] p-[56px] flex-col justify-center items-start"
          aria-label="Password security context"
        >
          <div class="w-full flex flex-col gap-[28px]">
            <div class="inline-flex items-center gap-[10px] w-fit">
              <span class="w-2 h-2 rounded-full bg-[#0D9468]" aria-hidden="true"></span>
              <span class="text-[13px] font-medium text-white">Step 2 of 2: Account security</span>
            </div>
            <div class="flex flex-col gap-[14px]">
              <h2 class="font-display text-[34px] leading-[41px] font-bold text-white">
                Lock in strong account credentials.
              </h2>
              <p class="text-[15px] leading-[23px] text-[#A3ACB9]">
                Passwords require at least 8 characters including uppercase, lowercase, digits, and special characters enforced by Password Policy.
              </p>
            </div>
          </div>
        </aside>

        <!-- Form Pane -->
        <main class="flex-1 flex items-center justify-center px-4 sm:px-8 lg:px-16 py-8 bg-[var(--m-bg)]">
          <div class="w-full max-w-[440px] motion-safe:animate-fade-in">
            <div class="flex items-center gap-2 mb-5">
              <span class="w-11 h-[3px] rounded-full bg-[var(--m-cobalt)]"></span>
              <span class="w-11 h-[3px] rounded-full bg-[var(--m-cobalt)]"></span>
              <span class="text-xs font-semibold text-[var(--m-ink)] ml-1.5">Step 2 of 2</span>
            </div>
            <div class="mb-6 flex items-center gap-3">
              <button
                type="button"
                (click)="goBack()"
                aria-label="Back to previous step"
                class="w-9 h-9 inline-flex items-center justify-center rounded-[6px] border border-[var(--m-border)] bg-[var(--m-control)] text-[var(--m-muted)] hover:text-[var(--m-ink)] transition-colors"
                title="Back to previous step"
              >
                <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M10 19l-7-7m0 0l7-7m-7 7h18"></path>
                </svg>
              </button>
              <div>
                <h1 class="font-display text-[28px] font-bold text-[var(--m-ink)] mb-0.5">
                  Secure your account
                </h1>
                <p class="text-[15px] text-[var(--m-muted)]">
                  Choose a strong password
                </p>
              </div>
            </div>

            <form (submit)="onSubmit()" class="space-y-5">
              <div>
                <app-password-field-group
                  [(password)]="password"
                  [(confirmPassword)]="confirmPassword"
                  (showPolicyModal)="showPolicyModal.set($event)"
                >
                </app-password-field-group>
              </div>

              @if (error()) {
                <div
                  role="alert"
                  class="p-3 rounded-[6px] bg-[var(--m-tint-danger)] border border-[var(--m-border-danger)] text-[var(--m-danger-text)] text-sm motion-safe:animate-fade-in"
                >
                  {{ error() }}
                </div>
              }

              <button
                type="submit"
                [disabled]="
                  loading() ||
                  !isPasswordValid(password) ||
                  password !== confirmPassword
                "
                class="w-full min-h-[44px] py-2.5 px-6 rounded-[6px] font-semibold text-sm text-white bg-[var(--m-cobalt)] hover:bg-[var(--m-cobalt-hover)] disabled:opacity-50 disabled:cursor-not-allowed transition-colors flex items-center justify-center gap-2"
              >
                @if (loading()) {
                  <svg class="w-4 h-4 animate-spin" fill="none" viewBox="0 0 24 24">
                    <circle
                      class="opacity-25"
                      cx="12"
                      cy="12"
                      r="10"
                      stroke="currentColor"
                      stroke-width="4"
                    ></circle>
                    <path
                      class="opacity-75"
                      fill="currentColor"
                      d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4z"
                    ></path>
                  </svg>
                }
                {{ loading() ? 'Creating account...' : 'Create Account' }}
              </button>
            </form>
          </div>
        </main>
      </div>
    </div>

    @if (showPolicyModal()) {
      <app-password-policy-modal [password]="password" (closed)="showPolicyModal.set(false)">
      </app-password-policy-modal>
    }
  `
})
export class SignupPasswordComponent implements OnInit {
  password = '';
  confirmPassword = '';
  showPolicyModal = signal(false);
  loading = signal(false);
  error = signal('');

  private router = inject(Router);
  private authService = inject(AuthService);

  private registrationData: any;

  isPasswordValid(pass: string): boolean {
    return isPasswordValid(pass);
  }

  ngOnInit() {
    // Get state passed from step 1
    const navigation = this.router.getCurrentNavigation();
    if (navigation?.extras?.state) {
      this.registrationData = navigation.extras.state;
    } else {
      // Fallback to history state
      this.registrationData = history.state;
    }

    if (!this.registrationData || !this.registrationData.username) {
      // Missing data, redirect back to step 1
      this.router.navigate(['/signup']);
    }
  }

  goBack() {
    this.router.navigate(['/signup'], { state: this.registrationData });
  }

  onSubmit() {
    if (!this.isPasswordValid(this.password) || this.password !== this.confirmPassword) return;

    this.loading.set(true);
    this.error.set('');

    this.authService
      .register({
        username: this.registrationData.username,
        email: this.registrationData.email,
        phoneNumber: this.registrationData.phoneNumber ? this.registrationData.phoneNumber : null,
        password: this.password,
      })
      .subscribe({
        next: () => {
          this.router.navigate(['/verify-email'], { 
            queryParams: { email: this.registrationData.email, username: this.registrationData.username } 
          });
        },
        error: () => {
          this.error.set(
            'Unable to create account. Please try again.',
          );
          this.loading.set(false);
        },
      });
  }
}
