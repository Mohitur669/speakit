import { Component, inject, signal, OnInit, OnDestroy } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';
import { NavbarComponent } from '../../../shared/components/navbar/navbar.component';
import { Country } from '../../../shared/models/country.model';
import { isPasswordValid, createAvailabilityState } from '../../../shared';
import { ProfileFormComponent } from './components/profile-form/profile-form.component';
import { AvatarCropModalComponent } from './components/avatar-crop-modal/avatar-crop-modal.component';
import { PasswordFormComponent } from './components/password-form/password-form.component';
import { PasswordPolicyModalComponent } from '../../../shared/components/password-policy-modal/password-policy-modal.component';
import { ToastService } from '../../../core/services/toast.service';
import { formatPlanName } from '../../../shared/utils/plan.utils';

@Component({
  selector: 'app-profile-settings',
  standalone: true,
  imports: [
    FormsModule,
    RouterLink,
    NavbarComponent,
    ProfileFormComponent,
    AvatarCropModalComponent,
    // PasswordFormComponent,
    // PasswordPolicyModalComponent,
  ],
  template: `
    <div class="min-h-screen bg-[var(--m-sheet)] text-[var(--m-ink)] flex flex-col font-sans antialiased">
      <app-navbar mode="studio"></app-navbar>

      <div class="max-w-[1440px] w-full mx-auto px-4 sm:px-8 lg:px-[72px] py-8 md:py-9 flex flex-col gap-[22px]">
        <!-- Header -->
        <div class="flex flex-col gap-[6px]">
          <h1 class="font-display text-[28px] sm:text-[32px] font-bold tracking-[-0.8px] text-[var(--m-ink)]">
            Profile Settings
          </h1>
          <p class="text-[15px] text-[var(--m-muted)]">
            Manage your profile details, display photo, password settings, and account removal.
          </p>
        </div>

        <!-- 4-Tab Account Subnav -->
        <nav aria-label="Account Navigation" class="flex overflow-x-auto overflow-y-hidden border-b border-[var(--m-border)] gap-[28px]">
          <a
            routerLink="/settings/history"
            class="pb-[12px] inline-flex items-center text-[14px] font-medium text-[var(--m-muted)] hover:text-[var(--m-ink)] border-b-2 border-transparent -mb-px whitespace-nowrap transition-colors"
          >
            Activity History
          </a>
          <a
            routerLink="/settings/plan"
            class="pb-[12px] inline-flex items-center text-[14px] font-medium text-[var(--m-muted)] hover:text-[var(--m-ink)] border-b-2 border-transparent -mb-px whitespace-nowrap transition-colors"
          >
            Billing and Plans
          </a>
          <a
            routerLink="/settings/payments"
            class="pb-[12px] inline-flex items-center text-[14px] font-medium text-[var(--m-muted)] hover:text-[var(--m-ink)] border-b-2 border-transparent -mb-px whitespace-nowrap transition-colors"
          >
            Payment History
          </a>
          <a
            routerLink="/settings/profile"
            class="pb-[12px] inline-flex items-center text-[14px] font-semibold border-b-2 border-[var(--m-cobalt)] text-[var(--m-ink)] -mb-px whitespace-nowrap"
          >
            Profile Settings
          </a>
        </nav>

        <!-- Two-Column Account Overview + Details Form -->
        <div class="flex flex-col lg:flex-row gap-[28px] items-stretch">
          <!-- Left Column: Identity + Password & Security + Delete Account (20px gaps) -->
          <div class="w-full lg:w-[380px] shrink-0 flex flex-col gap-[20px]">
            <!-- Profile Identity Card -->
            <div class="bg-[var(--m-card)] rounded-[6px] border border-[var(--m-border)] p-[24px] flex flex-col gap-[16px]">
              <div class="flex items-center gap-[16px]">
                <div class="w-[56px] h-[56px] rounded-full bg-[#111318] text-white font-display font-bold text-[18px] flex items-center justify-center shrink-0 overflow-hidden border border-[var(--m-border)]">
                  @if (!avatarLoadError() && authService.currentUserAvatarUrl(); as avatarUrl) {
                    <img [src]="avatarUrl" alt="Profile avatar" referrerpolicy="no-referrer" (error)="onAvatarImageError(avatarUrl)" class="w-full h-full object-cover" />
                  } @else {
                    <span>{{ (authService.currentUserFullName() || authService.currentUser() || 'U').slice(0, 2).toUpperCase() }}</span>
                  }
                </div>
                <div class="min-w-0">
                  <div class="text-[15px] font-semibold text-[var(--m-ink)] truncate">
                    {{ authService.currentUserFullName() || authService.currentUser() || 'Account' }}
                  </div>
                  <div class="text-[12px] text-[var(--m-muted)] truncate mt-[4px]">
                    @if (avatarQuotaText()) {
                      {{ avatarQuotaText() }}
                    } @else if (authService.avatarDailyLimit() !== null && authService.avatarRemainingChanges() !== null) {
                      {{ authService.avatarRemainingChanges() }} of {{ authService.avatarDailyLimit() }} daily photo uploads left
                    } @else {
                      {{ authService.currentUserEmail() }}
                    }
                  </div>
                </div>
              </div>

              <input
                #avatarFileInput
                type="file"
                accept="image/jpeg,image/png,image/webp"
                class="hidden"
                (change)="onAvatarFileSelected($event)"
              />

              <div class="flex items-center gap-[10px]">
                <button
                  type="button"
                  [disabled]="avatarUploading()"
                  (click)="avatarFileInput.click()"
                  class="inline-flex items-center justify-center h-[36px] px-[18px] rounded-[6px] bg-[var(--m-cobalt)] hover:bg-[var(--m-cobalt-hover)] disabled:opacity-50 text-white text-[13px] font-semibold transition-colors cursor-pointer"
                >
                  {{ avatarUploading() ? 'Uploading…' : 'Update Avatar' }}
                </button>
                <button
                  type="button"
                  [disabled]="avatarUploading() || !authService.currentUserAvatarUrl()"
                  (click)="onDeleteAvatar()"
                  class="inline-flex items-center justify-center h-[36px] px-[18px] rounded-[6px] bg-[var(--m-card)] hover:bg-[var(--m-tint-danger)] disabled:opacity-45 disabled:cursor-not-allowed border border-[var(--m-border)] hover:border-[var(--m-border-danger)] text-[var(--m-danger-text)] text-[13px] font-medium transition-colors cursor-pointer"
                >
                  Delete
                </button>
              </div>
            </div>

            <!-- Delete Account Permanently Card -->
            <div class="bg-[var(--m-card)] rounded-[6px] border border-[var(--m-border-danger)] p-[24px] flex flex-col gap-[12px]">
              <h2 class="font-display text-[16px] font-bold text-[var(--m-danger-text)]">Delete Account Permanently</h2>
              <p class="text-[13px] text-[var(--m-muted)] leading-[20px]">
                Permanently deletes your profile details, saved history, and audio recordings. This action cannot be undone.
              </p>
              <div>
                <button
                  type="button"
                  (click)="openDeleteModal()"
                  class="inline-flex items-center justify-center h-[38px] px-[16px] rounded-[6px] bg-[var(--m-danger-text)] hover:opacity-90 text-white text-[13px] font-semibold transition-opacity cursor-pointer"
                >
                  Delete Account
                </button>
              </div>
            </div>
          </div>

          <!-- Right Account Details Card -->
          <div class="flex-1 w-full bg-[var(--m-card)] rounded-[6px] border border-[var(--m-border)] p-[28px] flex flex-col">
            <form (submit)="onSubmit()" class="flex-1 flex flex-col justify-between gap-[20px]">
              <app-profile-form
                [(fullName)]="fullName"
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
                  class="inline-flex items-center justify-center h-[40px] px-[16px] rounded-[6px] bg-[var(--m-control)] hover:bg-[var(--m-sheet)] border border-[var(--m-border)] text-[var(--m-ink)] text-[13px] font-semibold transition-colors"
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

    @if (pendingCropFile(); as cropFile) {
      <app-avatar-crop-modal
        [imageFile]="cropFile"
        (cropped)="onAvatarCropped($event)"
        (cancelled)="pendingCropFile.set(null)"
      ></app-avatar-crop-modal>
    }

    @if (showDeleteModal()) {
      <div
        role="dialog"
        aria-modal="true"
        aria-labelledby="delete-account-title"
        class="fixed inset-0 z-[200] flex items-center justify-center p-4 bg-[#F0F5FC]/72 dark:bg-[#0A0F17]/76 backdrop-blur-[14px] motion-safe:animate-fade-in"
      >
        <button
          type="button"
          aria-label="Close delete account dialog"
          class="fixed inset-0 z-0 w-full h-full cursor-default"
          (click)="closeDeleteModal()"
        ></button>
        <div class="relative z-10 bg-[var(--m-card)] rounded-[10px] p-5 w-full max-w-[420px] border border-[var(--m-border-danger)] shadow-[0_16px_40px_rgba(0,0,0,0.14)] dark:shadow-[0_16px_40px_rgba(0,0,0,0.5)]">
          <div class="flex items-start justify-between gap-3 mb-2">
            <h3 id="delete-account-title" class="font-display text-[17px] font-bold text-[var(--m-danger-text)]">
              Delete Account Permanently?
            </h3>
            <button
              type="button"
              aria-label="Close dialog"
              (click)="closeDeleteModal()"
              class="inline-flex items-center justify-center w-7 h-7 -mt-1 -mr-1.5 rounded-[6px] text-[var(--m-muted)] hover:text-[var(--m-ink)] hover:bg-[var(--m-control)] transition-colors cursor-pointer"
            >
              <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M6 18L18 6M6 6l12 12"></path>
              </svg>
            </button>
          </div>
          <p class="text-[13px] text-[var(--m-muted)] leading-relaxed mb-4">
            Enter your current password to permanently delete your account. Billing records are retained in anonymized form for statutory compliance.
          </p>
          <form (submit)="confirmDeleteAccount(); $event.preventDefault()" class="space-y-4">
            <div>
              <label for="delete-account-password" class="block text-[12px] font-semibold text-[var(--m-ink)] mb-1.5">
                Current Password
              </label>
              <input
                id="delete-account-password"
                type="password"
                name="deletePassword"
                [(ngModel)]="deletePassword"
                required
                placeholder="Enter your password"
                class="w-full h-[40px] px-3 rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] text-[14px] text-[var(--m-ink)] focus:outline-none focus:border-[var(--m-border-cobalt)]"
              />
            </div>
            @if (deleteError()) {
              <p role="alert" class="text-[12px] font-medium text-[var(--m-danger-text)]">{{ deleteError() }}</p>
            }
            <div class="flex items-center justify-end gap-2.5 pt-1">
              <button
                type="button"
                (click)="closeDeleteModal()"
                [disabled]="deleting()"
                class="h-[38px] px-4 rounded-[6px] bg-[var(--m-control)] hover:bg-[var(--m-sheet)] border border-[var(--m-border)] text-[var(--m-ink)] text-[13px] font-semibold transition-colors cursor-pointer"
              >
                Cancel
              </button>
              <button
                type="submit"
                [disabled]="deleting() || !deletePassword"
                class="h-[38px] px-4 rounded-[6px] bg-[var(--m-danger-text)] hover:opacity-90 disabled:opacity-50 disabled:cursor-not-allowed text-white text-[13px] font-semibold transition-opacity cursor-pointer"
              >
                {{ deleting() ? 'Deleting…' : 'Delete Account' }}
              </button>
            </div>
          </form>
        </div>
      </div>
    }

    <!--
    @if (showPolicyModal()) {
      <app-password-policy-modal [password]="newPassword" (closed)="showPolicyModal.set(false)">
      </app-password-policy-modal>
    }
    -->
  `,
})
export class ProfileSettingsComponent implements OnInit, OnDestroy {
  fullName = '';
  username = '';
  email = '';
  phoneNumber = '';
  currentPassword = '';
  newPassword = '';
  confirmPassword = '';

  loading = signal(false);
  error = signal('');
  showPolicyModal = signal(false);
  showDeleteModal = signal(false);
  deletePassword = '';
  deleteError = signal('');
  deleting = signal(false);
  avatarUploading = signal(false);
  avatarQuotaText = signal('');
  avatarLoadError = signal(false);
  pendingCropFile = signal<File | null>(null);

  protected readonly availability = createAvailabilityState();
  protected readonly formatPlanName = formatPlanName;
  selectedCountry!: Country;
  countries = this.availability.countries;

  authService = inject(AuthService);
  private toastService = inject(ToastService);
  private router = inject(Router);

  isPasswordValid(pass: string): boolean {
    return isPasswordValid(pass);
  }

  hasChanges(): boolean {
    const originalFullName = (this.authService.currentUserFullName() || '').trim();
    const originalUsername = (this.authService.currentUser() || '').trim().toLowerCase();
    const originalEmail = (this.authService.currentUserEmail() || '').trim().toLowerCase();
    const originalPhone = (this.authService.currentUserPhone() || '').trim();
    const currentPhone = this.phoneNumber && this.phoneNumber.trim().length > 0
      ? (this.selectedCountry ? this.selectedCountry.code + this.phoneNumber.trim() : this.phoneNumber.trim())
      : '';
    return (
      this.fullName.trim() !== originalFullName ||
      this.username.trim().toLowerCase() !== originalUsername ||
      this.email.trim().toLowerCase() !== originalEmail ||
      currentPhone !== originalPhone
    );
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

    this.fullName = this.authService.currentUserFullName() || '';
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

    this.authService.refreshStatus().subscribe({
      next: (res) => {
        this.avatarLoadError.set(false);
        if (res.fullName && !this.fullName) {
          this.fullName = res.fullName;
        }
      },
      error: () => {},
    });
  }

  ngOnDestroy(): void {
    this.availability.destroy();
  }

  onSubmit(): void {
    if (!this.hasChanges()) {
      return;
    }
    this.loading.set(true);
    this.error.set('');

    const fullPhone = this.phoneNumber && this.phoneNumber.trim().length > 0
      ? (this.selectedCountry ? this.selectedCountry.code + this.phoneNumber.trim() : this.phoneNumber.trim())
      : '';

    const request = {
      fullName: this.fullName?.trim() || '',
      username: this.username.trim(),
      email: this.email.trim(),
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

  onAvatarImageError(url: string): void {
    console.warn('[Avatar] Failed to load profile image URL:', url);
    this.avatarLoadError.set(true);
  }

  onAvatarFileSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    input.value = '';
    if (!file) return;
    if (!file.type.startsWith('image/')) {
      this.toastService.error('Please select a valid image file.');
      return;
    }
    if (file.size > 10 * 1024 * 1024) {
      this.toastService.error('Source image must be 10 MB or smaller.');
      return;
    }
    this.pendingCropFile.set(file);
  }

  onAvatarCropped(croppedFile: File): void {
    this.pendingCropFile.set(null);
    this.avatarUploading.set(true);
    this.authService.uploadAvatar(croppedFile).subscribe({
      next: (res) => {
        this.avatarUploading.set(false);
        this.avatarLoadError.set(false);
        this.avatarQuotaText.set(`${res.remainingChangesToday} of ${res.dailyLimit} daily photo uploads left`);
        this.toastService.success('Profile avatar updated.');
      },
      error: (err) => {
        this.avatarUploading.set(false);
        this.toastService.error(err.error?.message || 'Failed to update avatar.');
      },
    });
  }

  onDeleteAvatar(): void {
    this.avatarUploading.set(true);
    this.authService.deleteAvatar().subscribe({
      next: (res) => {
        this.avatarUploading.set(false);
        this.avatarQuotaText.set(`${res.remainingChangesToday} of ${res.dailyLimit} daily photo uploads left`);
        this.toastService.success('Profile avatar removed.');
      },
      error: (err) => {
        this.avatarUploading.set(false);
        this.toastService.error(err.error?.message || 'Failed to remove avatar.');
      },
    });
  }

  openDeleteModal(): void {
    this.deletePassword = '';
    this.deleteError.set('');
    this.showDeleteModal.set(true);
  }

  closeDeleteModal(): void {
    if (this.deleting()) return;
    this.showDeleteModal.set(false);
    this.deletePassword = '';
    this.deleteError.set('');
  }

  confirmDeleteAccount(): void {
    if (!this.deletePassword) return;
    this.deleting.set(true);
    this.deleteError.set('');
    this.authService.deleteAccount(this.deletePassword).subscribe({
      next: () => {
        this.deleting.set(false);
        this.showDeleteModal.set(false);
        this.authService.clearLocalSession('Your account has been permanently deleted.');
      },
      error: (err) => {
        this.deleting.set(false);
        this.deleteError.set(err.error?.message || 'Unable to delete account. Please verify your password.');
      },
    });
  }
}
