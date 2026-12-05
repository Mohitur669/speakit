/**
 * Landing page component displaying marketing content,
 * feature highlights, pricing, and trust indicators.
 */
import { Component, inject, OnInit, signal, computed } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink, Router } from '@angular/router';
import { NavbarComponent } from '../../../shared/components/navbar/navbar.component';
import { FooterComponent } from '../../../shared/components/footer/footer.component';
import { RazorpayService } from '../../../core/services/razorpay.service';
import { AuthService } from '../../../core/auth/auth.service';
import { FeatureFlagService } from '../../../core/services/feature-flag.service';

@Component({
  selector: 'app-landing',
  standalone: true,
  imports: [CommonModule, RouterLink, NavbarComponent, FooterComponent],
  template: `
    <div class="min-h-screen bg-primary-50 dark:bg-primary-950 transition-colors duration-300">
      <app-navbar></app-navbar>

      <!-- Hero Section -->
      <section
        id="home"
        class="relative pt-16 md:pt-24 pb-20 md:pb-28 overflow-hidden scroll-mt-16"
      >
        <div
          class="absolute top-0 left-1/2 -translate-x-1/2 w-[720px] h-[480px] bg-[#6366F1]/5 dark:bg-[#6366F1]/10 rounded-full blur-[120px] -z-10"
        ></div>

        <div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
          <div class="text-center max-w-3xl mx-auto">
            <!-- Release Note Pill -->
            <div
              class="inline-flex items-center gap-2 px-4 py-2 rounded-full bg-white dark:bg-primary-900 border border-primary-200 dark:border-primary-800 shadow-sm mb-8 motion-safe:animate-fade-in"
            >
              <svg
                class="w-4 h-4 text-[#6366F1] dark:text-[#818CF8]"
                fill="none"
                stroke="currentColor"
                viewBox="0 0 24 24"
                aria-hidden="true"
              >
                <path
                  stroke-linecap="round"
                  stroke-linejoin="round"
                  stroke-width="2"
                  d="M3 5h12M9 3v2m1.048 9.5A18.022 18.022 0 016.412 9m6.088 9h7M11 21l5-10 5 10M12.751 5c1.738 0 3.147.162 4.249.448"
                ></path>
              </svg>
              <span class="text-sm font-medium text-primary-700 dark:text-primary-200"
                >Now supporting 10+ Indian Regional Languages</span
              >
            </div>

            <!-- Headline -->
            <h1
              class="text-4xl sm:text-5xl md:text-6xl font-bold text-primary-900 dark:text-white tracking-tight leading-[1.1] mb-6 motion-safe:animate-slide-up"
            >
              Transform text into
              <span class="text-[#6366F1] dark:text-[#818CF8]"> lifelike speech</span>
            </h1>

            <!-- Subheadline -->
            <p
              class="text-lg sm:text-xl text-primary-600 dark:text-primary-300 max-w-2xl mx-auto mb-10 motion-safe:animate-slide-up stagger-1"
            >
              AI voice generation and transcription featuring Indian Regional, Natural AI, and
              Neural voices for creators and teams.
            </p>

            <!-- CTAs -->
            <div
              class="flex flex-col sm:flex-row items-center justify-center gap-4 motion-safe:animate-slide-up stagger-2"
            >
              <button
                (click)="onStartTrial()"
                class="w-full sm:w-auto min-h-[48px] px-8 py-3 text-base font-semibold text-white bg-[#6366F1] hover:bg-[#4F46E5] rounded-xl shadow-sm transition-colors flex items-center justify-center gap-2"
              >
                {{ authService.currentUser() ? 'Go to Studio' : 'Start Free Trial' }}
                <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24" aria-hidden="true">
                  <path
                    stroke-linecap="round"
                    stroke-linejoin="round"
                    stroke-width="2"
                    d="M13 7l5 5m0 0l-5 5m5-5H6"
                  ></path>
                </svg>
              </button>
              <a
                [routerLink]="authService.currentUser() ? '/tts' : '/login'"
                class="w-full sm:w-auto min-h-[48px] px-8 py-3 text-base font-semibold text-primary-700 dark:text-primary-200 bg-white dark:bg-primary-900 hover:bg-primary-100 dark:hover:bg-primary-800 border border-primary-200 dark:border-primary-700 rounded-xl transition-colors flex items-center justify-center gap-2"
              >
                {{ authService.currentUser() ? 'Open App' : 'Sign In' }}
              </a>
            </div>
          </div>
        </div>
      </section>

      <!-- Supported Speech Engines Strip -->
      <div
        class="py-8 bg-white dark:bg-primary-900 border-y border-primary-100 dark:border-primary-800 transition-colors duration-300"
      >
        <div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
          <p
            class="text-xs font-semibold text-primary-500 dark:text-primary-400 mb-5 text-center"
          >
            Integrated Speech &amp; Billing Infrastructure
          </p>
          <div class="flex flex-wrap items-center justify-center gap-x-10 gap-y-4 text-sm sm:text-base font-semibold text-primary-600 dark:text-primary-300">
            <span>AWS Polly Neural</span>
            <span class="text-primary-300 dark:text-primary-700" aria-hidden="true">•</span>
            <span>Sarvam AI Regional</span>
            <span class="text-primary-300 dark:text-primary-700" aria-hidden="true">•</span>
            <span>ElevenLabs Natural</span>
            <span class="text-primary-300 dark:text-primary-700" aria-hidden="true">•</span>
            <span>Whisper / Speech-to-Text</span>
            <span class="text-primary-300 dark:text-primary-700" aria-hidden="true">•</span>
            <span>Razorpay Checkout</span>
          </div>
        </div>
      </div>

      <!-- Features Section -->
      <section
        id="features"
        class="py-12 sm:py-20 md:py-32 bg-primary-50 dark:bg-primary-950 scroll-mt-16 transition-colors duration-300"
      >
        <div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
          <div class="text-center max-w-2xl mx-auto mb-8 sm:mb-16">
            <h2 class="text-2xl sm:text-4xl font-bold text-primary-900 dark:text-white mb-4">
              Everything you need for voice creation
            </h2>
            <p class="text-sm sm:text-lg text-primary-600 dark:text-primary-400">
              From podcasts to regional content, create studio-quality voiceovers in minutes.
            </p>
          </div>
          <div class="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-3 gap-6 sm:gap-8">
            <!-- Row 1: Top priority & unique features -->
            <!-- Feature 1: Speech to Text -->
            <div
              class="p-8 rounded-2xl bg-white dark:bg-primary-900 border border-primary-200 dark:border-primary-700 hover:border-primary-300 dark:hover:border-primary-600 transition-colors"
            >
              <div
                class="w-11 h-11 rounded-xl bg-[#6366F1]/10 text-[#6366F1] dark:text-[#818CF8] flex items-center justify-center mb-6"
              >
                <svg
                  class="w-6 h-6"
                  fill="none"
                  stroke="currentColor"
                  viewBox="0 0 24 24"
                  aria-hidden="true"
                >
                  <path
                    stroke-linecap="round"
                    stroke-linejoin="round"
                    stroke-width="2"
                    d="M8 7h12m0 0l-4-4m4 4l-4 4m0 6H4m0 0l4 4m-4-8l4-4"
                  ></path>
                </svg>
              </div>
              <h3 class="text-xl font-semibold text-primary-900 dark:text-white mb-3">
                Speech-to-Text AI
              </h3>
              <p class="text-primary-600 dark:text-primary-300 text-sm leading-relaxed">
                Transcribe MP3, WAV, M4A, and OGG files up to 500MB with zero-persistence audio
                privacy.
              </p>
            </div>

            <!-- Feature 2: Indian Regional -->
            <div
              class="p-8 rounded-2xl bg-white dark:bg-primary-900 border border-primary-200 dark:border-primary-700 hover:border-primary-300 dark:hover:border-primary-600 transition-colors"
            >
              <div
                class="w-11 h-11 rounded-xl bg-amber-500/10 text-amber-600 dark:text-amber-400 flex items-center justify-center mb-6"
              >
                <svg
                  class="w-6 h-6"
                  fill="none"
                  stroke="currentColor"
                  viewBox="0 0 24 24"
                  aria-hidden="true"
                >
                  <path
                    stroke-linecap="round"
                    stroke-linejoin="round"
                    stroke-width="2"
                    d="M3 5h12M9 3v2m1.048 9.5A18.022 18.022 0 016.412 9m6.088 9h7M11 21l5-10 5 10M12.751 5c1.738 0 3.147.162 4.249.448"
                  ></path>
                </svg>
              </div>
              <h3 class="text-xl font-semibold text-primary-900 dark:text-white mb-3">
                Indian Regional Voices
              </h3>
              <p class="text-primary-600 dark:text-primary-300 text-sm leading-relaxed">
                Authentic voices for Hindi, Bengali, Tamil, Telugu, and regional Indian languages
                powered by Sarvam AI.
              </p>
            </div>

            <!-- Feature 3: Natural AI -->
            <div
              class="p-8 rounded-2xl bg-white dark:bg-primary-900 border border-primary-200 dark:border-primary-700 hover:border-primary-300 dark:hover:border-primary-600 transition-colors"
            >
              <div
                class="w-11 h-11 rounded-xl bg-[#6366F1]/10 text-[#6366F1] dark:text-[#818CF8] flex items-center justify-center mb-6"
              >
                <svg
                  class="w-6 h-6"
                  fill="none"
                  stroke="currentColor"
                  viewBox="0 0 24 24"
                  aria-hidden="true"
                >
                  <path
                    stroke-linecap="round"
                    stroke-linejoin="round"
                    stroke-width="2"
                    d="M19 11a7 7 0 01-7 7m0 0a7 7 0 01-7-7m7 7v4m0 0H8m4 0h4m-4-8a3 3 0 01-3-3V5a3 3 0 116 0v6a3 3 0 01-3 3z"
                  ></path>
                </svg>
              </div>
              <h3 class="text-xl font-semibold text-primary-900 dark:text-white mb-3">
                Natural AI Quality
              </h3>
              <p class="text-primary-600 dark:text-primary-300 text-sm leading-relaxed">
                Expressive intonation and realistic vocal delivery for scripts powered by ElevenLabs
                integration.
              </p>
            </div>

            <!-- Row 2: Important platform features -->
            <!-- Feature 4: Neural Engine -->
            <div
              class="p-8 rounded-2xl bg-white dark:bg-primary-900 border border-primary-200 dark:border-primary-700 hover:border-primary-300 dark:hover:border-primary-600 transition-colors"
            >
              <div
                class="w-11 h-11 rounded-xl bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 flex items-center justify-center mb-6"
              >
                <svg
                  class="w-6 h-6"
                  fill="none"
                  stroke="currentColor"
                  viewBox="0 0 24 24"
                  aria-hidden="true"
                >
                  <path
                    stroke-linecap="round"
                    stroke-linejoin="round"
                    stroke-width="2"
                    d="M13 10V3L4 14h7v7l9-11h-7z"
                  ></path>
                </svg>
              </div>
              <h3 class="text-xl font-semibold text-primary-900 dark:text-white mb-3">
                High-Speed Neural Engine
              </h3>
              <p class="text-primary-600 dark:text-primary-300 text-sm leading-relaxed">
                Generate global voices reliably through a low-latency AWS Polly neural synthesis
                pipeline.
              </p>
            </div>

            <!-- Feature 5: Developer API -->
            <div
              class="p-8 rounded-2xl bg-white dark:bg-primary-900 border border-primary-200 dark:border-primary-700 hover:border-primary-300 dark:hover:border-primary-600 transition-colors"
            >
              <div
                class="w-11 h-11 rounded-xl bg-[#6366F1]/10 text-[#6366F1] dark:text-[#818CF8] flex items-center justify-center mb-6"
              >
                <svg
                  class="w-6 h-6"
                  fill="none"
                  stroke="currentColor"
                  viewBox="0 0 24 24"
                  aria-hidden="true"
                >
                  <path
                    stroke-linecap="round"
                    stroke-linejoin="round"
                    stroke-width="2"
                    d="M10 20l4-16m4 4l4 4-4 4M6 16l-4-4 4-4"
                  ></path>
                </svg>
              </div>
              <h3 class="text-xl font-semibold text-primary-900 dark:text-white mb-3">
                Developer API Access
              </h3>
              <p class="text-primary-600 dark:text-primary-300 text-sm leading-relaxed">
                Integrate SpeakIT voice generation and transcription workflows directly into custom
                software and automations.
              </p>
            </div>

            <!-- Feature 6: Customization Studio -->
            <div
              class="p-8 rounded-2xl bg-white dark:bg-primary-900 border border-primary-200 dark:border-primary-700 hover:border-primary-300 dark:hover:border-primary-600 transition-colors"
            >
              <div
                class="w-11 h-11 rounded-xl bg-amber-500/10 text-amber-600 dark:text-amber-400 flex items-center justify-center mb-6"
              >
                <svg
                  class="w-6 h-6"
                  fill="none"
                  stroke="currentColor"
                  viewBox="0 0 24 24"
                  aria-hidden="true"
                >
                  <path
                    stroke-linecap="round"
                    stroke-linejoin="round"
                    stroke-width="2"
                    d="M12 6V4m0 2a2 2 0 100 4m0-4a2 2 0 110 4m-6 8a2 2 0 100-4m0 4a2 2 0 110-4m0 4v2m0-6V4m6 6v10m6-2a2 2 0 100-4m0 4a2 2 0 110-4m0 4v2m0-6V4"
                  ></path>
                </svg>
              </div>
              <h3 class="text-xl font-semibold text-primary-900 dark:text-white mb-3">
                Audio Customization
              </h3>
              <p class="text-primary-600 dark:text-primary-300 text-sm leading-relaxed">
                Adjust speech settings, preview audio before downloading, and export clean MP3
                files from the studio.
              </p>
            </div>
          </div>
        </div>
      </section>

      <!-- Platform Highlights Strip -->
      <section class="py-10 sm:py-14 bg-[#6366F1]">
        <div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
          <div class="grid grid-cols-2 md:grid-cols-4 gap-6 sm:gap-8">
            <div class="text-center">
              <div class="text-xl sm:text-3xl font-bold text-white mb-1">3 Engines</div>
              <div class="text-xs sm:text-sm text-white/85">Polly, Sarvam &amp; ElevenLabs</div>
            </div>
            <div class="text-center">
              <div class="text-xl sm:text-3xl font-bold text-white mb-1">500 MB</div>
              <div class="text-xs sm:text-sm text-white/85">Max Audio Upload Size</div>
            </div>
            <div class="text-center">
              <div class="text-xl sm:text-3xl font-bold text-white mb-1">
                Up to {{ enterpriseChars() }}
              </div>
              <div class="text-xs sm:text-sm text-white/85">Characters Per Request</div>
            </div>
            <div class="text-center">
              <div class="text-xl sm:text-3xl font-bold text-white mb-1">MP3 Export</div>
              <div class="text-xs sm:text-sm text-white/85">Included Across All Plans</div>
            </div>
          </div>
        </div>
      </section>

      <!-- Pricing Section -->
      <section
        id="pricing"
        class="pt-12 sm:pt-20 md:pt-32 pb-6 sm:pb-10 bg-primary-50 dark:bg-primary-950 scroll-mt-16 transition-colors duration-300"
      >
        <div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
          <div class="text-center max-w-2xl mx-auto mb-10 sm:mb-16">
            <h2 class="text-2xl sm:text-4xl font-bold text-primary-900 dark:text-white mb-4">
              Simple, transparent pricing
            </h2>
            <p class="text-sm sm:text-lg text-primary-600 dark:text-primary-400">
              Start free, upgrade when you need more.
            </p>
          </div>
          <div
            class="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-6 sm:gap-8 max-w-7xl mx-auto"
          >
            <!-- Free Plan -->
            <div
              class="p-8 rounded-2xl bg-white dark:bg-primary-900 border border-primary-200 dark:border-primary-700 flex flex-col"
            >
              <div class="text-sm font-medium text-primary-600 dark:text-primary-300 mb-2">Basic</div>
              <div class="flex items-baseline gap-1 mb-6">
                <span class="text-4xl font-bold text-primary-900 dark:text-white">Free</span>
              </div>
              <ul class="space-y-4 mb-8 flex-grow text-left">
                @for (feature of freeFeatures(); track feature) {
                  <li class="flex items-center gap-3 text-primary-600 dark:text-primary-300">
                    <svg
                      class="w-5 h-5 text-accent-500 shrink-0"
                      fill="none"
                      stroke="currentColor"
                      viewBox="0 0 24 24"
                      aria-hidden="true"
                    >
                      <path
                        stroke-linecap="round"
                        stroke-linejoin="round"
                        stroke-width="2"
                        d="M5 13l4 4L19 7"
                      ></path>
                    </svg>
                    {{ feature }}
                  </li>
                }
              </ul>
              <button
                (click)="onStartTrial()"
                [disabled]="authService.currentPlanType() === 'FREE' && authService.isLoggedIn()"
                [ngClass]="
                  authService.currentPlanType() === 'FREE' && authService.isLoggedIn()
                    ? 'bg-primary-100 dark:bg-primary-800 text-primary-500 cursor-not-allowed'
                    : 'bg-primary-900 dark:bg-white text-white dark:text-primary-900 hover:bg-primary-800 dark:hover:bg-primary-100'
                "
                class="w-full min-h-[44px] py-3 text-center font-semibold rounded-xl transition-colors text-sm flex items-center justify-center"
              >
                {{
                  authService.currentPlanType() === 'FREE' && authService.isLoggedIn()
                    ? 'Current Plan'
                    : authService.currentUser()
                      ? 'Go to App'
                      : 'Get Started'
                }}
              </button>
            </div>

            <!-- PRO Plan -->
            <div
              class="p-8 rounded-2xl bg-white dark:bg-primary-900 border border-primary-200 dark:border-primary-700 flex flex-col"
            >
              <div class="text-sm font-medium text-amber-700 dark:text-amber-400 mb-2">PRO</div>
              <div class="flex items-baseline gap-1 mb-6">
                <span class="text-4xl font-bold text-primary-900 dark:text-white"
                  >₹{{ proPrice() }}</span
                >
                <span class="text-primary-500 dark:text-primary-400">/mo</span>
              </div>
              <ul class="space-y-4 mb-8 flex-grow text-left">
                @for (feature of proFeatures(); track feature) {
                  <li class="flex items-center gap-3 text-primary-600 dark:text-primary-300">
                    <svg
                      class="w-5 h-5 text-accent-500 shrink-0"
                      fill="none"
                      stroke="currentColor"
                      viewBox="0 0 24 24"
                      aria-hidden="true"
                    >
                      <path
                        stroke-linecap="round"
                        stroke-linejoin="round"
                        stroke-width="2"
                        d="M5 13l4 4L19 7"
                      ></path>
                    </svg>
                    {{ feature }}
                  </li>
                }
              </ul>
              <button
                (click)="buyPlan('PRO', proPrice())"
                [disabled]="authService.currentPlanType() === 'PRO'"
                [ngClass]="
                  authService.currentPlanType() === 'PRO'
                    ? 'bg-primary-100 dark:bg-primary-800 text-primary-500 cursor-not-allowed'
                    : 'bg-[#6366F1] text-white hover:bg-[#4F46E5]'
                "
                class="w-full min-h-[44px] py-3 text-center font-semibold rounded-xl shadow-sm transition-colors text-sm flex items-center justify-center"
              >
                {{ authService.currentPlanType() === 'PRO' ? 'Current Plan' : 'Go PRO' }}
              </button>
            </div>

            <!-- Pro Plus Plan -->
            <div
              class="relative p-8 rounded-2xl bg-white dark:bg-primary-900 border-2 border-[#6366F1] flex flex-col shadow-sm"
            >
              <div
                class="absolute -top-3.5 left-1/2 -translate-x-1/2 px-4 py-1 bg-[#6366F1] text-white text-xs font-semibold rounded-full shadow-sm"
              >
                Recommended
              </div>
              <div class="text-sm font-medium text-[#6366F1] dark:text-[#818CF8] mb-2">Pro Plus</div>
              <div class="flex items-baseline gap-1 mb-6">
                <span class="text-4xl font-bold text-primary-900 dark:text-white"
                  >₹{{ proPlusPrice() }}</span
                >
                <span class="text-primary-500 dark:text-primary-400">/mo</span>
              </div>
              <ul class="space-y-4 mb-8 flex-grow text-left">
                @for (feature of proPlusFeatures(); track feature) {
                  <li class="flex items-center gap-3 text-primary-600 dark:text-primary-300">
                    <svg
                      class="w-5 h-5 text-accent-500 shrink-0"
                      fill="none"
                      stroke="currentColor"
                      viewBox="0 0 24 24"
                      aria-hidden="true"
                    >
                      <path
                        stroke-linecap="round"
                        stroke-linejoin="round"
                        stroke-width="2"
                        d="M5 13l4 4L19 7"
                      ></path>
                    </svg>
                    {{ feature }}
                  </li>
                }
              </ul>
              <button
                (click)="buyPlan('PRO_PLUS', proPlusPrice())"
                [disabled]="authService.currentPlanType() === 'PRO_PLUS'"
                [ngClass]="
                  authService.currentPlanType() === 'PRO_PLUS'
                    ? 'bg-primary-100 dark:bg-primary-800 text-primary-500 cursor-not-allowed'
                    : 'bg-[#6366F1] text-white hover:bg-[#4F46E5]'
                "
                class="w-full min-h-[44px] py-3 text-center font-semibold rounded-xl shadow-sm transition-colors text-sm flex items-center justify-center"
              >
                {{ authService.currentPlanType() === 'PRO_PLUS' ? 'Current Plan' : 'Go Pro Plus' }}
              </button>
            </div>

            <!-- Enterprise Plan -->
            <div
              class="p-8 rounded-2xl bg-white dark:bg-primary-900 border border-primary-200 dark:border-primary-700 flex flex-col"
            >
              <div class="text-sm font-medium text-primary-600 dark:text-primary-300 mb-2">Enterprise</div>
              <div class="flex items-baseline gap-1 mb-6">
                <span class="text-4xl font-bold text-primary-900 dark:text-white">Custom</span>
              </div>
              <ul class="space-y-4 mb-8 flex-grow text-left">
                @for (feature of enterpriseFeatures(); track feature) {
                  <li class="flex items-center gap-3 text-primary-600 dark:text-primary-300">
                    <svg
                      class="w-5 h-5 text-accent-500 shrink-0"
                      fill="none"
                      stroke="currentColor"
                      viewBox="0 0 24 24"
                      aria-hidden="true"
                    >
                      <path
                        stroke-linecap="round"
                        stroke-linejoin="round"
                        stroke-width="2"
                        d="M5 13l4 4L19 7"
                      ></path>
                    </svg>
                    {{ feature }}
                  </li>
                }
              </ul>
              <a
                [routerLink]="authService.currentPlanType() === 'ENTERPRISE' ? null : '/contact'"
                [queryParams]="{ topic: 'enterprise' }"
                [ngClass]="
                  authService.currentPlanType() === 'ENTERPRISE'
                    ? 'bg-primary-100 dark:bg-primary-800 text-primary-500 cursor-not-allowed pointer-events-none'
                    : 'bg-primary-900 dark:bg-white text-white dark:text-primary-900 hover:bg-primary-800 dark:hover:bg-primary-100'
                "
                class="w-full min-h-[44px] py-3 text-center font-semibold rounded-xl transition-colors text-sm flex items-center justify-center"
              >
                {{
                  authService.currentPlanType() === 'ENTERPRISE' ? 'Current Plan' : 'Contact Sales'
                }}
              </a>
            </div>
          </div>
        </div>
      </section>

      <!-- Plan Comparison Table Section -->
      <section
        id="compare"
        class="pt-6 sm:pt-10 pb-12 sm:pb-20 bg-primary-50 dark:bg-primary-950 scroll-mt-16 transition-colors duration-300"
      >
        <div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
          <div class="text-center mb-10 sm:mb-16">
            <h2 class="text-2xl sm:text-3xl font-bold text-primary-900 dark:text-white mb-4">
              Compare Plans
            </h2>
            <p class="text-primary-700 dark:text-primary-400 text-sm sm:text-base">
              Find the perfect plan for your voice creation needs.
            </p>
          </div>

          <div
            class="overflow-x-auto rounded-2xl border border-primary-200 dark:border-primary-800 shadow-xl bg-white dark:bg-primary-900"
          >
            <table class="w-full text-left border-collapse min-w-[800px]">
              <thead>
                <tr class="bg-primary-50 dark:bg-primary-800/50">
                  <th
                    class="p-6 text-sm font-bold text-primary-900 dark:text-white tracking-wider border-b border-primary-100 dark:border-primary-800"
                  >
                    Feature
                  </th>
                  <th
                    class="p-6 text-sm font-bold text-primary-900 dark:text-white tracking-wider text-center border-b border-primary-100 dark:border-primary-800"
                  >
                    Basic (Free)
                  </th>
                  <th
                    class="p-6 text-sm font-bold text-orange-500 tracking-wider text-center border-b border-primary-100 dark:border-primary-800"
                  >
                    Pro
                  </th>
                  <th
                    class="p-6 text-sm font-bold text-brand-blue tracking-wider text-center border-b border-primary-100 dark:border-primary-800"
                  >
                    Pro Plus
                  </th>
                  <th
                    class="p-6 text-sm font-bold text-primary-500 tracking-wider text-center border-b border-primary-100 dark:border-primary-800"
                  >
                    Enterprise
                  </th>
                </tr>
              </thead>
              <tbody class="divide-y divide-primary-100 dark:divide-primary-800">
                <!-- Voice Engines -->
                <tr>
                  <td class="p-6 text-sm font-medium text-primary-700 dark:text-primary-200">
                    Global AWS Voices
                  </td>
                  <td class="p-6 text-center">
                    <svg
                      class="w-5 h-5 text-emerald-500 mx-auto"
                      fill="none"
                      stroke="currentColor"
                      viewBox="0 0 24 24"
                    >
                      <path
                        stroke-linecap="round"
                        stroke-linejoin="round"
                        stroke-width="2"
                        d="M5 13l4 4L19 7"
                      ></path>
                    </svg>
                  </td>
                  <td class="p-6 text-center">
                    <svg
                      class="w-5 h-5 text-emerald-500 mx-auto"
                      fill="none"
                      stroke="currentColor"
                      viewBox="0 0 24 24"
                    >
                      <path
                        stroke-linecap="round"
                        stroke-linejoin="round"
                        stroke-width="2"
                        d="M5 13l4 4L19 7"
                      ></path>
                    </svg>
                  </td>
                  <td class="p-6 text-center">
                    <svg
                      class="w-5 h-5 text-emerald-500 mx-auto"
                      fill="none"
                      stroke="currentColor"
                      viewBox="0 0 24 24"
                    >
                      <path
                        stroke-linecap="round"
                        stroke-linejoin="round"
                        stroke-width="2"
                        d="M5 13l4 4L19 7"
                      ></path>
                    </svg>
                  </td>
                  <td class="p-6 text-center">
                    <svg
                      class="w-5 h-5 text-emerald-500 mx-auto"
                      fill="none"
                      stroke="currentColor"
                      viewBox="0 0 24 24"
                    >
                      <path
                        stroke-linecap="round"
                        stroke-linejoin="round"
                        stroke-width="2"
                        d="M5 13l4 4L19 7"
                      ></path>
                    </svg>
                  </td>
                </tr>
                <tr>
                  <td class="p-6 text-sm font-medium text-primary-700 dark:text-primary-200">
                    Indian Voices (Sarvam AI)
                  </td>
                  <td class="p-6 text-center">
                    <span class="text-primary-300 dark:text-primary-700">—</span>
                  </td>
                  <td class="p-6 text-center">
                    <svg
                      class="w-5 h-5 text-emerald-500 mx-auto"
                      fill="none"
                      stroke="currentColor"
                      viewBox="0 0 24 24"
                    >
                      <path
                        stroke-linecap="round"
                        stroke-linejoin="round"
                        stroke-width="2"
                        d="M5 13l4 4L19 7"
                      ></path>
                    </svg>
                  </td>
                  <td class="p-6 text-center">
                    <svg
                      class="w-5 h-5 text-emerald-500 mx-auto"
                      fill="none"
                      stroke="currentColor"
                      viewBox="0 0 24 24"
                    >
                      <path
                        stroke-linecap="round"
                        stroke-linejoin="round"
                        stroke-width="2"
                        d="M5 13l4 4L19 7"
                      ></path>
                    </svg>
                  </td>
                  <td class="p-6 text-center">
                    <svg
                      class="w-5 h-5 text-emerald-500 mx-auto"
                      fill="none"
                      stroke="currentColor"
                      viewBox="0 0 24 24"
                    >
                      <path
                        stroke-linecap="round"
                        stroke-linejoin="round"
                        stroke-width="2"
                        d="M5 13l4 4L19 7"
                      ></path>
                    </svg>
                  </td>
                </tr>
                <tr>
                  <td class="p-6 text-sm font-medium text-primary-700 dark:text-primary-200">
                    Natural AI (ElevenLabs)
                  </td>
                  <td class="p-6 text-center">
                    <span class="text-primary-300 dark:text-primary-700">—</span>
                  </td>
                  <td class="p-6 text-center">
                    <span class="text-primary-300 dark:text-primary-700">—</span>
                  </td>
                  <td class="p-6 text-center">
                    <svg
                      class="w-5 h-5 text-emerald-500 mx-auto"
                      fill="none"
                      stroke="currentColor"
                      viewBox="0 0 24 24"
                    >
                      <path
                        stroke-linecap="round"
                        stroke-linejoin="round"
                        stroke-width="2"
                        d="M5 13l4 4L19 7"
                      ></path>
                    </svg>
                  </td>
                  <td class="p-6 text-center">
                    <svg
                      class="w-5 h-5 text-emerald-500 mx-auto"
                      fill="none"
                      stroke="currentColor"
                      viewBox="0 0 24 24"
                    >
                      <path
                        stroke-linecap="round"
                        stroke-linejoin="round"
                        stroke-width="2"
                        d="M5 13l4 4L19 7"
                      ></path>
                    </svg>
                  </td>
                </tr>
                <tr>
                  <td class="p-6 text-sm font-medium text-primary-700 dark:text-primary-200">
                    Speech-to-Text AI
                  </td>
                  <td class="p-6 text-center">
                    <span class="text-primary-300 dark:text-primary-700">—</span>
                  </td>
                  <td class="p-6 text-center">
                    <span class="text-primary-300 dark:text-primary-700">—</span>
                  </td>
                  <td class="p-6 text-center">
                    <svg
                      class="w-5 h-5 text-emerald-500 mx-auto"
                      fill="none"
                      stroke="currentColor"
                      viewBox="0 0 24 24"
                    >
                      <path
                        stroke-linecap="round"
                        stroke-linejoin="round"
                        stroke-width="2"
                        d="M5 13l4 4L19 7"
                      ></path>
                    </svg>
                  </td>
                  <td class="p-6 text-center">
                    <svg
                      class="w-5 h-5 text-emerald-500 mx-auto"
                      fill="none"
                      stroke="currentColor"
                      viewBox="0 0 24 24"
                    >
                      <path
                        stroke-linecap="round"
                        stroke-linejoin="round"
                        stroke-width="2"
                        d="M5 13l4 4L19 7"
                      ></path>
                    </svg>
                  </td>
                </tr>

                <!-- Limits -->
                <tr>
                  <td class="p-6 text-sm font-medium text-primary-700 dark:text-primary-200">
                    Characters per request
                  </td>
                  <td
                    class="p-6 text-center text-sm font-bold text-primary-600 dark:text-primary-300"
                  >
                    {{ freeChars() }}
                  </td>
                  <td
                    class="p-6 text-center text-sm font-bold text-primary-600 dark:text-primary-300"
                  >
                    {{ proChars() }}
                  </td>
                  <td
                    class="p-6 text-center text-sm font-bold text-primary-600 dark:text-primary-300"
                  >
                    {{ proPlusChars() }}
                  </td>
                  <td
                    class="p-6 text-center text-sm font-bold text-primary-600 dark:text-primary-300"
                  >
                    {{ enterpriseChars() }}+
                  </td>
                </tr>
                <tr>
                  <td class="p-6 text-sm font-medium text-primary-700 dark:text-primary-200">
                    Daily syntheses
                  </td>
                  <td
                    class="p-6 text-center text-sm font-bold text-primary-600 dark:text-primary-300"
                  >
                    {{ freeDailyLimit() }}
                  </td>
                  <td class="p-6 text-center text-sm font-bold text-emerald-500">Unlimited</td>
                  <td class="p-6 text-center text-sm font-bold text-emerald-500">Unlimited</td>
                  <td class="p-6 text-center text-sm font-bold text-emerald-500">Unlimited</td>
                </tr>

                <!-- Additional Features -->
                <tr>
                  <td class="p-6 text-sm font-medium text-primary-700 dark:text-primary-200">
                    MP3 Downloads
                  </td>
                  <td class="p-6 text-center">
                    <svg
                      class="w-5 h-5 text-emerald-500 mx-auto"
                      fill="none"
                      stroke="currentColor"
                      viewBox="0 0 24 24"
                    >
                      <path
                        stroke-linecap="round"
                        stroke-linejoin="round"
                        stroke-width="2"
                        d="M5 13l4 4L19 7"
                      ></path>
                    </svg>
                  </td>
                  <td class="p-6 text-center">
                    <svg
                      class="w-5 h-5 text-emerald-500 mx-auto"
                      fill="none"
                      stroke="currentColor"
                      viewBox="0 0 24 24"
                    >
                      <path
                        stroke-linecap="round"
                        stroke-linejoin="round"
                        stroke-width="2"
                        d="M5 13l4 4L19 7"
                      ></path>
                    </svg>
                  </td>
                  <td class="p-6 text-center">
                    <svg
                      class="w-5 h-5 text-emerald-500 mx-auto"
                      fill="none"
                      stroke="currentColor"
                      viewBox="0 0 24 24"
                    >
                      <path
                        stroke-linecap="round"
                        stroke-linejoin="round"
                        stroke-width="2"
                        d="M5 13l4 4L19 7"
                      ></path>
                    </svg>
                  </td>
                  <td class="p-6 text-center">
                    <svg
                      class="w-5 h-5 text-emerald-500 mx-auto"
                      fill="none"
                      stroke="currentColor"
                      viewBox="0 0 24 24"
                    >
                      <path
                        stroke-linecap="round"
                        stroke-linejoin="round"
                        stroke-width="2"
                        d="M5 13l4 4L19 7"
                      ></path>
                    </svg>
                  </td>
                </tr>
                <tr>
                  <td class="p-6 text-sm font-medium text-primary-700 dark:text-primary-200">
                    Support
                  </td>
                  <td class="p-6 text-center text-xs text-primary-500">Community</td>
                  <td class="p-6 text-center text-xs text-primary-500">Standard</td>
                  <td class="p-6 text-center text-xs font-bold text-brand-blue">Priority</td>
                  <td class="p-6 text-center text-xs font-bold text-primary-900 dark:text-white">
                    Dedicated Account Manager
                  </td>
                </tr>
                <tr>
                  <td class="p-6 text-sm font-medium text-primary-700 dark:text-primary-200">
                    API Access
                  </td>
                  <td class="p-6 text-center">
                    <span class="text-primary-300 dark:text-primary-700">—</span>
                  </td>
                  <td class="p-6 text-center">
                    <span class="text-primary-300 dark:text-primary-700">—</span>
                  </td>
                  <td class="p-6 text-center">
                    <span class="text-primary-300 dark:text-primary-700">—</span>
                  </td>
                  <td class="p-6 text-center">
                    <svg
                      class="w-5 h-5 text-emerald-500 mx-auto"
                      fill="none"
                      stroke="currentColor"
                      viewBox="0 0 24 24"
                    >
                      <path
                        stroke-linecap="round"
                        stroke-linejoin="round"
                        stroke-width="2"
                        d="M5 13l4 4L19 7"
                      ></path>
                    </svg>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
        </div>
      </section>

      <app-footer></app-footer>
    </div>
  `,
})
export class LandingComponent implements OnInit {
  private razorpay = inject(RazorpayService);
  private router = inject(Router);
  authService = inject(AuthService);
  featureFlags = inject(FeatureFlagService);

  proPrice = computed(() => Number(this.featureFlags.getCached('PRO_PLAN_PRICE_INR', '1')));
  proPlusPrice = computed(() =>
    Number(this.featureFlags.getCached('PRO_PLUS_PLAN_PRICE_INR', '2')),
  );

  // Computed signals for features (Cached Track)
  freeFeatures = computed(() => this.getPlanFeatures('FREE'));
  proFeatures = computed(() => this.getPlanFeatures('PRO'));
  proPlusFeatures = computed(() => this.getPlanFeatures('PRO_PLUS'));
  enterpriseFeatures = computed(() => this.getPlanFeatures('ENTERPRISE'));

  // Computed signals for limits in comparison table
  freeChars = computed(() => this.featureFlags.getCached('MAX_FREE_CHARACTERS', '100'));
  proChars = computed(() => this.featureFlags.getCached('MAX_PRO_CHARACTERS', '200'));
  proPlusChars = computed(() => this.featureFlags.getCached('MAX_PRO_PLUS_CHARACTERS', '500'));
  enterpriseChars = computed(() =>
    this.featureFlags.getCached('MAX_ENTERPRISE_CHARACTERS', '2000'),
  );
  freeDailyLimit = computed(() => this.featureFlags.getCached('FREE_PLAN_SYNTHESIZE_LIMIT', '5'));

  private getPlanFeatures(plan: string): string[] {
    const raw = this.featureFlags.getCached(`${plan}_PLAN_FEATURES`, '');
    return raw
      ? raw
          .split(';')
          .map((f) => f.trim())
          .filter((f) => f)
      : [];
  }

  async ngOnInit() {
    // Combine everything into ONE batch request for maximum speed
    // Computed signals will auto-update when this finishes
    await this.featureFlags.init([
      'MAX_FREE_CHARACTERS',
      'MAX_PRO_CHARACTERS',
      'MAX_PRO_PLUS_CHARACTERS',
      'ENABLE_RAZORPAY',
      'FREE_PLAN_FEATURES',
      'PRO_PLAN_FEATURES',
      'PRO_PLUS_PLAN_FEATURES',
      'ENTERPRISE_PLAN_FEATURES',
      'PRO_PLAN_PRICE_INR',
      'PRO_PLUS_PLAN_PRICE_INR',
      'FREE_PLAN_SYNTHESIZE_LIMIT',
    ]);
  }

  buyPlan(plan: string, amount: number) {
    if (this.authService.isLoggedIn()) {
      this.razorpay.initiatePayment(plan, amount);
    } else {
      this.router.navigate(['/signup'], { queryParams: { plan } });
    }
  }

  onStartTrial() {
    if (this.authService.isLoggedIn()) {
      this.router.navigate(['/tts']);
    } else {
      this.router.navigate(['/signup']);
    }
  }

  onStartTranscribing() {
    if (this.authService.isLoggedIn()) {
      this.router.navigate(['/stt']);
    } else {
      this.router.navigate(['/signup'], { queryParams: { redirect: '/stt' } });
    }
  }
}
