import { Component, inject, signal, OnInit, OnDestroy, HostListener } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink, ActivatedRoute } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';
import { NavbarComponent } from '../../../shared/components/navbar/navbar.component';
import { Country } from '../../../shared/models/country.model';
import {
  OnlyNumbersDirective,
  createAvailabilityState,
  handleUsernameInput,
  handleEmailInput,
  handlePhoneInput,
} from '../../../shared';
import { CountrySelectorComponent } from '../../../shared/components/country-selector/country-selector.component';

@Component({
  selector: 'app-signup',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    RouterLink,
    NavbarComponent,
    OnlyNumbersDirective,
    CountrySelectorComponent,
  ],

  template: `
    <div class="min-h-screen bg-[var(--m-bg)] text-[var(--m-ink)] flex flex-col">
      <app-navbar mode="public"></app-navbar>

      <div class="flex-1 flex flex-col lg:flex-row">
        <!-- Studio Context Panel (540px per .pen oJerM) -->
        <aside
          class="hidden lg:flex w-[540px] shrink-0 bg-[#111318] p-[56px] flex-col justify-center items-start"
          aria-label="Account benefits"
        >
          <div class="w-full flex flex-col gap-[28px]">
            <div class="inline-flex items-center gap-[10px] w-fit">
              <span class="w-2 h-2 rounded-full bg-[#0D9468]" aria-hidden="true"></span>
              <span class="text-[13px] font-medium text-white">Step 1 of 2: Account identity</span>
            </div>
            <div class="flex flex-col gap-[14px]">
              <h2 class="font-display text-[34px] leading-[41px] font-bold text-white">
                Create your studio workspace.
              </h2>
              <p class="text-[15px] leading-[23px] text-[#A3ACB9]">
                Set up your studio handle, email address, and optional phone number so your voice workspace stays synced across devices.
              </p>
            </div>
          </div>
        </aside>

        <!-- Form Pane -->
        <main class="flex-1 flex items-center justify-center px-4 sm:px-8 lg:px-16 py-8 bg-[var(--m-bg)]">
          <div class="w-full max-w-[440px] motion-safe:animate-fade-in">
            <div class="flex items-center gap-2 mb-5">
              <span class="w-11 h-[3px] rounded-full bg-[var(--m-cobalt)]"></span>
              <span class="w-11 h-[3px] rounded-full bg-[var(--m-border)]"></span>
              <span class="text-xs font-semibold text-[var(--m-muted)] ml-1.5">Step 1 of 2</span>
            </div>
            <div class="mb-6">
              <h1 class="font-display text-[28px] font-bold text-[var(--m-ink)] mb-1.5">
                Create your account
              </h1>
              <p class="text-[15px] text-[var(--m-muted)]">
                Start creating voiceovers with SpeakIT
              </p>
            </div>

            <form (submit)="onSubmit()" class="space-y-4">
              <div>
                <label
                  for="signup-username"
                  class="block text-xs font-semibold text-[var(--m-muted)] mb-1.5"
                  >Username</label
                >
                <input
                  id="signup-username"
                  [(ngModel)]="username"
                  (input)="onUsernameInput()"
                  name="username"
                  type="text"
                  autocomplete="username"
                  required
                  placeholder="johndoe"
                  class="w-full min-h-[42px] px-3.5 py-2.5 rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] text-[var(--m-ink)] text-sm focus:outline-none focus:ring-2 focus:ring-[var(--m-halo)] focus:border-[var(--m-border-cobalt)] transition-colors lowercase"
                  [ngClass]="{ 'border-[var(--m-danger-text)]': availability.usernameTaken() }"
                />
                @if (availability.usernameTaken()) {
                  <p class="text-xs text-[var(--m-danger-text)] mt-1">Username is already taken</p>
                }
              </div>

              <div>
                <label
                  for="signup-email"
                  class="block text-xs font-semibold text-[var(--m-muted)] mb-1.5"
                  >Email Address</label
                >
                <input
                  id="signup-email"
                  [(ngModel)]="email"
                  (input)="onEmailInput()"
                  name="email"
                  type="email"
                  autocomplete="email"
                  required
                  placeholder="you@example.com"
                  class="w-full min-h-[42px] px-3.5 py-2.5 rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] text-[var(--m-ink)] text-sm focus:outline-none focus:ring-2 focus:ring-[var(--m-halo)] focus:border-[var(--m-border-cobalt)] transition-colors lowercase"
                  [ngClass]="{ 'border-[var(--m-danger-text)]': availability.emailTaken() }"
                />
                @if (availability.emailTaken()) {
                  <p class="text-xs font-medium text-[var(--m-danger-text)] mt-1">This email address is already registered.</p>
                }
              </div>

              <div class="relative">
                <div class="flex items-center justify-between mb-1.5">
                  <label
                    for="signup-phone"
                    class="block text-xs font-semibold text-[var(--m-muted)]"
                    >Phone Number</label
                  >
                  <span class="text-xs text-[var(--m-muted)] font-normal">
                    Optional
                  </span>
                </div>
                <div class="flex items-stretch gap-2">
                  <app-country-selector
                    [(selectedCountry)]="selectedCountry"
                    [phoneSubject]="availability.phoneSubject"
                    [phoneNumber]="phoneNumber"
                  >
                  </app-country-selector>

                  <input
                    id="signup-phone"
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
                    [ngClass]="{ 'border-[var(--m-danger-text)]': availability.phoneTaken() }"
                  />
                </div>
                @if (availability.phoneTaken()) {
                  <p class="text-xs font-medium text-[var(--m-danger-text)] mt-1">This phone number is already in use.</p>
                }
              </div>

              @if (error()) {
                <div
                  role="alert"
                  class="p-3 rounded-[6px] bg-[var(--m-tint-danger)] border border-[var(--m-border-danger)] text-[var(--m-danger-text)] text-sm motion-safe:animate-fade-in"
                >
                  {{ error() }}
                </div>
              }

              <div class="flex items-start gap-3 pt-2">
                <input
                  type="checkbox"
                  [(ngModel)]="acceptedTerms"
                  name="acceptedTerms"
                  id="acceptedTerms"
                  required
                  class="mt-0.5 w-4 h-4 rounded border-[var(--m-border)] accent-[var(--m-cobalt)]"
                />
                <label
                  for="acceptedTerms"
                  class="text-xs text-[var(--m-muted)] leading-relaxed"
                >
                  I agree to the
                  <a routerLink="/terms" class="text-[var(--m-cobalt-text)] font-semibold hover:underline"
                    >Terms of Service</a
                  >
                  and
                  <a routerLink="/privacy" class="text-[var(--m-cobalt-text)] font-semibold hover:underline"
                    >Privacy Policy</a
                  >
                  and consent to the processing of my data as per the DPDP Act 2023.
                </label>
              </div>

              <button
                type="submit"
                [disabled]="
                loading() ||
                !username ||
                !email ||
                availability.usernameTaken() ||
                availability.emailTaken() ||
                (phoneNumber && availability.phoneTaken()) ||
                !acceptedTerms
              "
              class="w-full mt-4 min-h-[44px] py-2.5 px-6 rounded-[6px] font-semibold text-sm text-white bg-[var(--m-cobalt)] hover:bg-[var(--m-cobalt-hover)] disabled:opacity-50 disabled:cursor-not-allowed transition-colors flex items-center justify-center gap-2"
            >
              Next
            </button>

              <p class="text-center text-sm text-[var(--m-muted)] pt-2">
                Already have an account?
                <a
                  [routerLink]="['/login']"
                  [queryParams]="pendingRedirect ? { redirect: pendingRedirect } : {}"
                  class="text-[var(--m-cobalt-text)] font-semibold hover:underline"
                  >Sign in</a
                >
              </p>
            </form>
          </div>
        </main>
      </div>
    </div>
  `,
})
export class SignupComponent implements OnInit, OnDestroy {
  username = '';
  email = '';
  phoneNumber = '';
  acceptedTerms = false;
  loading = signal(false);
  error = signal('');

  protected readonly availability = createAvailabilityState();
  selectedCountry: Country = this.availability.defaultCountry;
  countries = this.availability.countries;

  private authService = inject(AuthService);
  private router = inject(Router);
  private route = inject(ActivatedRoute);

  pendingPlan = '';
  pendingRedirect = '';

  ngOnInit(): void {
    if (this.authService.isLoggedIn()) {
      this.router.navigate(['/tts']);
    }

    // Restore state if navigating back from password step
    const state = history.state;
    if (state && state.username) {
      this.username = state.username || '';
      this.email = state.email || '';
      this.acceptedTerms = state.acceptedTerms || false;

      const countryCode = this.selectedCountry.code;
      let phone = state.phoneNumber || '';
      if (phone.startsWith(countryCode.replace('+', ''))) {
        this.phoneNumber = phone.substring(countryCode.replace('+', '').length);
      } else if (phone.startsWith(countryCode)) {
        this.phoneNumber = phone.substring(countryCode.length);
      } else {
        this.phoneNumber = phone;
      }
    }

    this.pendingPlan = this.route.snapshot.queryParams['plan'] || '';
    this.pendingRedirect = this.route.snapshot.queryParams['redirect'] || '';

    this.availability.connect(this.authService, () => this.selectedCountry.code);
  }

  ngOnDestroy(): void {
    this.availability.destroy();
  }

  onUsernameInput() {
    this.username = handleUsernameInput(this.username, this.availability.usernameSubject);
  }

  onEmailInput() {
    this.email = handleEmailInput(this.email, this.availability.emailSubject);
  }

  onPhoneInput() {
    this.phoneNumber = handlePhoneInput(this.phoneNumber, this.availability.phoneSubject);
  }

  onSubmit(): void {
    if (this.availability.usernameTaken() || this.availability.emailTaken() || (this.phoneNumber && this.availability.phoneTaken())) return;
    // if (!this.username || !this.email || !this.phoneNumber) return;
    if (!this.username || !this.email) return;

    this.loading.set(true);
    this.error.set('');

    const countryCode = this.selectedCountry.code;
    let cleanLocalNumber = this.phoneNumber;
    const dialDigits = countryCode.replace('+', '');
    if (cleanLocalNumber.startsWith(dialDigits)) {
      cleanLocalNumber = cleanLocalNumber.substring(dialDigits.length);
    }
    // const fullPhoneNumber = countryCode + cleanLocalNumber;
    const fullPhoneNumber = this.phoneNumber ? countryCode + cleanLocalNumber : null;

    this.router.navigate(['/signup/password'], {
      state: {
        username: this.username,
        email: this.email,
        phoneNumber: fullPhoneNumber,
        acceptedTerms: this.acceptedTerms,
      }
    });
  }
}
