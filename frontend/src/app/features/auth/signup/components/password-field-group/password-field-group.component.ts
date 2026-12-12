import { Component, Input, Output, EventEmitter, signal } from '@angular/core';

import { FormsModule } from '@angular/forms';
import { isPasswordValid, PasswordRequirementsComponent } from '../../../../../shared';

@Component({
  selector: 'app-password-field-group',
  standalone: true,
  imports: [FormsModule, PasswordRequirementsComponent],
  template: `
    <div class="space-y-4">
      <div>
        <div class="flex items-center justify-between mb-1.5">
          <label for="signup-password" class="block text-xs font-semibold text-[var(--m-muted)]"
            >Password</label
          >
          <button
            type="button"
            (click)="showPolicyModal.emit(true)"
            class="text-xs font-semibold text-[var(--m-cobalt-text)] hover:underline"
          >
            Password Policy
          </button>
        </div>

        <div class="relative">
          <input
            id="signup-password"
            [(ngModel)]="password"
            (ngModelChange)="passwordChange.emit($event)"
            name="password"
            [type]="showPassword() ? 'text' : 'password'"
            autocomplete="new-password"
            required
            placeholder="••••••••"
            class="w-full min-h-[42px] pl-3.5 pr-12 py-2.5 rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] text-[var(--m-ink)] text-sm focus:outline-none focus:ring-2 focus:ring-[var(--m-halo)] focus:border-[var(--m-border-cobalt)] transition-colors"
          />
          <button
            type="button"
            (click)="showPassword.update(v => !v)"
            [attr.aria-label]="showPassword() ? 'Hide password' : 'Show password'"
            class="absolute right-1 top-1/2 -translate-y-1/2 min-w-[40px] min-h-[40px] flex items-center justify-center text-[var(--m-muted)] hover:text-[var(--m-ink)] transition-colors"
          >
            @if (!showPassword()) {
              <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path
                  stroke-linecap="round"
                  stroke-linejoin="round"
                  stroke-width="2"
                  d="M15 12a3 3 0 11-6 0 3 3 0 016 0z"
                ></path>
                <path
                  stroke-linecap="round"
                  stroke-linejoin="round"
                  stroke-width="2"
                  d="M2.458 12C3.732 7.943 7.523 5 12 5c4.478 0 8.268 2.943 9.542 7-1.274 4.057-5.064 7-9.542 7-4.477 0-8.268-2.943-9.542-7z"
                ></path>
              </svg>
            }
            @if (showPassword()) {
              <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path
                  stroke-linecap="round"
                  stroke-linejoin="round"
                  stroke-width="2"
                  d="M13.875 18.825A10.05 10.05 0 0112 19c-4.478 0-8.268-2.943-9.542-7a9.97 9.97 0 011.563-3.04m4.533-4.533A9.93 9.93 0 0112 5c4.478 0 8.268 2.943 9.542 7a10.025 10.025 0 01-4.132 5.411m0 0L21 21m-2.122-2.122L3 3m5.303 5.303a3 3 0 104.243 4.243"
                ></path>
              </svg>
            }
          </button>
        </div>
      </div>

      <div>
        <label for="signup-confirm-password" class="block text-xs font-semibold text-[var(--m-muted)] mb-1.5"
          >Confirm Password</label
        >
        <div class="relative">
          <input
            id="signup-confirm-password"
            [(ngModel)]="confirmPassword"
            (ngModelChange)="confirmPasswordChange.emit($event)"
            name="confirmPassword"
            [type]="showConfirmPassword() ? 'text' : 'password'"
            autocomplete="new-password"
            required
            placeholder="••••••••"
            class="w-full min-h-[42px] pl-3.5 pr-12 py-2.5 rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] text-[var(--m-ink)] text-sm focus:outline-none focus:ring-2 focus:ring-[var(--m-halo)] focus:border-[var(--m-border-cobalt)] transition-colors"
          />
          <button
            type="button"
            (click)="showConfirmPassword.update(v => !v)"
            [attr.aria-label]="showConfirmPassword() ? 'Hide confirm password' : 'Show confirm password'"
            class="absolute right-1 top-1/2 -translate-y-1/2 min-w-[40px] min-h-[40px] flex items-center justify-center text-[var(--m-muted)] hover:text-[var(--m-ink)] transition-colors"
          >
            @if (!showConfirmPassword()) {
              <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path
                  stroke-linecap="round"
                  stroke-linejoin="round"
                  stroke-width="2"
                  d="M15 12a3 3 0 11-6 0 3 3 0 016 0z"
                ></path>
                <path
                  stroke-linecap="round"
                  stroke-linejoin="round"
                  stroke-width="2"
                  d="M2.458 12C3.732 7.943 7.523 5 12 5c4.478 0 8.268 2.943 9.542 7-1.274 4.057-5.064 7-9.542 7-4.477 0-8.268-2.943-9.542-7z"
                ></path>
              </svg>
            }
            @if (showConfirmPassword()) {
              <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path
                  stroke-linecap="round"
                  stroke-linejoin="round"
                  stroke-width="2"
                  d="M13.875 18.825A10.05 10.05 0 0112 19c-4.478 0-8.268-2.943-9.542-7a9.97 9.97 0 011.563-3.04m4.533-4.533A9.93 9.93 0 0112 5c4.478 0 8.268 2.943 9.542 7a10.025 10.025 0 01-4.132 5.411m0 0L21 21m-2.122-2.122L3 3m5.303 5.303a3 3 0 104.243 4.243"
                ></path>
              </svg>
            }
          </button>
        </div>
      </div>

      <app-password-requirements
        [password]="password"
        [confirmPassword]="confirmPassword"
      ></app-password-requirements>
    </div>
  `,
})
export class PasswordFieldGroupComponent {
  @Input() password = '';
  @Input() confirmPassword = '';

  @Output() passwordChange = new EventEmitter<string>();
  @Output() confirmPasswordChange = new EventEmitter<string>();
  @Output() showPolicyModal = new EventEmitter<boolean>();

  showPassword = signal(false);
  showConfirmPassword = signal(false);

  isValid(pass: string): boolean {
    return isPasswordValid(pass);
  }


}
