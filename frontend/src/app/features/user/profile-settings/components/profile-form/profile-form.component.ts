import { Component, Input, Output, EventEmitter } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Country } from '../../../../../shared/models/country.model';
import {
  OnlyNumbersDirective,
  handleUsernameInput,
  handleEmailInput,
  handlePhoneInput,
} from '../../../../../shared';
import { Subject } from 'rxjs';

import { CountrySelectorComponent } from '../../../../../shared/components/country-selector/country-selector.component';

@Component({
  selector: 'app-profile-form',
  standalone: true,
  imports: [
    CommonModule, 
    FormsModule, 
    OnlyNumbersDirective, 
    CountrySelectorComponent
  ],
  template: `
    <section class="flex flex-col gap-[20px]">
      <h2 class="font-display text-[18px] font-bold text-[var(--m-ink)]">
        Account Details
      </h2>

      <div class="grid grid-cols-1 sm:grid-cols-2 gap-[16px]">
        <!-- Full Name -->
        <div>
          <label for="prof-fullname" class="block text-[12px] font-semibold text-[var(--m-muted)] mb-[6px]">
            Full Name
          </label>
          <input
            id="prof-fullname"
            [(ngModel)]="fullName"
            (ngModelChange)="fullNameChange.emit($event)"
            name="fullName"
            type="text"
            autocomplete="name"
            placeholder="Your full name"
            class="w-full h-[42px] px-[14px] rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] text-[var(--m-ink)] text-[14px] focus:outline-none focus:ring-2 focus:ring-[var(--m-halo)] focus:border-[var(--m-border-cobalt)] transition-colors"
          />
        </div>

        <!-- Username -->
        <div>
          <label for="prof-username" class="block text-[12px] font-semibold text-[var(--m-muted)] mb-[6px]">
            Username
          </label>
          <input
            id="prof-username"
            [(ngModel)]="username"
            (input)="onUsernameInput()"
            name="username"
            type="text"
            autocomplete="username"
            required
            class="w-full h-[42px] px-[14px] rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] text-[var(--m-ink)] text-[14px] focus:outline-none focus:ring-2 focus:ring-[var(--m-halo)] focus:border-[var(--m-border-cobalt)] transition-colors"
            [ngClass]="{ 'border-[var(--m-danger-text)]': usernameTaken }"
          />
          @if (usernameTaken) {
            <p class="text-xs text-[var(--m-danger-text)] mt-1">Username is already taken</p>
          }
        </div>

        <!-- Verified Email -->
        <div>
          <label for="prof-email" class="block text-[12px] font-semibold text-[var(--m-muted)] mb-[6px]">
            Verified Email
          </label>
          <input
            id="prof-email"
            [(ngModel)]="email"
            (input)="onEmailInput()"
            name="email"
            type="email"
            autocomplete="email"
            required
            class="w-full h-[42px] px-[14px] rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] text-[var(--m-ink)] text-[14px] focus:outline-none focus:ring-2 focus:ring-[var(--m-halo)] focus:border-[var(--m-border-cobalt)] transition-colors lowercase"
            [ngClass]="{ 'border-[var(--m-danger-text)]': emailTaken }"
          />
          @if (emailTaken) {
            <p class="text-xs text-[var(--m-danger-text)] mt-1">Email is already taken</p>
          }
        </div>

        <!-- Phone Number (IN +91) -->
        <div>
          <label for="prof-phone" class="block text-[12px] font-semibold text-[var(--m-muted)] mb-[6px]">
            Phone Number (IN +91)
          </label>
          <div class="flex items-stretch gap-2">
            <app-country-selector
              [selectedCountry]="selectedCountry"
              (selectedCountryChange)="onCountryChange($event)"
              [phoneSubject]="phoneSubject"
              [phoneNumber]="phoneNumber"
            >
            </app-country-selector>

            <input
              id="prof-phone"
              [(ngModel)]="phoneNumber"
              (input)="onPhoneInput()"
              appOnlyNumbers
              name="phoneNumber"
              type="tel"
              autocomplete="tel-national"
              inputmode="numeric"
              pattern="[0-9]*"
              placeholder="9876543210"
              class="flex-1 min-w-0 h-[42px] px-[14px] rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] text-[var(--m-ink)] text-[14px] focus:outline-none focus:ring-2 focus:ring-[var(--m-halo)] focus:border-[var(--m-border-cobalt)] transition-colors"
              [ngClass]="{ 'border-[var(--m-danger-text)]': phoneTaken }"
            />
          </div>
          @if (phoneTaken) {
            <p class="text-xs text-[var(--m-danger-text)] mt-1">Phone number is already taken</p>
          }
        </div>
      </div>
    </section>
  `,
})
export class ProfileFormComponent {
  @Input() fullName = '';
  @Input() username = '';
  @Input() email = '';
  @Input() phoneNumber = '';
  @Input() selectedCountry!: Country;
  @Input() usernameTaken = false;
  @Input() emailTaken = false;
  @Input() phoneTaken = false;

  @Output() fullNameChange = new EventEmitter<string>();
  @Output() usernameChange = new EventEmitter<string>();
  @Output() emailChange = new EventEmitter<string>();
  @Output() phoneNumberChange = new EventEmitter<string>();
  @Output() selectedCountryChange = new EventEmitter<Country>();

  @Input() usernameSubject!: Subject<string>;
  @Input() emailSubject!: Subject<string>;
  @Input() phoneSubject!: Subject<string>;

  onUsernameInput() {
    this.username = handleUsernameInput(this.username, this.usernameSubject);
    this.usernameChange.emit(this.username);
  }

  onEmailInput() {
    this.email = handleEmailInput(this.email, this.emailSubject);
    this.emailChange.emit(this.email);
  }

  onPhoneInput() {
    this.phoneNumber = handlePhoneInput(this.phoneNumber, this.phoneSubject);
    this.phoneNumberChange.emit(this.phoneNumber);
  }

  onCountryChange(country: Country) {
    this.selectedCountry = country;
    this.selectedCountryChange.emit(country);
  }
}
