import { Component } from '@angular/core';

import { NavbarComponent } from '../../../../shared/components/navbar/navbar.component';
import { FooterComponent } from '../../../../shared/components/footer/footer.component';

@Component({
  selector: 'app-privacy',
  standalone: true,
  imports: [NavbarComponent, FooterComponent],
  template: `
    <div class="min-h-screen bg-[var(--m-bg)] text-[var(--m-ink)] flex flex-col">
      <app-navbar mode="public"></app-navbar>

      <main class="flex-1 py-12 lg:py-14">
        <div class="max-w-[780px] mx-auto px-4 sm:px-6">
          <div class="mb-6">
            <h1 class="font-display text-3xl sm:text-[40px] font-bold text-[var(--m-ink)] tracking-[-1px] mb-2">
              Privacy Policy
            </h1>
            <p class="text-[13px] text-[var(--m-muted)]">Last updated: May 31, 2026 &middot; speakit.mohitur.com</p>
          </div>

          <div
            class="prose max-w-none text-[15px] text-[var(--m-muted)] leading-relaxed divide-y divide-[var(--m-border)]"
          >
            <p class="pb-5 text-[var(--m-ink)]">
              SpeakIT (mohitur-speakit.vercel.app) values your trust. This Privacy Policy explains
              how we handle your personal data in accordance with the
              <strong class="text-[var(--m-ink)]">Digital Personal Data Protection Act, 2023 (DPDP Act)</strong> and the
              <strong class="text-[var(--m-ink)]"
                >Information Technology (Reasonable Security Practices and Procedures and Sensitive
                Personal Data or Information) Rules, 2011</strong
              >.
            </p>

            <section class="py-5 space-y-2.5">
              <h2 class="font-display text-[18px] font-bold text-[var(--m-ink)]">
                1. Consent and Data Collection
              </h2>
              <p>
                By creating an account or using our service, you provide your free, specific,
                informed, and unambiguous consent for us to process your data as required under
                <strong class="text-[var(--m-ink)]">Section 6 of the DPDP Act</strong>. We collect:
              </p>
              <ul class="list-disc pl-6 space-y-1.5">
                <li>
                  <strong class="text-[var(--m-ink)]">Account Information:</strong> Your username, email address, and phone number
                  (stored securely in our PostgreSQL database).
                </li>
                <li>
                  <strong class="text-[var(--m-ink)]">Input Content:</strong> The text you submit for Text-to-Speech conversion.
                </li>
                <li>
                  <strong class="text-[var(--m-ink)]">Usage Data:</strong> IP addresses and technical logs recorded by our Spring
                  Boot backend for rate limiting (Bucket4j) and security monitoring.
                </li>
              </ul>
            </section>

            <section class="py-5 space-y-2.5">
              <h2 class="font-display text-[18px] font-bold text-[var(--m-ink)]">
                2. Purpose of Processing
              </h2>
              <p>In line with "Purpose Limitation" requirements, your data is used strictly for:</p>
              <ul class="list-disc pl-6 space-y-1.5">
                <li>Authenticating your access to the SpeakIT dashboard.</li>
                <li>Generating audio files via AWS Polly.</li>
                <li>Enforcing daily synthesis limits based on your plan (Free/Pro).</li>
                <li>
                  Maintaining cybersecurity as per <strong class="text-[var(--m-ink)]">Section 43A of the IT Act, 2000</strong>.
                </li>
              </ul>
            </section>

            <section class="py-5 space-y-2.5">
              <h2 class="font-display text-[18px] font-bold text-[var(--m-ink)]">
                3. Data Residency and Third-Party Transfer
              </h2>
              <p>
                We process your data through <strong class="text-[var(--m-ink)]">Amazon Web Services (AWS)</strong>. To ensure
                compliance with Indian data sovereignty preferences, we utilize the
                <strong class="text-[var(--m-ink)]">ap-south-1 (Mumbai)</strong> region. Your input text is processed by AWS Polly
                to generate speech but is not used to train global AI models without separate consent.
              </p>
            </section>

            <section class="py-5 space-y-2.5">
              <h2 class="font-display text-[18px] font-bold text-[var(--m-ink)]">
                4. Data Security and Retention
              </h2>
              <p>
                We implement "Reasonable Security Practices" including password hashing and JWT-based
                session management. We retain your account data only as long as your account is
                active. You may request deletion of your data at any time by visiting your Profile
                Settings.
              </p>
            </section>

            <section class="py-5 space-y-2.5">
              <h2 class="font-display text-[18px] font-bold text-[var(--m-ink)]">
                5. Grievance Redressal
              </h2>
              <p>
                As mandated by <strong class="text-[var(--m-ink)]">Rule 3(11) of the IT Rules, 2021</strong>, if you have any
                complaints regarding data processing, please contact our Grievance Officer:
              </p>
              <div class="p-4 rounded-[6px] bg-[var(--m-sheet)] border border-[var(--m-border)] font-medium text-sm text-[var(--m-ink)] space-y-1">
                <div>Name: Mohd Mohitur Rahaman</div>
                <div>Email: grievance&#64;mohitur.com</div>
                <div>Jurisdiction: India</div>
              </div>
            </section>
          </div>
        </div>
      </main>

      <app-footer></app-footer>
    </div>
  `,
  styles: [
    `
      .prose h2 {
        scroll-margin-top: 6rem;
      }
    `,
  ],
})
export class PrivacyComponent {}
