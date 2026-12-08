import { Subject, debounceTime, takeUntil } from 'rxjs';
import { WritableSignal, signal } from '@angular/core';
import { Country } from '../models/country.model';

export const COUNTRIES = [
  { name: 'India', code: '+91', flag: '🇮🇳' },
  { name: 'United States', code: '+1', flag: '🇺🇸' },
  { name: 'United Kingdom', code: '+44', flag: '🇬🇧' },
  { name: 'Australia', code: '+61', flag: '🇦🇺' },
  { name: 'Canada', code: '+1', flag: '🇨🇦' },
  { name: 'China', code: '+86', flag: '🇨🇳' },
  { name: 'France', code: '+33', flag: '🇫🇷' },
  { name: 'Germany', code: '+49', flag: '🇩🇪' },
  { name: 'Japan', code: '+81', flag: '🇯🇵' },
  { name: 'Singapore', code: '+65', flag: '🇸🇬' },
  { name: 'United Arab Emirates', code: '+971', flag: '🇦🇪' },
  { name: 'Saudi Arabia', code: '+966', flag: '🇸🇦' },
  { name: 'Netherlands', code: '+31', flag: '🇳🇱' },
  { name: 'Ireland', code: '+353', flag: '🇮🇪' },
  { name: 'New Zealand', code: '+64', flag: '🇳🇿' },
  { name: 'South Africa', code: '+27', flag: '🇿🇦' },
  { name: 'Malaysia', code: '+60', flag: '🇲🇾' },
  { name: 'Indonesia', code: '+62', flag: '🇮🇩' },
  { name: 'Thailand', code: '+66', flag: '🇹🇭' },
];

/**
 * Returns the list of password requirements and their met status.
 */
export function getPasswordRequirements(pass: string | null | undefined) {
  const value = pass || '';
  return [
    { label: '8+ Characters', met: value.length >= 8 },
    { label: 'Lowercase (a-z)', met: /[a-z]/.test(value) },
    { label: 'Uppercase (A-Z)', met: /[A-Z]/.test(value) },
    { label: 'Numbers (0-9)', met: /[0-9]/.test(value) },
    { label: 'Special Char (!@#)', met: /[!@#$%^&*(),.?":{}|<>]/.test(value) }
  ];
}

/** @deprecated Use getPasswordRequirements instead */
export const resetFormFields = getPasswordRequirements;

/**
 * Encapsulates the availability check subscription logic.
 */
function mapValidationErrors(
  config: {
    usernameSubject: Subject<string>,
    emailSubject: Subject<string>,
    phoneSubject: Subject<string>,
    usernameTaken: WritableSignal<boolean>,
    emailTaken: WritableSignal<boolean>,
    phoneTaken: WritableSignal<boolean>,
    destroy$: Subject<void>,
    authService: any,
    selectedCountryCode: () => string,
    currentUsername?: string | null,
    currentEmail?: string | null,
    currentPhone?: string | null
  }
) {
  config.usernameSubject.pipe(debounceTime(500), takeUntil(config.destroy$)).subscribe(val => {
    if (!val || (config.currentUsername && val.toLowerCase() === config.currentUsername.toLowerCase())) {
      config.usernameTaken.set(false);
      return;
    }
    config.authService.checkUsername(val).subscribe((taken: boolean) => config.usernameTaken.set(taken));
  });

  config.emailSubject.pipe(debounceTime(500), takeUntil(config.destroy$)).subscribe(val => {
    if (!val || (config.currentEmail && val.toLowerCase() === config.currentEmail.toLowerCase())) {
      config.emailTaken.set(false);
      return;
    }
    config.authService.checkEmail(val).subscribe((taken: boolean) => config.emailTaken.set(taken));
  });

  config.phoneSubject.pipe(debounceTime(500), takeUntil(config.destroy$)).subscribe(val => {
    const fullPhone = config.selectedCountryCode() + val.replace(/\D/g, '');
    if (!val || (config.currentPhone && fullPhone === config.currentPhone)) {
      config.phoneTaken.set(false);
      return;
    }
    config.authService.checkPhone(fullPhone).subscribe((taken: boolean) => config.phoneTaken.set(taken));
  });
}

/**
 * Shared form field initialization metadata.
 */
function buildFormFields() {
  return {
    countries: COUNTRIES,
    defaultCountry: COUNTRIES[0]
  };
}

interface AvailabilityCurrentValues {
  username?: string | null;
  email?: string | null;
  phone?: string | null;
}

/**
 * Creates shared reactive state and debounced availability bindings for username, email, and phone inputs.
 */
export function createAvailabilityState() {
  const usernameTaken = signal(false);
  const emailTaken = signal(false);
  const phoneTaken = signal(false);
  const destroy$ = new Subject<void>();
  const usernameSubject = new Subject<string>();
  const emailSubject = new Subject<string>();
  const phoneSubject = new Subject<string>();
  const { countries, defaultCountry } = buildFormFields();

  return {
    usernameTaken,
    emailTaken,
    phoneTaken,
    destroy$,
    usernameSubject,
    emailSubject,
    phoneSubject,
    countries,
    defaultCountry,
    connect(
      authService: any,
      selectedCountryCode: () => string,
      current?: AvailabilityCurrentValues
    ) {
      mapValidationErrors({
        usernameSubject,
        emailSubject,
        phoneSubject,
        usernameTaken,
        emailTaken,
        phoneTaken,
        destroy$,
        authService,
        selectedCountryCode,
        currentUsername: current?.username,
        currentEmail: current?.email,
        currentPhone: current?.phone,
      });
    },
    destroy() {
      destroy$.next();
      destroy$.complete();
    },
  };
}

export function handleUsernameInput(username: string, subject: Subject<string>) {
  const val = username.toLowerCase();
  subject.next(val);
  return val;
}

export function handleEmailInput(email: string, subject: Subject<string>) {
  const val = email.toLowerCase();
  subject.next(val);
  return val;
}

export function handlePhoneInput(phone: string, subject: Subject<string>) {
  const val = phone.replace(/\D/g, '');
  subject.next(val);
  return val;
}

export function toggleDropdown(event: Event, showDropdown: WritableSignal<boolean>) {
  event.stopPropagation();
  showDropdown.update(v => !v);
}

export function selectCountry(
  country: Country, 
  event: Event, 
  selectedCountry: WritableSignal<Country>, 
  showDropdown: WritableSignal<boolean>,
  phoneSubject: Subject<string>,
  phoneNumber: string
) {
  event.stopPropagation();
  selectedCountry.set(country);
  showDropdown.set(false);
  phoneSubject.next(phoneNumber);
}
