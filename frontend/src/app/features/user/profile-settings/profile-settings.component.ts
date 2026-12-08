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
    <div class="min-h-screen bg-primary-50 dark:bg-primary-950">
      <app-navbar></app-navbar>

      <div class="max-w-lg mx-auto px-4 py-12">
        <!-- Header -->
        <div class="mb-8 flex items-start justify-between">
          <div>
            <h1 class="text-3xl font-bold text-primary-900 dark:text-white mb-2">
              Profile Settings
            </h1>
            <p class="text-primary-500 dark:text-primary-400">
              Update your account details and security preferences.
            </p>
          </div>
          <a
            routerLink="/tts"
            aria-label="Back to Studio"
            class="min-w-[44px] min-h-[44px] inline-flex items-center justify-center p-2 -mt-2 rounded-xl text-primary-400 hover:text-primary-600 dark:hover:text-primary-200 hover:bg-white dark:hover:bg-primary-900 border border-transparent hover:border-primary-200 dark:hover:border-primary-700 transition-colors shadow-sm"
            title="Back to Studio"
          >
            <svg class="w-6 h-6" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path
                stroke-linecap="round"
                stroke-linejoin="round"
                stroke-width="2"
                d="M6 18L18 6M6 6l12 12"
              ></path>
            </svg>
          </a>
        </div>

        <div
          class="bg-white dark:bg-primary-900 rounded-2xl border border-primary-200 dark:border-primary-700 shadow-xl overflow-hidden"
        >
          <div class="p-8">
            <form (submit)="onSubmit()" class="space-y-8">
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
                  class="p-4 rounded-xl bg-red-50 dark:bg-red-900/30 border border-red-200 dark:border-red-800 text-red-600 dark:text-red-400 text-sm motion-safe:animate-fade-in"
                >
                  {{ error() }}
                </div>
              }

              <div
                class="flex items-center justify-end gap-4 pt-4 border-t border-primary-100 dark:border-primary-800"
              >
                <a
                  routerLink="/tts"
                  class="inline-flex items-center justify-center min-h-[44px] px-6 py-3 rounded-xl bg-primary-100 dark:bg-primary-800 text-primary-700 dark:text-primary-200 font-bold hover:bg-primary-200 dark:hover:bg-primary-700 transition-colors active:scale-95 shadow-sm"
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
                  class="min-h-[44px] px-8 py-3 rounded-xl bg-[#6366F1] hover:bg-[#4F46E5] disabled:opacity-50 disabled:cursor-not-allowed text-white font-bold shadow-sm transition-colors active:scale-95"
                >
                  Proceed
                </button>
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
