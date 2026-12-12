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
    <section class="space-y-5">
      <div class="flex items-center gap-2 border-b border-[var(--m-border)] pb-3">
        <svg class="w-4 h-4 text-[var(--m-cobalt-text)]" fill="none" stroke="currentColor" viewBox="0 0 24 24">
          <path
            stroke-linecap="round"
            stroke-linejoin="round"
            stroke-width="2"
            d="M16 7a4 4 0 11-8 0 4 4 0 018 0zM12 14a7 7 0 00-7 7h14a7 7 0 00-7-7z"
          ></path>
        </svg>
        <h2 class="font-display text-sm font-bold text-[var(--m-ink)]">
          Basic Information
        </h2>
      </div>

      <div class="grid grid-cols-1 gap-4">
        <div>
          <label for="prof-username" class="block text-xs font-semibold text-[var(--m-muted)] mb-1.5"
            >Username</label
          >
          <input
            id="prof-username"
            [(ngModel)]="username"
            (input)="onUsernameInput()"
            name="username"
            type="text"
            autocomplete="username"
            required
            class="w-full min-h-[42px] px-3.5 py-2.5 rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] text-[var(--m-ink)] text-sm focus:outline-none focus:ring-2 focus:ring-[var(--m-halo)] focus:border-[var(--m-border-cobalt)] transition-colors"
            [ngClass]="{ 'border-[var(--m-danger-text)]': usernameTaken }"
          />
          @if (usernameTaken) {
            <p class="text-xs text-[var(--m-danger-text)] mt-1">Username is already taken</p>
          }
        </div>

        <div>
          <label for="prof-email" class="block text-xs font-semibold text-[var(--m-muted)] mb-1.5"
            >Email Address</label
          >
          <input
            id="prof-email"
            [(ngModel)]="email"
            (input)="onEmailInput()"
            name="email"
            type="email"
            autocomplete="email"
            required
            class="w-full min-h-[42px] px-3.5 py-2.5 rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] text-[var(--m-ink)] text-sm focus:outline-none focus:ring-2 focus:ring-[var(--m-halo)] focus:border-[var(--m-border-cobalt)] transition-colors lowercase"
            [ngClass]="{ 'border-[var(--m-danger-text)]': emailTaken }"
          />
          @if (emailTaken) {
            <p class="text-xs text-[var(--m-danger-text)] mt-1">Email is already taken</p>
          }
        </div>

        <div class="md:col-span-2">
          <div class="flex items-center justify-between mb-1.5">
            <label for="prof-phone" class="block text-xs font-semibold text-[var(--m-muted)]">
              Phone Number
            </label>
            <span class="text-xs text-[var(--m-muted)] font-normal">
              Optional
            </span>
          </div>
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
              class="flex-1 min-w-0 min-h-[42px] px-3.5 py-2.5 rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] text-[var(--m-ink)] text-sm focus:outline-none focus:ring-2 focus:ring-[var(--m-halo)] focus:border-[var(--m-border-cobalt)] transition-colors"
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
  @Input() username = '';
  @Input() email = '';
  @Input() phoneNumber = '';
  @Input() selectedCountry!: Country;
  @Input() usernameTaken = false;
  @Input() emailTaken = false;
  @Input() phoneTaken = false;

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
