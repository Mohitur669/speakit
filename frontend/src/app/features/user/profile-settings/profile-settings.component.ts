import { Component, inject, signal, OnInit, OnDestroy } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';
import { NavbarComponent } from '../../../shared/components/navbar/navbar.component';
import { Country } from '../../../shared/models/country.model';
import { isPasswordValid, createAvailabilityState } from '../../../shared';
import { ProfileFormComponent } from './components/profile-form/profile-form.component';
import { PasswordFormComponent } from './components/password-form/password-form.component';
import { PasswordPolicyModalComponent } from '../../../shared/components/password-policy-modal/password-policy-modal.component';
import { ToastService } from '../../../core/services/toast.service';

@Component({
  selector: 'app-profile-settings',
  standalone: true,
  imports: [
    FormsModule,
    RouterLink,
    NavbarComponent,
    ProfileFormComponent,
    // PasswordFormComponent,
    // PasswordPolicyModalComponent,
  ],
  template: `
    <div class="min-h-screen bg-[var(--m-sheet)] text-[var(--m-ink)] flex flex-col font-sans antialiased">
      <app-navbar mode="studio"></app-navbar>

      <div class="max-w-[1440px] w-full mx-auto px-4 sm:px-8 lg:px-[72px] py-8 md:py-9 flex flex-col gap-6">
        <!-- Header -->
        <div class="flex flex-col gap-1.5">
          <h1 class="font-display text-[28px] sm:text-[32px] font-bold tracking-[-0.8px] text-[var(--m-ink)]">
            Profile Settings
          </h1>
          <p class="text-[15px] text-[var(--m-muted)]">
            Manage your profile details, security credentials, and verified contact settings.
          </p>
        </div>

        <!-- 4-Tab Account Subnav -->
        <nav aria-label="Account Navigation" class="flex overflow-x-auto border-b border-[var(--m-border)] gap-7">
          <a
            routerLink="/settings/history"
            class="pb-3 min-h-[42px] inline-flex items-center text-[14px] font-medium text-[var(--m-muted)] hover:text-[var(--m-ink)] border-b-2 border-transparent -mb-px whitespace-nowrap transition-colors"
          >
            Activity History
          </a>
          <a
            routerLink="/settings/plan"
            class="pb-3 min-h-[42px] inline-flex items-center text-[14px] font-medium text-[var(--m-muted)] hover:text-[var(--m-ink)] border-b-2 border-transparent -mb-px whitespace-nowrap transition-colors"
          >
            Billing and Plans
          </a>
          <a
            routerLink="/settings/payments"
            class="pb-3 min-h-[42px] inline-flex items-center text-[14px] font-medium text-[var(--m-muted)] hover:text-[var(--m-ink)] border-b-2 border-transparent -mb-px whitespace-nowrap transition-colors"
          >
            Payment History
          </a>
          <a
            routerLink="/settings/profile"
            class="pb-3 min-h-[42px] inline-flex items-center text-[14px] font-semibold border-b-2 border-[var(--m-cobalt)] text-[var(--m-ink)] -mb-px whitespace-nowrap"
          >
            Profile Settings
          </a>
        </nav>

        <!-- Two-Column Account Overview + Details Form (nzMxy.html) -->
        <div class="flex flex-col lg:flex-row gap-[28px] items-start">
          <!-- Left Identity Card -->
          <div class="w-full lg:w-[380px] shrink-0 flex flex-col gap-4">
            <div class="bg-[var(--m-card)] rounded-[6px] border border-[var(--m-border)] p-6 flex flex-col gap-4">
              <div class="flex items-center gap-4">
                <div class="w-[56px] h-[56px] rounded-full bg-[#111318] text-white font-display font-bold text-[18px] flex items-center justify-center shrink-0">
                  {{ (authService.currentUser() || 'U').slice(0, 2).toUpperCase() }}
                </div>
                <div class="min-w-0">
                  <div class="text-[15px] font-semibold text-[var(--m-ink)] truncate">
                    {{ authService.currentUser() || 'Account' }}
                  </div>
                  <div class="text-[12px] text-[var(--m-muted)] truncate mt-0.5">
                    {{ authService.currentUserEmail() }}
                  </div>
                </div>
              </div>

              <div class="pt-4 border-t border-[var(--m-border)] flex items-center justify-between text-[13px]">
                <span class="text-[var(--m-muted)]">Subscription Tier</span>
                <span class="px-2 py-0.5 rounded-[4px] bg-[var(--m-tint-cobalt)] text-[var(--m-cobalt-text)] text-[11px] font-semibold">
                  {{ authService.currentPlanType() }}
                </span>
              </div>
            </div>
          </div>

          <!-- Right Account Details Card -->
          <div class="flex-1 w-full bg-[var(--m-card)] rounded-[6px] border border-[var(--m-border)] p-[28px]">
            <form (submit)="onSubmit()" class="space-y-6">
              <div>
                <app-profile-form
                  [(username)]="username"
                  [(email)]="email"
                  [(phoneNumber)]="phoneNumber"
                  [(selectedCountry)]="selectedCountry"
                  [usernameTaken]="availability.usernameTaken()"
                  [emailTaken]="availability.emailTaken()"
                  [phoneTaken]="availability.phoneTaken()"
                  [usernameSubject]="availability.usernameSubject"
                  [emailSubject]="availability.emailSubject"
                  [phoneSubject]="availability.phoneSubject"
                >
                </app-profile-form>
              </div>

              @if (error()) {
                <div
                  role="alert"
                  class="p-3.5 rounded-[6px] bg-[var(--m-tint-danger)] border border-[var(--m-border-danger)] text-[var(--m-danger-text)] text-sm motion-safe:animate-fade-in"
                >
                  {{ error() }}
                </div>
              }

              <div
                class="flex flex-wrap items-center justify-between gap-4 pt-4 border-t border-[var(--m-border)]"
              >
                <a
                  routerLink="/settings/profile/password"
                  class="text-[13px] font-semibold text-[var(--m-cobalt-text)] hover:underline"
                >
                  Change Password
                </a>
                <div class="flex items-center gap-[10px]">
                  <a
                    routerLink="/tts"
                    class="inline-flex items-center justify-center h-[40px] px-[18px] rounded-[6px] bg-[var(--m-card)] border border-[var(--m-border)] text-[var(--m-ink)] text-[14px] font-medium hover:bg-[var(--m-control)] transition-colors"
                  >
                    Cancel
                  </a>
                  <button
                    type="submit"
                    [disabled]="
                      loading() ||
                      !username ||
                      !email ||
                      availability.usernameTaken() ||
                      availability.emailTaken() ||
                      (phoneNumber && availability.phoneTaken()) ||
                      !hasChanges()
                    "
                    class="h-[40px] px-[18px] rounded-[6px] bg-[#0F52BA] hover:bg-[#1967D2] disabled:opacity-50 disabled:cursor-not-allowed text-white text-[14px] font-semibold transition-colors cursor-pointer"
                  >
                    Save and Verify
                  </button>
                </div>
              </div>
            </form>
          </div>
        </div>
      </div>
    </div>

    <!--
    @if (showPolicyModal()) {
      <app-password-policy-modal [password]="newPassword" (closed)="showPolicyModal.set(false)">
      </app-password-policy-modal>
    }
    -->
  `,
})
export class ProfileSettingsComponent implements OnInit, OnDestroy {
  username = '';
  email = '';
  phoneNumber = '';
  currentPassword = '';
  newPassword = '';
  confirmPassword = '';

  loading = signal(false);
  error = signal('');
  showPolicyModal = signal(false);

  protected readonly availability = createAvailabilityState();
  selectedCountry!: Country;
  countries = this.availability.countries;

  authService = inject(AuthService);
  private toastService = inject(ToastService);
  private router = inject(Router);

  isPasswordValid(pass: string): boolean {
    return isPasswordValid(pass);
  }

  hasChanges(): boolean {
    const originalUsername = this.authService.currentUser() || '';
    const originalEmail = this.authService.currentUserEmail() || '';
    const originalPhone = this.authService.currentUserPhone() || '';
    const currentPhone = this.phoneNumber && this.phoneNumber.trim().length > 0
      ? (this.selectedCountry ? this.selectedCountry.code + this.phoneNumber.trim() : this.phoneNumber.trim())
      : '';
    return this.username !== originalUsername || this.email !== originalEmail || currentPhone !== originalPhone;
  }

  ngOnInit(): void {
    if (!this.authService.isLoggedIn()) {
      this.router.navigate(['/login']);
      return;
    }

    if (this.authService.currentUserPendingEmail()) {
      this.router.navigate(['/settings/profile/verify']);
      return;
    }

    this.username = this.authService.currentUser() || '';
    this.email = this.authService.currentUserEmail() || '';
    const rawPhone = this.authService.currentUserPhone() || '';

    this.selectedCountry = this.countries[0]; // Force India
    if (rawPhone.startsWith(this.selectedCountry.code)) {
      this.phoneNumber = rawPhone.substring(this.selectedCountry.code.length);
    } else {
      this.phoneNumber = rawPhone;
    }

    this.availability.connect(this.authService, () => this.selectedCountry.code, {
      username: this.username,
      email: this.email,
      phone: rawPhone,
    });
  }

  ngOnDestroy(): void {
    this.availability.destroy();
  }

  onSubmit(): void {
    this.loading.set(true);
    this.error.set('');

    const fullPhone = this.phoneNumber && this.phoneNumber.trim().length > 0
      ? (this.selectedCountry ? this.selectedCountry.code + this.phoneNumber.trim() : this.phoneNumber.trim())
      : null;

    const request = {
      username: this.username,
      email: this.email,
      phoneNumber: fullPhone,
    };

    this.authService.requestProfileUpdate().subscribe({
      next: () => {
        this.loading.set(false);
        this.toastService.info('Verification code sent to your current email.');
        this.router.navigate(['/settings/profile/security-verify'], {
          state: { 
            action: 'confirm_profile',
            profileData: request
          }
        });
      },
      error: (err) => {
        this.error.set(
          err.error?.message || 'Failed to initiate profile update. Please try again.',
        );
        this.loading.set(false);
      },
    });
  }
}
