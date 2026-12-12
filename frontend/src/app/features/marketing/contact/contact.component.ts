import { Component, signal, inject, OnInit } from '@angular/core';

import { FormsModule } from '@angular/forms';
import { HttpClient } from '@angular/common/http';
import { ActivatedRoute } from '@angular/router';
import { NavbarComponent } from '../../../shared/components/navbar/navbar.component';
import { FooterComponent } from '../../../shared/components/footer/footer.component';
import {
  CustomDropdownComponent,
  DropdownOption,
} from '../../../shared/components/custom-dropdown/custom-dropdown.component';
import { ToastService } from '../../../core/services/toast.service';
import { AuthService } from '../../../core/auth/auth.service';
import { environment } from '../../../core/config/environment';

@Component({
  selector: 'app-contact-us',
  standalone: true,
  imports: [FormsModule, NavbarComponent, FooterComponent, CustomDropdownComponent],
  template: `
    <div class="min-h-screen bg-[var(--m-sheet)] text-[var(--m-ink)] flex flex-col">
      <app-navbar mode="public"></app-navbar>

      <main class="flex-1 py-14 lg:py-16">
        <div class="max-w-[1440px] mx-auto px-4 sm:px-8 lg:px-[72px]">
          <div class="flex flex-col lg:flex-row gap-12 lg:gap-14 items-start">
            <!-- Left: Info Column matching ExgfV.png -->
            <div class="flex-1 flex flex-col gap-6">
              <h1 class="font-display text-3xl sm:text-[40px] font-bold text-[var(--m-ink)] tracking-[-1px]">
                Get in touch with us.
              </h1>
              <p class="text-[16px] leading-[25px] text-[var(--m-muted)] max-w-[480px]">
                Questions about Enterprise volume limits, regional voice plans, or account support reach our team directly.
              </p>

              <div class="flex flex-col max-w-[420px]">
                <div class="py-3.5 border-t border-[var(--m-border)] flex flex-col gap-1">
                  <h3 class="text-[14px] font-semibold text-[var(--m-ink)]">
                    Email Support
                  </h3>
                  <a
                    href="mailto:support@mohitur.com?subject=SpeakIT%20Support"
                    class="text-[14px] text-[var(--m-muted)] hover:text-[var(--m-cobalt-text)] transition-colors w-fit"
                  >
                    support&#64;mohitur.com
                  </a>
                </div>

                <div class="py-3.5 border-t border-[var(--m-border)] flex flex-col gap-1">
                  <h3 class="text-[14px] font-semibold text-[var(--m-ink)]">
                    Enterprise Volume
                  </h3>
                  <p class="text-[14px] text-[var(--m-muted)]">
                    Custom character limits and dedicated onboarding
                  </p>
                </div>

                <div class="py-3.5 border-t border-[var(--m-border)] flex flex-col gap-1">
                  <h3 class="text-[14px] font-semibold text-[var(--m-ink)]">
                    Community
                  </h3>
                  <a
                    href="https://github.com/Mohitur669"
                    target="_blank"
                    rel="noopener noreferrer"
                    class="text-[14px] text-[var(--m-muted)] hover:text-[var(--m-cobalt-text)] transition-colors w-fit"
                  >
                    github.com/Mohitur669
                  </a>
                </div>
              </div>
            </div>

            <!-- Right: Form Card matching ExgfV.png -->
            <div class="w-full lg:w-[580px] shrink-0">
              <div
                class="bg-[var(--m-card)] rounded-[8px] border border-[var(--m-border)] p-6 sm:p-8"
              >
                <form (ngSubmit)="onSubmit()" #contactForm="ngForm" class="space-y-4">
                  @if (success()) {
                    <div
                      class="p-4 bg-[var(--m-tint-emerald)] text-[var(--m-emerald-text)] rounded-[6px] text-sm font-medium flex items-center gap-3 border border-[var(--m-border)]"
                    >
                      <svg class="w-5 h-5 shrink-0" fill="none" stroke="currentColor" viewBox="0 0 24 24" aria-hidden="true">
                        <path
                          stroke-linecap="round"
                          stroke-linejoin="round"
                          stroke-width="2.5"
                          d="M5 13l4 4L19 7"
                        ></path>
                      </svg>
                      Thanks for reaching out! We'll get back to you shortly.
                    </div>
                  }

                  @if (error()) {
                    <div
                      class="p-4 bg-[var(--m-tint-danger)] text-[var(--m-danger-text)] rounded-[6px] text-sm font-medium border border-[var(--m-border-danger)]"
                    >
                      {{ error() }}
                    </div>
                  }

                  @if (!success()) {
                    <div class="space-y-[18px]">
                      <div class="grid grid-cols-1 sm:grid-cols-2 gap-4">
                        <div>
                          <label
                            for="contact-firstName"
                            class="block text-xs font-semibold text-[var(--m-muted)] mb-1.5"
                            >First Name</label
                          >
                          <input
                            id="contact-firstName"
                            type="text"
                            name="firstName"
                            autocomplete="given-name"
                            [(ngModel)]="formData.firstName"
                            required
                            placeholder="John"
                            class="w-full h-[42px] px-3.5 rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] text-[var(--m-ink)] text-sm focus:outline-none focus:ring-2 focus:ring-[var(--m-halo)] focus:border-[var(--m-border-cobalt)] transition-colors"
                          />
                        </div>
                        <div>
                          <label
                            for="contact-lastName"
                            class="block text-xs font-semibold text-[var(--m-muted)] mb-1.5"
                            >Last Name</label
                          >
                          <input
                            id="contact-lastName"
                            type="text"
                            name="lastName"
                            autocomplete="family-name"
                            [(ngModel)]="formData.lastName"
                            required
                            placeholder="Doe"
                            class="w-full h-[42px] px-3.5 rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] text-[var(--m-ink)] text-sm focus:outline-none focus:ring-2 focus:ring-[var(--m-halo)] focus:border-[var(--m-border-cobalt)] transition-colors"
                          />
                        </div>
                      </div>
                      <div>
                        <div class="flex items-center justify-between mb-1.5">
                          <label
                            for="contact-email"
                            class="block text-xs font-semibold text-[var(--m-muted)]"
                            >Email Address</label
                          >
                          <span class="text-xs font-medium text-[var(--m-cobalt-text)]"
                            >Editable</span
                          >
                        </div>
                        <input
                          id="contact-email"
                          type="email"
                          name="email"
                          autocomplete="email"
                          [(ngModel)]="formData.email"
                          required
                          email
                          placeholder="user@example.com"
                          class="w-full h-[42px] px-3.5 rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] text-[var(--m-ink)] text-sm focus:outline-none focus:ring-2 focus:ring-[var(--m-halo)] focus:border-[var(--m-border-cobalt)] transition-colors"
                        />
                      </div>
                      <div>
                        <div class="flex items-center justify-between mb-1.5">
                          <label
                            class="block text-xs font-semibold text-[var(--m-muted)]"
                            >Topic</label
                          >
                          <span class="text-xs font-medium text-[var(--m-cobalt-text)]">Volume Inquiry</span>
                        </div>
                        <app-custom-dropdown
                          [options]="topicOptions"
                          [(value)]="formData.topic"
                          placeholder="Select a topic"
                        ></app-custom-dropdown>
                      </div>
                      <div>
                        <label
                          for="contact-message"
                          class="block text-xs font-semibold text-[var(--m-muted)] mb-1.5"
                          >Message</label
                        >
                        <textarea
                          id="contact-message"
                          name="message"
                          [(ngModel)]="formData.message"
                          required
                          minlength="10"
                          rows="4"
                          placeholder="Tell us about your monthly audio volume or SLA needs..."
                          class="w-full p-3.5 rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] text-[var(--m-ink)] text-sm focus:outline-none focus:ring-2 focus:ring-[var(--m-halo)] focus:border-[var(--m-border-cobalt)] transition-colors resize-none"
                        ></textarea>
                      </div>
                      <!-- Honeypot Field (Hidden from humans) -->
                      <div class="hidden" aria-hidden="true">
                        <input
                          type="text"
                          name="website"
                          [(ngModel)]="formData.website"
                          tabindex="-1"
                          autocomplete="off"
                        />
                      </div>
                      <button
                        type="submit"
                        [disabled]="!contactForm.valid || loading()"
                        class="w-full h-[44px] px-[18px] text-sm font-semibold text-white bg-[var(--m-cobalt)] hover:bg-[var(--m-cobalt-hover)] disabled:opacity-50 disabled:cursor-not-allowed rounded-[6px] transition-colors flex items-center justify-center gap-2"
                      >
                        @if (loading()) {
                          <svg class="w-4 h-4 motion-safe:animate-spin" fill="none" viewBox="0 0 24 24" aria-hidden="true">
                            <circle
                              class="opacity-25"
                              cx="12"
                              cy="12"
                              r="10"
                              stroke="currentColor"
                              stroke-width="4"
                            ></circle>
                            <path
                              class="opacity-75"
                              fill="currentColor"
                              d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4z"
                            ></path>
                          </svg>
                        }
                        {{ loading() ? 'Sending...' : 'Send Message' }}
                      </button>
                    </div>
                  }
                </form>
              </div>
            </div>
          </div>
        </div>
      </main>

      <app-footer></app-footer>
    </div>
  `,
})
export class ContactUsComponent implements OnInit {
  private http = inject(HttpClient);
  private toast = inject(ToastService);
  private route = inject(ActivatedRoute);
  private authService = inject(AuthService);

  topicOptions: DropdownOption[] = [
    { value: 'support', label: 'Technical Support' },
    { value: 'billing', label: 'Billing' },
    { value: 'enterprise', label: 'Enterprise Sales' },
    { value: 'feedback', label: 'Product Feedback' },
  ];

  formData = {
    firstName: '',
    lastName: '',
    email: '',
    topic: 'enterprise',
    message: '',
    website: '',
  };

  loading = signal(false);
  success = signal(false);
  error = signal('');

  ngOnInit() {
    // 1. Auto-populate from session if logged in
    if (this.authService.isLoggedIn()) {
      this.formData.email = this.authService.currentUserEmail() || '';

      // Attempt to split full username/name into first and last if available
      const fullName = this.authService.currentUser() || '';
      if (fullName.includes(' ')) {
        const parts = fullName.split(' ');
        this.formData.firstName = parts[0];
        this.formData.lastName = parts.slice(1).join(' ');
      } else {
        this.formData.firstName = fullName;
      }
    }

    // 2. Support pre-selecting topic via query params (e.g. /contact?topic=support)
    this.route.queryParams.subscribe((params) => {
      const topic = params['topic'];
      if (topic && this.topicOptions.find((o) => o.value === topic)) {
        this.formData.topic = topic;
      }
    });
  }

  onSubmit() {
    this.loading.set(true);
    this.error.set('');

    // Generate unique Request ID for replay protection
    const requestId = crypto.randomUUID();
    const headers = { 'X-Request-ID': requestId };

    this.http
      .post<{ message: string }>(`${environment.apiUrl}/api/contact`, this.formData, { headers })
      .subscribe({
        next: (res) => {
          this.loading.set(false);
          this.success.set(true);
          this.toast.show(res.message, 'success');

          // Wait for 2 seconds then reset the form and state
          setTimeout(() => {
            this.success.set(false);
            this.formData = {
              firstName: '',
              lastName: '',
              email: '',
              topic: 'enterprise',
              message: '',
              website: '',
            };
          }, 2000);
        },
        error: (err) => {
          this.loading.set(false);
          // Security: Return generic message even for validation errors to prevent enumeration
          const errorMessage =
            err.error?.message || 'Failed to send message. Please try again later.';
          this.error.set(errorMessage);
          this.toast.show(errorMessage, 'error');
        },
      });
  }
}
