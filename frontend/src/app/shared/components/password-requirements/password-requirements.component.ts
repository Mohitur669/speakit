import { Component, Input } from '@angular/core';
import { CommonModule } from '@angular/common';
import { resetFormFields } from '../../utils/form.utils';

@Component({
  selector: 'app-password-requirements',
  standalone: true,
  imports: [CommonModule],
  template: `
    @if (password) {
      <div class="mt-2.5 p-3 rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] space-y-1.5 motion-safe:animate-fade-in">
        @for (req of getRequirements(password); track req) {
          @if (!req.met) {
            <div class="flex items-center gap-2 text-[var(--m-danger-text)]">
              <span class="w-1.5 h-1.5 rounded-full bg-[var(--m-danger-text)] shrink-0"></span>
              <span class="text-xs font-medium leading-tight">{{ req.label }} required</span>
            </div>
          }
        }
        @if (confirmPassword && password !== confirmPassword) {
          <div class="flex items-center gap-2 text-[var(--m-danger-text)]">
            <span class="w-1.5 h-1.5 rounded-full bg-[var(--m-danger-text)] shrink-0"></span>
            <span class="text-xs font-medium leading-tight">Passwords must match</span>
          </div>
        }
        @if (confirmPassword && password === confirmPassword) {
          <div class="flex items-center gap-2 text-[var(--m-emerald-text)]">
            <span class="w-1.5 h-1.5 rounded-full bg-[var(--m-emerald-text)] shrink-0"></span>
            <span class="text-xs font-medium leading-tight">Passwords match</span>
          </div>
        }
      </div>
    }
  `
})
export class PasswordRequirementsComponent {
  @Input() password: string | null | undefined = '';
  @Input() confirmPassword: string | null | undefined = '';

  getRequirements(pass: string | null | undefined) {
    return resetFormFields(pass);
  }
}
