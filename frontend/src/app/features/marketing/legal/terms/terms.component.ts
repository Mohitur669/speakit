import { Component } from '@angular/core';

import { NavbarComponent } from '../../../../shared/components/navbar/navbar.component';
import { FooterComponent } from '../../../../shared/components/footer/footer.component';

@Component({
  selector: 'app-terms',
  standalone: true,
  imports: [NavbarComponent, FooterComponent],
  template: `
    <div class="min-h-screen bg-[var(--m-bg)] text-[var(--m-ink)] flex flex-col">
      <app-navbar mode="public"></app-navbar>

      <main class="flex-1 py-12 lg:py-14">
        <div class="max-w-[780px] mx-auto px-4 sm:px-6">
          <div class="mb-6">
            <h1 class="font-display text-3xl sm:text-[40px] font-bold text-[var(--m-ink)] tracking-[-1px] mb-2">
              Terms of Service
            </h1>
            <p class="text-[13px] text-[var(--m-muted)]">Last updated: May 31, 2026 &middot; speakit.mohitur.com</p>
          </div>

          <div
            class="prose max-w-none text-[15px] text-[var(--m-muted)] leading-relaxed divide-y divide-[var(--m-border)]"
          >
            <p class="pb-5 text-[var(--m-ink)]">
              These Terms constitute a "Record" under the
              <strong class="text-[var(--m-ink)]">Information Technology Act, 2000</strong> and a legally binding contract under
              the <strong class="text-[var(--m-ink)]">Indian Contract Act, 1872</strong>.
            </p>

            <section class="py-5 space-y-2.5">
              <h2 class="font-display text-[18px] font-bold text-[var(--m-ink)]">
                1. User Account Responsibility
              </h2>
              <p>
                You are responsible for maintaining the confidentiality of your password. You agree to
                notify us immediately of any unauthorized use of your account. We reserve the right to
                suspend accounts that provide false information during signup.
              </p>
            </section>

            <section class="py-5 space-y-2.5">
              <h2 class="font-display text-[18px] font-bold text-[var(--m-ink)]">
                2. Prohibited Content (Rule 3(1)(b) Compliance)
              </h2>
              <p>
                In accordance with <strong class="text-[var(--m-ink)]">Rule 3(1)(b) of the IT Rules, 2021</strong>, you shall not
                host, display, or upload any text that:
              </p>
              <ul class="list-disc pl-6 space-y-1.5">
                <li>Belongs to another person without right.</li>
                <li>Is defamatory, obscene, pornographic, or invasive of another's privacy.</li>
                <li>Is harmful to minors or threatens the unity and integrity of India.</li>
                <li>Violates any law currently in force in India.</li>
              </ul>
              <p>
                Any violation will result in immediate termination of service and reporting to
                relevant authorities if required by law.
              </p>
            </section>

            <section class="py-5 space-y-2.5">
              <h2 class="font-display text-[18px] font-bold text-[var(--m-ink)]">
                3. Rate Limiting and Service Fair Use
              </h2>
              <p>
                SpeakIT employs <strong class="text-[var(--m-ink)]">Bucket4j</strong> to enforce rate limits per IP/User.
                Attempting to bypass these limits via scripts or multiple accounts is a breach of
                these Terms. For Free Plan users, the daily limit is dynamically set via our system
                parameters (currently 3 syntheses per day).
              </p>
            </section>

            <section class="py-5 space-y-2.5">
              <h2 class="font-display text-[18px] font-bold text-[var(--m-ink)]">
                4. Payments and Refunds
              </h2>
              <p>
                Payments for Pro plans are handled via <strong class="text-[var(--m-ink)]">Razorpay</strong>. All transactions are
                in <strong class="text-[var(--m-ink)]">Indian Rupees (INR)</strong>. Since this is a digital SaaS product with an
                immediate consumption nature, refunds are generally not provided once a synthesis has
                been performed, as per the
                <strong class="text-[var(--m-ink)]">Consumer Protection (e-Commerce) Rules, 2020</strong>.
              </p>
            </section>

            <section class="py-5 space-y-2.5">
              <h2 class="font-display text-[18px] font-bold text-[var(--m-ink)]">
                5. Governing Law
              </h2>
              <p>
                These Terms shall be governed by and constructed in accordance with the laws of India.
                Any disputes shall be subject to the exclusive jurisdiction of the courts in
                <strong class="text-[var(--m-ink)]">West Bengal</strong>.
              </p>
            </section>
          </div>
        </div>
      </main>

      <app-footer></app-footer>
    </div>
  `,
})
export class TermsComponent {}
