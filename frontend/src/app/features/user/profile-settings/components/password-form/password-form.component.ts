import { Component, Input, Output, EventEmitter, signal } from '@angular/core';

import { FormsModule } from '@angular/forms';
import { PasswordRequirementsComponent } from '../../../../../shared';

@Component({
  selector: 'app-password-form',
  standalone: true,
  imports: [FormsModule, PasswordRequirementsComponent],
  template: `
    <section class="space-y-6">
      <div
        class="flex items-center justify-between gap-2 border-b border-primary-100 dark:border-primary-800 pb-2 flex-nowrap"
      >
        <div class="flex items-center gap-2 min-w-0">
          <svg
            class="w-5 h-5 text-brand-blue shrink-0"
            fill="none"
            stroke="currentColor"
            viewBox="0 0 24 24"
          >
            <path
              stroke-linecap="round"
              stroke-linejoin="round"
              stroke-width="2"
              d="M12 15v2m-6 4h12a2 2 0 002-2v-6a2 2 0 00-2-2H6a2 2 0 00-2 2v6a2 2 0 002 2zm10-10V7a4 4 0 00-8 0v4h8z"
            ></path>
          </svg>
          <h2
            class="text-base sm:text-lg font-semibold text-primary-800 dark:text-primary-200 whitespace-nowrap"
          >
            Security Verification
          </h2>
        </div>
        <button
          type="button"
          (click)="togglePasswordFields()"
          class="text-xs sm:text-sm font-medium text-brand-blue hover:text-blue-600 transition-colors whitespace-nowrap shrink-0"
        >
          {{ showNewPasswordFields() ? 'Cancel Change' : 'Change Password' }}
        </button>
      </div>

      <!-- Current Password is ALWAYS required for any update -->
      <div>
        <label for="pf-current-pass" class="block text-sm font-medium text-primary-700 dark:text-primary-300 mb-2">
          Current Password <span class="text-red-500">*</span>
          <span class="text-xs text-primary-400 font-normal ml-1"
            >(Required to save any changes)</span
          >
        </label>
        <div class="relative">
          <input
            id="pf-current-pass"
            [(ngModel)]="currentPassword"
            (ngModelChange)="currentPasswordChange.emit($event)"
            name="currentPassword"
            [type]="showCurrPass ? 'text' : 'password'"
            autocomplete="current-password"
            required
            placeholder="Enter password"
            class="w-full min-h-[44px] pl-4 pr-12 py-3 rounded-xl bg-primary-50 dark:bg-primary-800 border border-primary-200 dark:border-primary-700 text-primary-900 dark:text-white placeholder-primary-400 focus:outline-none focus:ring-2 focus:ring-[#6366F1]/50 focus:border-[#6366F1] transition-colors"
          />
          <button
            type="button"
            (click)="showCurrPass = !showCurrPass"
            [attr.aria-label]="showCurrPass ? 'Hide current password' : 'Show current password'"
            class="absolute right-1 top-1/2 -translate-y-1/2 min-w-[44px] min-h-[44px] flex items-center justify-center text-primary-400 hover:text-primary-600"
          >
            <svg class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              @if (!showCurrPass) {
                <path
                  stroke-linecap="round"
                  stroke-linejoin="round"
                  stroke-width="2"
                  d="M15 12a3 3 0 11-6 0 3 3 0 016 0z M2.458 12C3.732 7.943 7.523 5 12 5c4.478 0 8.268 2.943 9.542 7-1.274 4.057-5.064 7-9.542 7-4.477 0-8.268-2.943-9.542-7z"
                ></path>
              }
              @if (showCurrPass) {
                <path
                  stroke-linecap="round"
                  stroke-linejoin="round"
                  stroke-width="2"
                  d="M13.875 18.825A10.05 10.05 0 0112 19c-4.478 0-8.268-2.943-9.543-7a9.97 9.97 0 011.563-3.029m5.858.908a3 3 0 114.243 4.243M9.878 9.878l4.242 4.242M9.88 9.88l-3.29-3.29m7.532 7.532l3.29 3.29M3 3l18 18"
                ></path>
              }
            </svg>
          </button>
        </div>
      </div>

      <!-- New Password Fields (Optional) -->
      @if (showNewPasswordFields()) {
        <div
          class="space-y-6 motion-safe:animate-slide-up border-t border-primary-100 dark:border-primary-800 pt-6"
        >
          <div class="grid grid-cols-1 md:grid-cols-2 gap-6">
            <div>
              <div class="flex items-center justify-between mb-2">
                <label for="pf-new-pass" class="block text-sm font-medium text-primary-700 dark:text-primary-300"
                  >New Password</label
                >
                <button
                  type="button"
                  (click)="showPolicyModal.emit(true)"
                  class="text-xs font-semibold text-[#6366F1] dark:text-indigo-400 hover:underline"
                >
                  Password Policy
                </button>
              </div>
              <div class="relative">
                <input
                  id="pf-new-pass"
                  [(ngModel)]="newPassword"
                  (ngModelChange)="newPasswordChange.emit($event)"
                  name="newPassword"
                  [type]="showNewPass ? 'text' : 'password'"
                  autocomplete="new-password"
                  placeholder="Enter your new password"
                  class="w-full min-h-[44px] pl-4 pr-12 py-3 rounded-xl bg-primary-50 dark:bg-primary-800 border border-primary-200 dark:border-primary-700 text-primary-900 dark:text-white placeholder-primary-400 focus:outline-none focus:ring-2 focus:ring-[#6366F1]/50 focus:border-[#6366F1] transition-colors"
                />
                <button
                  type="button"
                  (click)="showNewPass = !showNewPass"
                  [attr.aria-label]="showNewPass ? 'Hide new password' : 'Show new password'"
                  class="absolute right-1 top-1/2 -translate-y-1/2 min-w-[44px] min-h-[44px] flex items-center justify-center text-primary-400 hover:text-primary-600"
                >
                  <svg class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                    @if (!showNewPass) {
                      <path
                        stroke-linecap="round"
                        stroke-linejoin="round"
                        stroke-width="2"
                        d="M15 12a3 3 0 11-6 0 3 3 0 016 0z M2.458 12C3.732 7.943 7.523 5 12 5c4.478 0 8.268 2.943 9.542 7-1.274 4.057-5.064 7-9.542 7-4.477 0-8.268-2.943-9.542-7z"
                      ></path>
                    }
                    @if (showNewPass) {
                      <path
                        stroke-linecap="round"
                        stroke-linejoin="round"
                        stroke-width="2"
                        d="M13.875 18.825A10.05 10.05 0 0112 19c-4.478 0-8.268-2.943-9.543-7a9.97 9.97 0 011.563-3.029m5.858.908a3 3 0 114.243 4.243M9.878 9.878l4.242 4.242M9.88 9.88l-3.29-3.29m7.532 7.532l3.29 3.29M3 3l18 18"
                      ></path>
                    }
                  </svg>
                </button>
              </div>
            </div>
            <div>
              <label for="pf-confirm-pass" class="block text-sm font-medium text-primary-700 dark:text-primary-300 mb-2"
                >Confirm New Password</label
              >
              <div class="relative">
                <input
                  id="pf-confirm-pass"
                  [(ngModel)]="confirmPassword"
                  (ngModelChange)="confirmPasswordChange.emit($event)"
                  name="confirmPassword"
                  [type]="showConfirmPass ? 'text' : 'password'"
                  autocomplete="new-password"
                  placeholder="Confirm your new password"
                  class="w-full min-h-[44px] pl-4 pr-12 py-3 rounded-xl bg-primary-50 dark:bg-primary-800 border border-primary-200 dark:border-primary-700 text-primary-900 dark:text-white placeholder-primary-400 focus:outline-none focus:ring-2 focus:ring-[#6366F1]/50 focus:border-[#6366F1] transition-colors"
                />
                <button
                  type="button"
                  (click)="showConfirmPass = !showConfirmPass"
                  [attr.aria-label]="showConfirmPass ? 'Hide confirm password' : 'Show confirm password'"
                  class="absolute right-1 top-1/2 -translate-y-1/2 min-w-[44px] min-h-[44px] flex items-center justify-center text-primary-400 hover:text-primary-600"
                >
                  <svg class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                    @if (!showConfirmPass) {
                      <path
                        stroke-linecap="round"
                        stroke-linejoin="round"
                        stroke-width="2"
                        d="M15 12a3 3 0 11-6 0 3 3 0 016 0z M2.458 12C3.732 7.943 7.523 5 12 5c4.478 0 8.268 2.943 9.542 7-1.274 4.057-5.064 7-9.542 7-4.477 0-8.268-2.943-9.542-7z"
                      ></path>
                    }
                    @if (showConfirmPass) {
                      <path
                        stroke-linecap="round"
                        stroke-linejoin="round"
                        stroke-width="2"
                        d="M13.875 18.825A10.05 10.05 0 0112 19c-4.478 0-8.268-2.943-9.543-7a9.97 9.97 0 011.563-3.029m5.858.908a3 3 0 114.243 4.243M9.878 9.878l4.242 4.242M9.88 9.88l-3.29-3.29m7.532 7.532l3.29 3.29M3 3l18 18"
                      ></path>
                    }
                  </svg>
                </button>
              </div>
            </div>
          </div>
          <app-password-requirements
            [password]="newPassword"
            [confirmPassword]="confirmPassword"
          ></app-password-requirements>
        </div>
      }
    </section>
  `,
})
export class PasswordFormComponent {
  @Input() currentPassword = '';
  @Input() newPassword = '';
  @Input() confirmPassword = '';

  @Output() currentPasswordChange = new EventEmitter<string>();
  @Output() newPasswordChange = new EventEmitter<string>();
  @Output() confirmPasswordChange = new EventEmitter<string>();
  @Output() showPolicyModal = new EventEmitter<boolean>();

  showNewPasswordFields = signal(false);
  showNewPass = false;
  showCurrPass = false;
  showConfirmPass = false;

  togglePasswordFields() {
    this.showNewPasswordFields.update((v) => !v);
    if (!this.showNewPasswordFields()) {
      this.newPassword = '';
      this.confirmPassword = '';
      this.newPasswordChange.emit('');
      this.confirmPasswordChange.emit('');
    }
  }


}
