/**
 * Landing page component displaying marketing content,
 * feature highlights, pricing, and trust indicators.
 */
import {
  Component,
  inject,
  OnInit,
  OnDestroy,
  AfterViewInit,
  ViewChild,
  ElementRef,
  signal,
  computed,
  PLATFORM_ID,
} from '@angular/core';
import { CommonModule, isPlatformBrowser } from '@angular/common';
import { RouterLink, Router } from '@angular/router';
import { NavbarComponent } from '../../../shared/components/navbar/navbar.component';
import { FooterComponent } from '../../../shared/components/footer/footer.component';
import { RazorpayService } from '../../../core/services/razorpay.service';
import { AuthService } from '../../../core/auth/auth.service';
import { FeatureFlagService } from '../../../core/services/feature-flag.service';

interface HeroSample {
  id: 'indian' | 'neural' | 'broadcast';
  label: string;
  voice: string;
  spec: string;
  quote: string;
  status: string;
}

@Component({
  selector: 'app-landing',
  standalone: true,
  imports: [CommonModule, RouterLink, NavbarComponent, FooterComponent],
  template: `
    <div class="min-h-screen bg-[var(--m-bg)] text-[var(--m-ink)] flex flex-col">
      <app-navbar mode="public"></app-navbar>

      <!-- Hero Split with Fluid Acoustic Wave Dot Matrix -->
      <section
        id="home"
        (mousemove)="onHeroMouseMove($event)"
        (mouseleave)="onHeroMouseLeave()"
        class="relative w-full min-h-[492px] bg-[var(--m-hero)] border-b border-[var(--m-border)] overflow-hidden scroll-mt-16 flex items-center"
      >
        <!-- Fluid Halo Glows & Interactive Canvas Wave Matrix -->
        <div
          class="pointer-events-none absolute left-[32%] top-[40px] w-[480px] h-[360px] rounded-full blur-[36px] bg-[var(--m-halo)]"
          aria-hidden="true"
        ></div>
        <div
          class="pointer-events-none absolute left-[64%] top-[120px] w-[420px] h-[320px] rounded-full blur-[32px] bg-[#60A5FA]/10"
          aria-hidden="true"
        ></div>
        <canvas
          #waveCanvas
          class="pointer-events-none absolute inset-0 w-full h-full"
          aria-hidden="true"
        ></canvas>

        <!-- Hero Content Row -->
        <div class="relative z-10 w-full max-w-[1440px] mx-auto px-4 sm:px-8 lg:px-[72px] py-14 lg:py-16">
          <div class="flex flex-col lg:flex-row items-center gap-10 lg:gap-[56px]">
            <!-- Hero Copy Col -->
            <div class="flex-1 w-full flex flex-col gap-[22px] items-start text-left">
              <h1
                class="font-display text-4xl sm:text-[48px] lg:text-[52px] lg:leading-[56px] font-bold text-[var(--m-ink)] tracking-[-1.4px]"
              >
                Voice synthesis and transcription built for regional scale.
              </h1>
              <p
                class="text-[17px] sm:text-[18px] leading-[28px] text-[var(--m-muted)] max-w-[540px]"
              >
                Produce broadcast narration in 30+ Indian and global languages, convert long PDFs into
                audiobooks, and capture live speech with low-latency accuracy.
              </p>
              <div class="flex flex-wrap items-center gap-[14px] pt-[6px]">
                <button
                  type="button"
                  (click)="onStartTrial()"
                  class="h-[46px] px-[22px] inline-flex items-center justify-center rounded-[6px] bg-[var(--m-cobalt)] hover:bg-[var(--m-cobalt-hover)] text-white text-[15px] font-semibold transition-colors whitespace-nowrap"
                >
                  Open Studio
                </button>
                <a
                  routerLink="/"
                  fragment="pricing"
                  class="h-[46px] px-[22px] inline-flex items-center justify-center rounded-[6px] bg-[var(--m-control)] hover:bg-[var(--m-sheet)] border border-[var(--m-border)] text-[var(--m-ink)] text-[15px] font-medium transition-colors whitespace-nowrap"
                >
                  View Pricing
                </a>
              </div>
            </div>

            <!-- Acoustic Preview Deck -->
            <div
              class="w-full lg:w-[560px] shrink-0 bg-[#111318] border border-[#272E3D] rounded-[8px] p-6 flex flex-col gap-[18px] text-white"
            >
              <!-- Engine Pills + Status -->
              <div class="flex flex-wrap items-center justify-between gap-3 pb-[14px] border-b border-[#2E3440]">
                <div class="flex flex-wrap items-center gap-1.5" role="tablist" aria-label="Sample voice modes">
                  @for (sample of heroSamples; track sample.id) {
                    <button
                      type="button"
                      role="tab"
                      [attr.aria-selected]="activeSampleId() === sample.id"
                      (click)="selectHeroSample(sample.id)"
                      class="px-3 py-1.5 rounded-[4px] text-xs transition-colors"
                      [class]="
                        activeSampleId() === sample.id
                          ? 'bg-[#0F52BA] text-white font-semibold'
                          : 'bg-[#1C2029] text-[#A6ADBB] hover:text-white font-medium'
                      "
                    >
                      {{ sample.label }}
                    </button>
                  }
                </div>
                <div class="flex items-center gap-1.5 shrink-0">
                  <span class="w-[7px] h-[7px] rounded-full bg-[#0D9468]" aria-hidden="true"></span>
                  <span class="text-xs font-medium text-[#D1D6DF]">{{ activeSample().status }}</span>
                </div>
              </div>

              <!-- Deck Quote Box -->
              <div class="bg-[#181B22] rounded-[6px] p-4 flex flex-col gap-2">
                <div class="flex items-center justify-between gap-2">
                  <span class="text-[13px] font-semibold text-white">{{ activeSample().voice }}</span>
                  <span class="text-xs font-medium text-[#A6ADBB]">{{ activeSample().spec }}</span>
                </div>
                <p class="text-[15px] leading-[23px] text-[#DCE0E6]">
                  {{ activeSample().quote }}
                </p>
              </div>

              <!-- Deck Transport -->
              <div class="bg-[#181B22] border border-[#2E3440] rounded-[6px] px-3.5 py-3 flex items-center gap-3.5">
                <button
                  type="button"
                  (click)="toggleDeckPlay()"
                  [attr.aria-label]="deckPlaying() ? 'Pause sample preview' : 'Play sample preview'"
                  class="w-[34px] h-[34px] shrink-0 rounded-full bg-[#0F52BA] hover:bg-[#1D63D8] flex items-center justify-center transition-colors"
                >
                  @if (deckPlaying()) {
                    <svg class="w-3.5 h-3.5 text-white" fill="currentColor" viewBox="0 0 16 16">
                      <rect x="3" y="2" width="3.5" height="12" rx="1"></rect>
                      <rect x="9.5" y="2" width="3.5" height="12" rx="1"></rect>
                    </svg>
                  } @else {
                    <svg class="w-3.5 h-3.5 text-white ml-0.5" fill="currentColor" viewBox="0 0 16 16">
                      <path d="M4 2.5v11l9-5.5-9-5.5z"></path>
                    </svg>
                  }
                </button>
                <div class="flex-1 h-[26px] flex items-center justify-between gap-1" aria-hidden="true">
                  @for (bar of waveBars(); track $index) {
                    <span
                      class="w-[3px] rounded-[1px] transition-[height,background-color] duration-150"
                      [style.height.px]="bar.height"
                      [class]="bar.active ? 'bg-[#0F52BA]' : 'bg-[#3E4552]'"
                    ></span>
                  }
                </div>
                <span class="text-xs font-medium text-[#DCE0E6] tabular-nums shrink-0">{{ deckTimeLabel() }}</span>
              </div>

              <!-- Spectrum Metrics Bar -->
              <div class="bg-[#13161D] border border-[#262A34] rounded-[6px] px-3.5 py-2.5 flex flex-wrap items-center justify-between gap-3">
                <div class="flex items-center gap-3.5 text-xs">
                  <span class="font-semibold text-white">24 kHz PCM</span>
                  <span class="text-[#9BA2B0]">Latency &lt;180ms</span>
                  <span class="text-[#9BA2B0]">30+ Languages</span>
                </div>
                <div class="flex items-center gap-1" aria-hidden="true">
                  <span class="w-[3px] h-2 bg-[#0D9468] rounded-[1px]"></span>
                  <span class="w-[3px] h-3.5 bg-[#0D9468] rounded-[1px]"></span>
                  <span class="w-[3px] h-2.5 bg-[#0D9468] rounded-[1px]"></span>
                  <span class="w-[3px] h-4 bg-[#0D9468] rounded-[1px]"></span>
                  <span class="text-[11px] font-semibold text-[#0D9468] ml-1">LIVE STREAM</span>
                </div>
              </div>
            </div>
          </div>
        </div>
      </section>

      <!-- Capabilities Bento Section -->
      <section
        id="features"
        class="w-full bg-[var(--m-sheet)] border-b border-[var(--m-border)] py-12 scroll-mt-16"
      >
        <div class="max-w-[1440px] mx-auto px-4 sm:px-8 lg:px-[72px] flex flex-col gap-6">
          <div class="flex flex-col sm:flex-row sm:items-end justify-between gap-2">
            <h2 class="font-display text-[28px] font-bold tracking-[-0.6px] text-[var(--m-ink)]">
              Voice and transcription capabilities
            </h2>
            <span class="text-[14px] font-medium text-[var(--m-muted)]">
              Over 300 voices across 30 languages
            </span>
          </div>

          <div class="grid grid-cols-1 md:grid-cols-3 gap-5">
            <!-- Card 1 -->
            <div class="group min-h-[204px] p-6 rounded-[8px] bg-[var(--m-card)] border border-[var(--m-border)] hover:border-[var(--m-border-cobalt)] hover:bg-[var(--m-tint-cobalt)]/35 hover:-translate-y-0.5 hover:shadow-[0_10px_24px_rgba(15,82,186,0.08)] transition-[transform,border-color,background-color,box-shadow] motion-reduce:transition-none duration-200 flex flex-col justify-between gap-4">
              <div class="flex flex-col gap-3.5">
                <div class="flex items-center justify-between gap-2">
                  <div class="w-9 h-9 rounded-[6px] bg-[var(--m-tint-cobalt)] border border-[var(--m-border-cobalt)]/30 text-[var(--m-cobalt-text)] flex items-center justify-center shrink-0">
                    <svg class="w-[18px] h-[18px]" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" viewBox="0 0 24 24" aria-hidden="true">
                      <path d="M3 5h12M9 3v2m1.048 9.5A18.022 18.022 0 016.412 9m6.088 9h7M11 21l5-10 5 10M12.751 5c1.738 0 3.147.162 4.249.448"></path>
                    </svg>
                  </div>
                  <span class="px-2.5 py-1 rounded-[4px] bg-[var(--m-tint-cobalt)] border border-[var(--m-border-cobalt)]/25 text-[11.5px] font-semibold text-[var(--m-cobalt-text)]">10+ Hindi/Reg</span>
                </div>
                <div class="flex flex-col gap-1.5">
                  <h3 class="font-display text-[18px] font-semibold text-[var(--m-ink)] group-hover:text-[var(--m-cobalt-text)] transition-colors">Indian Regional Voices</h3>
                  <p class="text-[14px] leading-[21px] text-[var(--m-muted)]">
                    Conversational speech in Hindi, Bengali, Tamil, Telugu, and regional Indian languages with adjustable pace.
                  </p>
                </div>
              </div>
              <div class="pt-3 border-t border-[var(--m-border)] flex items-center justify-between text-xs font-medium text-[var(--m-muted)] group-hover:text-[var(--m-cobalt-text)] transition-colors">
                <span>Sarvam AI Engine</span>
                <svg class="w-3.5 h-3.5 group-hover:translate-x-1 transition-transform" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24" aria-hidden="true"><path stroke-linecap="round" stroke-linejoin="round" d="M5 12h14M13 6l6 6-6 6"/></svg>
              </div>
            </div>

            <!-- Card 2 -->
            <div class="group min-h-[204px] p-6 rounded-[8px] bg-[var(--m-card)] border border-[var(--m-border)] hover:border-[var(--m-border-cobalt)] hover:bg-[var(--m-tint-cobalt)]/35 hover:-translate-y-0.5 hover:shadow-[0_10px_24px_rgba(15,82,186,0.08)] transition-[transform,border-color,background-color,box-shadow] motion-reduce:transition-none duration-200 flex flex-col justify-between gap-4">
              <div class="flex flex-col gap-3.5">
                <div class="flex items-center justify-between gap-2">
                  <div class="w-9 h-9 rounded-[6px] bg-[var(--m-tint-emerald)] border border-[var(--m-emerald-text)]/25 text-[var(--m-emerald-text)] flex items-center justify-center shrink-0">
                    <svg class="w-[18px] h-[18px]" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" viewBox="0 0 24 24" aria-hidden="true">
                      <path d="M12 1a3 3 0 00-3 3v8a3 3 0 006 0V4a3 3 0 00-3-3z M19 10v1a7 7 0 01-14 0v-1 M12 18v4 M8 22h8"></path>
                    </svg>
                  </div>
                  <span class="px-2.5 py-1 rounded-[4px] bg-[var(--m-tint-emerald)] border border-[var(--m-emerald-text)]/25 text-[11.5px] font-semibold text-[var(--m-emerald-text)]">Real-Time</span>
                </div>
                <div class="flex flex-col gap-1.5">
                  <h3 class="font-display text-[18px] font-semibold text-[var(--m-ink)] group-hover:text-[var(--m-cobalt-text)] transition-colors">Live Speech-to-Text</h3>
                  <p class="text-[14px] leading-[21px] text-[var(--m-muted)]">
                    Real-time microphone dictation, two-speaker turn translation, transliteration, and SRT, VTT, and MD exports.
                  </p>
                </div>
              </div>
              <div class="pt-3 border-t border-[var(--m-border)] flex items-center justify-between text-xs font-medium text-[var(--m-muted)] group-hover:text-[var(--m-emerald-text)] transition-colors">
                <span>SRT, VTT &amp; MD Exports</span>
                <svg class="w-3.5 h-3.5 group-hover:translate-x-1 transition-transform" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24" aria-hidden="true"><path stroke-linecap="round" stroke-linejoin="round" d="M5 12h14M13 6l6 6-6 6"/></svg>
              </div>
            </div>

            <!-- Card 3 -->
            <div class="group min-h-[204px] p-6 rounded-[8px] bg-[var(--m-card)] border border-[var(--m-border)] hover:border-[var(--m-border-cobalt)] hover:bg-[var(--m-tint-cobalt)]/35 hover:-translate-y-0.5 hover:shadow-[0_10px_24px_rgba(15,82,186,0.08)] transition-[transform,border-color,background-color,box-shadow] motion-reduce:transition-none duration-200 flex flex-col justify-between gap-4">
              <div class="flex flex-col gap-3.5">
                <div class="flex items-center justify-between gap-2">
                  <div class="w-9 h-9 rounded-[6px] bg-[var(--m-tint-cobalt)] border border-[var(--m-border-cobalt)]/30 text-[var(--m-cobalt-text)] flex items-center justify-center shrink-0">
                    <svg class="w-[18px] h-[18px]" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" viewBox="0 0 24 24" aria-hidden="true">
                      <path d="M9 12h6m-6 4h6m2 5H7a2 2 0 01-2-2V5a2 2 0 012-2h5.586a1 1 0 01.707.293l5.414 5.414a1 1 0 01.293.707V19a2 2 0 01-2 2z"></path>
                    </svg>
                  </div>
                  <span class="px-2.5 py-1 rounded-[4px] bg-[var(--m-tint-cobalt)] border border-[var(--m-border-cobalt)]/25 text-[11.5px] font-semibold text-[var(--m-cobalt-text)]">Async PDF</span>
                </div>
                <div class="flex flex-col gap-1.5">
                  <h3 class="font-display text-[18px] font-semibold text-[var(--m-ink)] group-hover:text-[var(--m-cobalt-text)] transition-colors">Long-Form PDF Audiobook Jobs</h3>
                  <p class="text-[14px] leading-[21px] text-[var(--m-muted)]">
                    Analyze multi-page PDFs, preview character budgets upfront, and synthesize full audio asynchronously.
                  </p>
                </div>
              </div>
              <div class="pt-3 border-t border-[var(--m-border)] flex items-center justify-between text-xs font-medium text-[var(--m-muted)] group-hover:text-[var(--m-cobalt-text)] transition-colors">
                <span>Up to 500 Pages</span>
                <svg class="w-3.5 h-3.5 group-hover:translate-x-1 transition-transform" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24" aria-hidden="true"><path stroke-linecap="round" stroke-linejoin="round" d="M5 12h14M13 6l6 6-6 6"/></svg>
              </div>
            </div>

            <!-- Card 4 -->
            <div class="group min-h-[204px] p-6 rounded-[8px] bg-[var(--m-card)] border border-[var(--m-border)] hover:border-[var(--m-emerald-text)]/50 hover:bg-[var(--m-tint-emerald)]/35 hover:-translate-y-0.5 hover:shadow-[0_10px_24px_rgba(13,148,104,0.08)] transition-[transform,border-color,background-color,box-shadow] motion-reduce:transition-none duration-200 flex flex-col justify-between gap-4">
              <div class="flex flex-col gap-3.5">
                <div class="flex items-center justify-between gap-2">
                  <div class="w-9 h-9 rounded-[6px] bg-[var(--m-tint-emerald)] border border-[var(--m-emerald-text)]/25 text-[var(--m-emerald-text)] flex items-center justify-center shrink-0">
                    <svg class="w-[18px] h-[18px]" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" viewBox="0 0 24 24" aria-hidden="true">
                      <path d="M4 21v-7M4 10V3M12 21v-9M12 8V3M20 21v-5M20 12V3M2 14h4M10 8h4M18 16h4"></path>
                    </svg>
                  </div>
                  <span class="px-2.5 py-1 rounded-[4px] bg-[var(--m-tint-emerald)] border border-[var(--m-emerald-text)]/25 text-[11.5px] font-semibold text-[var(--m-emerald-text)]">Studio SFX</span>
                </div>
                <div class="flex flex-col gap-1.5">
                  <h3 class="font-display text-[18px] font-semibold text-[var(--m-ink)] group-hover:text-[var(--m-emerald-text)] transition-colors">Audio Isolation and Voice Changer</h3>
                  <p class="text-[14px] leading-[21px] text-[var(--m-muted)]">
                    Strip ambient room noise from field recordings, re-voice tracks across natural speakers, and create sound effects.
                  </p>
                </div>
              </div>
              <div class="pt-3 border-t border-[var(--m-border)] flex items-center justify-between text-xs font-medium text-[var(--m-muted)] group-hover:text-[var(--m-emerald-text)] transition-colors">
                <span>Vocal &amp; Noise Gate</span>
                <svg class="w-3.5 h-3.5 group-hover:translate-x-1 transition-transform" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24" aria-hidden="true"><path stroke-linecap="round" stroke-linejoin="round" d="M5 12h14M13 6l6 6-6 6"/></svg>
              </div>
            </div>

            <!-- Card 5 -->
            <div class="group min-h-[204px] p-6 rounded-[8px] bg-[var(--m-card)] border border-[var(--m-border)] hover:border-[var(--m-border-cobalt)] hover:bg-[var(--m-tint-cobalt)]/35 hover:-translate-y-0.5 hover:shadow-[0_10px_24px_rgba(15,82,186,0.08)] transition-[transform,border-color,background-color,box-shadow] motion-reduce:transition-none duration-200 flex flex-col justify-between gap-4">
              <div class="flex flex-col gap-3.5">
                <div class="flex items-center justify-between gap-2">
                  <div class="w-9 h-9 rounded-[6px] bg-[var(--m-tint-cobalt)] border border-[var(--m-border-cobalt)]/30 text-[var(--m-cobalt-text)] flex items-center justify-center shrink-0">
                    <svg class="w-[18px] h-[18px]" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" viewBox="0 0 24 24" aria-hidden="true">
                      <path d="M12 3L3 8l9 5 9-5-9-5zM3 12.5l9 5 9-5M3 17l9 5 9-5"></path>
                    </svg>
                  </div>
                  <span class="px-2.5 py-1 rounded-[4px] bg-[var(--m-tint-cobalt)] border border-[var(--m-border-cobalt)]/25 text-[11.5px] font-semibold text-[var(--m-cobalt-text)]">Unified Plan</span>
                </div>
                <div class="flex flex-col gap-1.5">
                  <h3 class="font-display text-[18px] font-semibold text-[var(--m-ink)] group-hover:text-[var(--m-cobalt-text)] transition-colors">Multi-Engine Speech Routing</h3>
                  <p class="text-[14px] leading-[21px] text-[var(--m-muted)]">
                    Switch smoothly between 30+ regional Indian languages and global studio voices inside one unified monthly plan.
                  </p>
                </div>
              </div>
              <div class="pt-3 border-t border-[var(--m-border)] flex items-center justify-between text-xs font-medium text-[var(--m-muted)] group-hover:text-[var(--m-cobalt-text)] transition-colors">
                <span>Global + Indian Neural</span>
                <svg class="w-3.5 h-3.5 group-hover:translate-x-1 transition-transform" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24" aria-hidden="true"><path stroke-linecap="round" stroke-linejoin="round" d="M5 12h14M13 6l6 6-6 6"/></svg>
              </div>
            </div>

            <!-- Card 6 -->
            <div class="group min-h-[204px] p-6 rounded-[8px] bg-[var(--m-card)] border border-[var(--m-border)] hover:border-[var(--m-emerald-text)]/50 hover:bg-[var(--m-tint-emerald)]/35 hover:-translate-y-0.5 hover:shadow-[0_10px_24px_rgba(13,148,104,0.08)] transition-[transform,border-color,background-color,box-shadow] motion-reduce:transition-none duration-200 flex flex-col justify-between gap-4">
              <div class="flex flex-col gap-3.5">
                <div class="flex items-center justify-between gap-2">
                  <div class="w-9 h-9 rounded-[6px] bg-[var(--m-tint-emerald)] border border-[var(--m-emerald-text)]/25 text-[var(--m-emerald-text)] flex items-center justify-center shrink-0">
                    <svg class="w-[18px] h-[18px]" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" viewBox="0 0 24 24" aria-hidden="true">
                      <path d="M3 10v4M7.5 6v12M12 3v18M16.5 7v10M21 10v4"></path>
                    </svg>
                  </div>
                  <span class="px-2.5 py-1 rounded-[4px] bg-[var(--m-tint-emerald)] border border-[var(--m-emerald-text)]/25 text-[11.5px] font-semibold text-[var(--m-emerald-text)]">Vocal Clarity</span>
                </div>
                <div class="flex flex-col gap-1.5">
                  <h3 class="font-display text-[18px] font-semibold text-[var(--m-ink)] group-hover:text-[var(--m-emerald-text)] transition-colors">Audio Cleanup &amp; Conversion</h3>
                  <p class="text-[14px] leading-[21px] text-[var(--m-muted)]">
                    Isolate clear vocals from noisy rooms, transform recorded speech cadence into studio voices, and generate custom sound effects.
                  </p>
                </div>
              </div>
              <div class="pt-3 border-t border-[var(--m-border)] flex items-center justify-between text-xs font-medium text-[var(--m-muted)] group-hover:text-[var(--m-emerald-text)] transition-colors">
                <span>Broadcast Mastering</span>
                <svg class="w-3.5 h-3.5 group-hover:translate-x-1 transition-transform" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24" aria-hidden="true"><path stroke-linecap="round" stroke-linejoin="round" d="M5 12h14M13 6l6 6-6 6"/></svg>
              </div>
            </div>
          </div>
        </div>
      </section>

      <!-- Regional Script Mosaic Band -->
      <section class="w-full bg-[var(--m-bg)] border-b border-[var(--m-border)] py-14">
        <div class="max-w-[1440px] mx-auto px-4 sm:px-8 lg:px-[72px] flex flex-col lg:flex-row items-center gap-12">
          <div class="w-full lg:w-[640px] shrink-0 flex flex-col gap-4">
            <h2 class="font-display text-3xl sm:text-[44px] sm:leading-[1.1] font-bold tracking-[-1.1px] text-[var(--m-ink)]">
              Clear digital speech across every regional language.
            </h2>
            <p class="text-[17px] leading-[27px] text-[var(--m-muted)]">
              SpeakIT brings regional Indian voices and global neural speech together so creators, educators, and teams publish realistic audio from one workspace.
            </p>
          </div>

          <div class="flex-1 w-full bg-[var(--m-sheet)] border border-[var(--m-border)] rounded-[8px] p-6 flex flex-col gap-4">
            <div class="flex items-center justify-between">
              <h3 class="font-display text-[16px] font-bold text-[var(--m-ink)]">
                Regional and Global Script Studio
              </h3>
              <span class="text-xs font-semibold text-[var(--m-cobalt-text)]">30+ Languages</span>
            </div>
            <div class="grid grid-cols-2 sm:grid-cols-3 gap-2.5">
              <div class="px-3.5 py-3 rounded-[6px] bg-[var(--m-card)] border border-[var(--m-border)] flex flex-col gap-0.5">
                <span class="font-display text-[18px] font-bold text-[var(--m-cobalt-text)]">हिन्दी</span>
                <span class="text-xs font-medium text-[var(--m-muted)]">Hindi (hi-IN)</span>
              </div>
              <div class="px-3.5 py-3 rounded-[6px] bg-[var(--m-card)] border border-[var(--m-border)] flex flex-col gap-0.5">
                <span class="font-display text-[18px] font-bold text-[var(--m-ink)]">বাংলা</span>
                <span class="text-xs font-medium text-[var(--m-muted)]">Bengali (bn-IN)</span>
              </div>
              <div class="px-3.5 py-3 rounded-[6px] bg-[var(--m-card)] border border-[var(--m-border)] flex flex-col gap-0.5">
                <span class="font-display text-[18px] font-bold text-[var(--m-cobalt-text)]">தமிழ்</span>
                <span class="text-xs font-medium text-[var(--m-muted)]">Tamil (ta-IN)</span>
              </div>
              <div class="px-3.5 py-3 rounded-[6px] bg-[var(--m-card)] border border-[var(--m-border)] flex flex-col gap-0.5">
                <span class="font-display text-[18px] font-bold text-[var(--m-ink)]">తెలుగు</span>
                <span class="text-xs font-medium text-[var(--m-muted)]">Telugu (te-IN)</span>
              </div>
              <div class="px-3.5 py-3 rounded-[6px] bg-[var(--m-card)] border border-[var(--m-border)] flex flex-col gap-0.5">
                <span class="font-display text-[18px] font-bold text-[var(--m-cobalt-text)]">मराठी</span>
                <span class="text-xs font-medium text-[var(--m-muted)]">Marathi (mr-IN)</span>
              </div>
              <div class="px-3.5 py-3 rounded-[6px] bg-[var(--m-card)] border border-[var(--m-border)] flex flex-col gap-0.5">
                <span class="font-display text-[18px] font-bold text-[var(--m-ink)]">Aa</span>
                <span class="text-xs font-medium text-[var(--m-muted)]">Global English</span>
              </div>
            </div>
          </div>
        </div>
      </section>

      <!-- Connected Pricing Tier Ledger Section -->
      <section
        id="pricing"
        class="w-full bg-[var(--m-bg)] border-b border-[var(--m-border)] py-12 scroll-mt-16"
      >
        <div class="max-w-[1440px] mx-auto px-4 sm:px-8 lg:px-[72px] flex flex-col gap-6">
          <div class="flex flex-col sm:flex-row sm:items-end justify-between gap-2">
            <h2 class="font-display text-[28px] font-bold tracking-[-0.6px] text-[var(--m-ink)]">
              Plans built around monthly character quotas
            </h2>
            <span class="text-[14px] font-medium text-[var(--m-muted)]">
              Upgrade or schedule changes at billing cycle end
            </span>
          </div>

          <div class="w-full rounded-[6px] bg-[var(--m-card)] border border-[var(--m-border)] grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 items-stretch">
            <!-- Basic Tier -->
            <div class="p-6 flex flex-col justify-between gap-5 border-b md:border-r border-[var(--m-border)] lg:border-b-0">
              <div class="flex flex-col gap-2">
                <span class="text-[14px] font-semibold text-[var(--m-muted)]">Basic</span>
                <div class="font-display text-[32px] font-bold text-[var(--m-ink)]">Free</div>
                <ul class="flex flex-col gap-2 pt-1.5">
                  @for (feature of freeFeatures(); track $index) {
                    <li class="flex items-center gap-2 text-[13px] leading-[18px] text-[var(--m-muted)]">
                      <span class="w-[5px] h-[5px] rounded-full bg-[var(--m-muted)] shrink-0"></span>
                      <span>{{ feature }}</span>
                    </li>
                  }
                </ul>
              </div>
              <button
                type="button"
                (click)="onStartTrial()"
                [disabled]="authService.currentPlanType() === 'FREE'"
                class="w-full h-[38px] rounded-[6px] border border-[var(--m-border)] text-[13px] font-semibold transition-colors flex items-center justify-center"
                [class]="
                  authService.currentPlanType() === 'FREE'
                    ? 'bg-[var(--m-control)] text-[var(--m-muted)] cursor-not-allowed'
                    : 'bg-[var(--m-card)] hover:bg-[var(--m-control)] text-[var(--m-ink)]'
                "
              >
                {{ authService.currentPlanType() === 'FREE' ? 'Current Plan' : 'Start Free' }}
              </button>
            </div>

            <!-- Pro Tier -->
            <div class="p-6 flex flex-col justify-between gap-5 border-b lg:border-r border-[var(--m-border)] lg:border-b-0">
              <div class="flex flex-col gap-2">
                <span class="text-[14px] font-semibold text-[var(--m-muted)]">Pro</span>
                <div class="font-display text-[32px] font-bold text-[var(--m-ink)] tabular-nums">₹{{ proPrice() }} / mo</div>
                <ul class="flex flex-col gap-2 pt-1.5">
                  @for (feature of proFeatures(); track $index) {
                    <li class="flex items-center gap-2 text-[13px] leading-[18px] text-[var(--m-muted)]">
                      <span class="w-[5px] h-[5px] rounded-full bg-[var(--m-cobalt-text)] shrink-0"></span>
                      <span>{{ feature }}</span>
                    </li>
                  }
                </ul>
              </div>
              <button
                type="button"
                (click)="buyPlan('PRO', proPrice())"
                [disabled]="authService.currentPlanType() === 'PRO'"
                class="w-full h-[38px] rounded-[6px] border border-[var(--m-border)] text-[13px] font-semibold transition-colors flex items-center justify-center"
                [class]="
                  authService.currentPlanType() === 'PRO'
                    ? 'bg-[var(--m-control)] text-[var(--m-muted)] cursor-not-allowed'
                    : 'bg-[var(--m-card)] hover:bg-[var(--m-control)] text-[var(--m-ink)]'
                "
              >
                {{ authService.currentPlanType() === 'PRO' ? 'Current Plan' : 'Select Pro' }}
              </button>
            </div>

            <!-- Pro Plus Tier (Recommended elevated focal card matching .pen) -->
            <div class="relative z-10 lg:-my-[2px] p-6 bg-[var(--m-proplus)] border-t-[3px] border-x-[1.5px] border-b-[1.5px] border-[var(--m-border-cobalt)] rounded-[6px] shadow-[0_12px_28px_rgba(21,94,239,0.14),0_2px_8px_rgba(11,14,20,0.07)] flex flex-col justify-between gap-5">
              <div class="flex flex-col gap-2">
                <div class="flex items-center justify-between gap-2">
                  <span class="text-[14px] font-semibold text-[var(--m-cobalt-text)]">Pro Plus</span>
                  <span class="px-2 py-[3px] rounded-[4px] bg-[var(--m-cobalt)] text-white text-[11px] font-semibold">Recommended</span>
                </div>
                <div class="font-display text-[32px] font-bold text-[var(--m-ink)] tabular-nums">₹{{ proPlusPrice() }} / mo</div>
                <ul class="flex flex-col gap-2 pt-1.5">
                  @for (feature of proPlusFeatures(); track $index) {
                    <li class="flex items-center gap-2 text-[13px] leading-[18px] text-[var(--m-ink)] font-medium">
                      <span class="w-[5px] h-[5px] rounded-full bg-[var(--m-cobalt-text)] shrink-0"></span>
                      <span>{{ feature }}</span>
                    </li>
                  }
                </ul>
              </div>
              <button
                type="button"
                (click)="buyPlan('PRO_PLUS', proPlusPrice())"
                [disabled]="authService.currentPlanType() === 'PRO_PLUS'"
                class="w-full h-[38px] rounded-[6px] text-[13px] font-semibold text-white transition-colors flex items-center justify-center"
                [class]="
                  authService.currentPlanType() === 'PRO_PLUS'
                    ? 'bg-[var(--m-cobalt)] opacity-60 cursor-not-allowed'
                    : 'bg-[var(--m-cobalt)] hover:bg-[var(--m-cobalt-hover)]'
                "
              >
                {{ authService.currentPlanType() === 'PRO_PLUS' ? 'Current Plan' : 'Upgrade to Pro Plus' }}
              </button>
            </div>

            <!-- Enterprise Tier -->
            <div class="p-6 flex flex-col justify-between gap-5 border-t md:border-t-0 lg:border-t-0 border-[var(--m-border)]">
              <div class="flex flex-col gap-2">
                <span class="text-[14px] font-semibold text-[var(--m-muted)]">Enterprise</span>
                <div class="font-display text-[32px] font-bold text-[var(--m-ink)]">Custom</div>
                <ul class="flex flex-col gap-2 pt-1.5">
                  @for (feature of enterpriseFeatures(); track $index) {
                    <li class="flex items-center gap-2 text-[13px] leading-[18px] text-[var(--m-muted)]">
                      <span class="w-[5px] h-[5px] rounded-full bg-[var(--m-muted)] shrink-0"></span>
                      <span>{{ feature }}</span>
                    </li>
                  }
                </ul>
              </div>
              <a
                [routerLink]="authService.currentPlanType() === 'ENTERPRISE' ? null : '/contact'"
                [queryParams]="{ topic: 'enterprise' }"
                class="w-full h-[38px] rounded-[6px] border border-[var(--m-border)] text-[13px] font-semibold transition-colors flex items-center justify-center"
                [class]="
                  authService.currentPlanType() === 'ENTERPRISE'
                    ? 'bg-[var(--m-control)] text-[var(--m-muted)] cursor-not-allowed pointer-events-none'
                    : 'bg-[var(--m-card)] hover:bg-[var(--m-control)] text-[var(--m-ink)]'
                "
              >
                {{ authService.currentPlanType() === 'ENTERPRISE' ? 'Current Plan' : 'Contact Sales' }}
              </a>
            </div>
          </div>
        </div>
      </section>

      <!-- Compare Plans Matrix Section -->
      <section
        id="compare"
        class="w-full bg-[var(--m-sheet)] border-b border-[var(--m-border)] py-14 scroll-mt-16"
      >
        <div class="max-w-[1440px] mx-auto px-4 sm:px-8 lg:px-[72px] flex flex-col gap-6">
          <div class="flex flex-col sm:flex-row sm:items-end justify-between gap-2">
            <h2 class="font-display text-[28px] font-bold tracking-[-0.6px] text-[var(--m-ink)]">
              Compare Plans
            </h2>
            <span class="text-[14px] font-medium text-[var(--m-muted)]">
              Find the perfect plan for your voice creation needs.
            </span>
          </div>

          <div class="overflow-x-auto rounded-[8px] border border-[var(--m-border)] bg-[var(--m-card)]">
            <table class="w-full text-left border-collapse min-w-[780px]">
              <thead>
                <tr class="bg-[var(--m-table-head)] border-b border-[var(--m-border)]">
                  <th class="px-6 py-4 text-[13px] font-bold text-[var(--m-ink)] w-[300px]">Feature</th>
                  <th class="px-6 py-4 text-[13px] font-bold text-[var(--m-ink)] text-center">Basic (Free)</th>
                  <th class="px-6 py-4 text-[13px] font-bold text-[var(--m-ink)] text-center">Pro</th>
                  <th class="px-6 py-4 text-[13px] font-bold text-[var(--m-cobalt-text)] text-center">Pro Plus</th>
                  <th class="px-6 py-4 text-[13px] font-bold text-[var(--m-muted)] text-center">Enterprise</th>
                </tr>
              </thead>
              <tbody class="divide-y divide-[var(--m-border)]">
                <tr>
                  <td class="px-6 py-[15px] text-[14px] font-medium text-[var(--m-ink)]">Global Neural Voices</td>
                  <td class="px-6 py-[15px] text-center"><svg class="w-4 h-4 text-[var(--m-emerald-text)] mx-auto" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5" d="M5 13l4 4L19 7"/></svg></td>
                  <td class="px-6 py-[15px] text-center"><svg class="w-4 h-4 text-[var(--m-emerald-text)] mx-auto" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5" d="M5 13l4 4L19 7"/></svg></td>
                  <td class="px-6 py-[15px] text-center"><svg class="w-4 h-4 text-[var(--m-emerald-text)] mx-auto" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5" d="M5 13l4 4L19 7"/></svg></td>
                  <td class="px-6 py-[15px] text-center"><svg class="w-4 h-4 text-[var(--m-emerald-text)] mx-auto" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5" d="M5 13l4 4L19 7"/></svg></td>
                </tr>
                <tr>
                  <td class="px-6 py-[15px] text-[14px] font-medium text-[var(--m-ink)]">Indian Regional Voices</td>
                  <td class="px-6 py-[15px] text-center text-[var(--m-dash)]">—</td>
                  <td class="px-6 py-[15px] text-center"><svg class="w-4 h-4 text-[var(--m-emerald-text)] mx-auto" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5" d="M5 13l4 4L19 7"/></svg></td>
                  <td class="px-6 py-[15px] text-center"><svg class="w-4 h-4 text-[var(--m-emerald-text)] mx-auto" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5" d="M5 13l4 4L19 7"/></svg></td>
                  <td class="px-6 py-[15px] text-center"><svg class="w-4 h-4 text-[var(--m-emerald-text)] mx-auto" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5" d="M5 13l4 4L19 7"/></svg></td>
                </tr>
                <tr>
                  <td class="px-6 py-[15px] text-[14px] font-medium text-[var(--m-ink)]">International Studio Voices</td>
                  <td class="px-6 py-[15px] text-center text-[var(--m-dash)]">—</td>
                  <td class="px-6 py-[15px] text-center text-[var(--m-dash)]">—</td>
                  <td class="px-6 py-[15px] text-center"><svg class="w-4 h-4 text-[var(--m-emerald-text)] mx-auto" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5" d="M5 13l4 4L19 7"/></svg></td>
                  <td class="px-6 py-[15px] text-center"><svg class="w-4 h-4 text-[var(--m-emerald-text)] mx-auto" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5" d="M5 13l4 4L19 7"/></svg></td>
                </tr>
                <tr>
                  <td class="px-6 py-[15px] text-[14px] font-medium text-[var(--m-ink)]">Live Speech-to-Text &amp; Translation</td>
                  <td class="px-6 py-[15px] text-center text-[var(--m-dash)]">—</td>
                  <td class="px-6 py-[15px] text-center text-[var(--m-dash)]">—</td>
                  <td class="px-6 py-[15px] text-center"><svg class="w-4 h-4 text-[var(--m-emerald-text)] mx-auto" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5" d="M5 13l4 4L19 7"/></svg></td>
                  <td class="px-6 py-[15px] text-center"><svg class="w-4 h-4 text-[var(--m-emerald-text)] mx-auto" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5" d="M5 13l4 4L19 7"/></svg></td>
                </tr>
                <tr>
                  <td class="px-6 py-[15px] text-[14px] font-medium text-[var(--m-ink)]">Audio Isolation &amp; Voice Tools</td>
                  <td class="px-6 py-[15px] text-center text-[var(--m-dash)]">—</td>
                  <td class="px-6 py-[15px] text-center"><svg class="w-4 h-4 text-[var(--m-emerald-text)] mx-auto" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5" d="M5 13l4 4L19 7"/></svg></td>
                  <td class="px-6 py-[15px] text-center"><svg class="w-4 h-4 text-[var(--m-emerald-text)] mx-auto" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5" d="M5 13l4 4L19 7"/></svg></td>
                  <td class="px-6 py-[15px] text-center"><svg class="w-4 h-4 text-[var(--m-emerald-text)] mx-auto" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5" d="M5 13l4 4L19 7"/></svg></td>
                </tr>
                <tr>
                  <td class="px-6 py-[15px] text-[14px] font-medium text-[var(--m-ink)]">Long-Form PDF Audiobooks</td>
                  <td class="px-6 py-[15px] text-center text-[var(--m-dash)]">—</td>
                  <td class="px-6 py-[15px] text-center text-[var(--m-dash)]">—</td>
                  <td class="px-6 py-[15px] text-center"><svg class="w-4 h-4 text-[var(--m-emerald-text)] mx-auto" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5" d="M5 13l4 4L19 7"/></svg></td>
                  <td class="px-6 py-[15px] text-center"><svg class="w-4 h-4 text-[var(--m-emerald-text)] mx-auto" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5" d="M5 13l4 4L19 7"/></svg></td>
                </tr>
                <tr>
                  <td class="px-6 py-[15px] text-[14px] font-medium text-[var(--m-ink)]">Characters per request</td>
                  <td class="px-6 py-[15px] text-center text-sm font-semibold text-[var(--m-ink)] tabular-nums">{{ freeChars() }}</td>
                  <td class="px-6 py-[15px] text-center text-sm font-semibold text-[var(--m-ink)] tabular-nums">{{ proChars() }}</td>
                  <td class="px-6 py-[15px] text-center text-sm font-semibold text-[var(--m-ink)] tabular-nums">{{ proPlusChars() }}</td>
                  <td class="px-6 py-[15px] text-center text-sm font-semibold text-[var(--m-ink)] tabular-nums">{{ enterpriseChars() }}+</td>
                </tr>
                <tr>
                  <td class="px-6 py-[15px] text-[14px] font-medium text-[var(--m-ink)]">Daily syntheses</td>
                  <td class="px-6 py-[15px] text-center text-sm font-medium text-[var(--m-ink)] tabular-nums">{{ freeDailyLimit() }} / day</td>
                  <td class="px-6 py-[15px] text-center text-sm font-semibold text-[var(--m-emerald-text)]">Unlimited</td>
                  <td class="px-6 py-[15px] text-center text-sm font-semibold text-[var(--m-emerald-text)]">Unlimited</td>
                  <td class="px-6 py-[15px] text-center text-sm font-semibold text-[var(--m-emerald-text)]">Unlimited</td>
                </tr>
                <tr>
                  <td class="px-6 py-[15px] text-[14px] font-medium text-[var(--m-ink)]">MP3 Downloads</td>
                  <td class="px-6 py-[15px] text-center"><svg class="w-4 h-4 text-[var(--m-emerald-text)] mx-auto" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5" d="M5 13l4 4L19 7"/></svg></td>
                  <td class="px-6 py-[15px] text-center"><svg class="w-4 h-4 text-[var(--m-emerald-text)] mx-auto" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5" d="M5 13l4 4L19 7"/></svg></td>
                  <td class="px-6 py-[15px] text-center"><svg class="w-4 h-4 text-[var(--m-emerald-text)] mx-auto" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5" d="M5 13l4 4L19 7"/></svg></td>
                  <td class="px-6 py-[15px] text-center"><svg class="w-4 h-4 text-[var(--m-emerald-text)] mx-auto" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5" d="M5 13l4 4L19 7"/></svg></td>
                </tr>
                <tr>
                  <td class="px-6 py-[15px] text-[14px] font-medium text-[var(--m-ink)]">Support</td>
                  <td class="px-6 py-[15px] text-center text-[13.5px] font-medium text-[var(--m-ink)]">Community</td>
                  <td class="px-6 py-[15px] text-center text-[13.5px] font-medium text-[var(--m-ink)]">Standard</td>
                  <td class="px-6 py-[15px] text-center text-[13.5px] font-semibold text-[var(--m-cobalt-text)]">Priority</td>
                  <td class="px-6 py-[15px] text-center text-[13.5px] font-semibold text-[var(--m-ink)]">Dedicated Account Manager</td>
                </tr>
                <tr>
                  <td class="px-6 py-[15px] text-[14px] font-medium text-[var(--m-ink)]">API Access</td>
                  <td class="px-6 py-[15px] text-center text-[var(--m-dash)]">—</td>
                  <td class="px-6 py-[15px] text-center text-[var(--m-dash)]">—</td>
                  <td class="px-6 py-[15px] text-center text-[var(--m-dash)]">—</td>
                  <td class="px-6 py-[15px] text-center"><svg class="w-4 h-4 text-[var(--m-emerald-text)] mx-auto" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5" d="M5 13l4 4L19 7"/></svg></td>
                </tr>
              </tbody>
            </table>
          </div>
        </div>
      </section>

      <!-- Pre-footer Band -->
      <section class="w-full bg-[var(--m-dark-surface)] text-white py-[52px]">
        <div class="max-w-[1440px] mx-auto px-4 sm:px-8 lg:px-[72px] flex flex-col md:flex-row items-start md:items-center justify-between gap-10">
          <div class="flex flex-col gap-3">
            <h2 class="font-display text-3xl sm:text-[36px] font-bold tracking-[-0.9px] text-white">
              Ready to voice your next script
            </h2>
            <p class="text-[16px] leading-[24px] text-[#B4BAC6] max-w-[560px]">
              Start with free daily syntheses across Indian and global voices, or unlock live speech-to-text and long-form audiobook jobs.
            </p>
          </div>
          <div class="flex flex-wrap items-center gap-3 shrink-0">
            <button
              type="button"
              (click)="onStartTrial()"
              class="h-[44px] px-[22px] text-sm font-semibold text-white bg-[var(--m-cobalt)] hover:bg-[var(--m-cobalt-hover)] rounded-[6px] transition-colors whitespace-nowrap"
            >
              Start Free Trial
            </button>
            <a
              routerLink="/contact"
              [queryParams]="{ topic: 'enterprise' }"
              class="h-[44px] px-[22px] text-sm font-medium text-white bg-[#1C2029] border border-[#2E3440] hover:bg-[#252A36] rounded-[6px] transition-colors inline-flex items-center whitespace-nowrap"
            >
              Contact Sales
            </a>
          </div>
        </div>
      </section>

      <app-footer></app-footer>
    </div>
  `,
})
export class LandingComponent implements OnInit, AfterViewInit, OnDestroy {
  @ViewChild('waveCanvas') waveCanvas?: ElementRef<HTMLCanvasElement>;

  private razorpay = inject(RazorpayService);
  private router = inject(Router);
  private platformId = inject(PLATFORM_ID);
  authService = inject(AuthService);
  featureFlags = inject(FeatureFlagService);

  private rafId: number | null = null;
  private deckInterval: ReturnType<typeof setInterval> | null = null;
  private mouseX = -1;
  private mouseY = -1;
  private wavePhase = 0;

  readonly heroSamples: HeroSample[] = [
    {
      id: 'indian',
      label: 'Indian Regional',
      voice: 'Kavya (Hindi, hi-IN)',
      spec: 'MP3 22.05 kHz',
      quote: '"Namaste. SpeakIT brings natural Indian intonation and clear studio pacing to every script you publish."',
      status: 'Regional Ready',
    },
    {
      id: 'neural',
      label: 'Global Neural',
      voice: 'Rachel (Narration, en-US)',
      spec: 'MP3 44.1 kHz',
      quote: '"Every studio manuscript routes seamlessly into long-form chapters with expressive pacing and crisp breath pauses."',
      status: 'Neural Ready',
    },
    {
      id: 'broadcast',
      label: 'Broadcast HQ',
      voice: 'Adam (Studio, en-GB)',
      spec: 'PCM 24 kHz',
      quote: '"Low-latency streaming synthesizes news briefs and live updates in real time across 30+ regional languages."',
      status: 'Broadcast Ready',
    },
  ];

  activeSampleId = signal<'indian' | 'neural' | 'broadcast'>('indian');
  activeSample = computed(
    () => this.heroSamples.find((s) => s.id === this.activeSampleId()) ?? this.heroSamples[0]
  );

  deckPlaying = signal(false);
  deckStep = signal(9);
  private readonly baseBarHeights = [10, 18, 24, 14, 22, 16, 26, 12, 20, 14, 24, 18, 10, 22, 16, 12, 20, 14, 8, 15];

  waveBars = computed(() => {
    const active = this.deckStep();
    const playing = this.deckPlaying();
    return this.baseBarHeights.map((h, i) => ({
      height: playing ? Math.max(6, Math.min(26, Math.round(h + Math.sin(this.deckStep() + i * 0.7) * 5))) : h,
      active: i < active,
    }));
  });

  deckTimeLabel = computed(() => {
    const sec = Math.min(9, Math.max(0, Math.round((this.deckStep() / 20) * 9)));
    return `00:0${sec} / 00:09`;
  });

  proPrice = computed(() => Number(this.featureFlags.getCached('PRO_PLAN_PRICE_INR', '1')));
  proPlusPrice = computed(() =>
    Number(this.featureFlags.getCached('PRO_PLUS_PLAN_PRICE_INR', '2')),
  );

  freeFeatures = computed(() => this.getPlanFeatures('FREE'));
  proFeatures = computed(() => this.getPlanFeatures('PRO'));
  proPlusFeatures = computed(() => this.getPlanFeatures('PRO_PLUS'));
  enterpriseFeatures = computed(() => this.getPlanFeatures('ENTERPRISE'));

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

  ngAfterViewInit(): void {
    if (!isPlatformBrowser(this.platformId)) return;
    this.startDotWave();
  }

  ngOnDestroy(): void {
    if (this.rafId !== null) {
      cancelAnimationFrame(this.rafId);
      this.rafId = null;
    }
    if (this.deckInterval) {
      clearInterval(this.deckInterval);
      this.deckInterval = null;
    }
  }

  selectHeroSample(id: 'indian' | 'neural' | 'broadcast'): void {
    this.activeSampleId.set(id);
    this.deckStep.set(id === 'indian' ? 9 : id === 'neural' ? 12 : 7);
  }

  toggleDeckPlay(): void {
    const next = !this.deckPlaying();
    this.deckPlaying.set(next);
    if (next) {
      this.deckInterval = setInterval(() => {
        this.deckStep.update((s) => (s >= 20 ? 1 : s + 1));
      }, 220);
    } else if (this.deckInterval) {
      clearInterval(this.deckInterval);
      this.deckInterval = null;
    }
  }

  onHeroMouseMove(e: MouseEvent): void {
    const rect = (e.currentTarget as HTMLElement).getBoundingClientRect();
    this.mouseX = e.clientX - rect.left;
    this.mouseY = e.clientY - rect.top;
  }

  onHeroMouseLeave(): void {
    this.mouseX = -1;
    this.mouseY = -1;
  }

  private startDotWave(): void {
    const canvas = this.waveCanvas?.nativeElement;
    if (!canvas) return;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;

    const prefersReduced =
      typeof window !== 'undefined' &&
      window.matchMedia('(prefers-reduced-motion: reduce)').matches;

    const renderFrame = () => {
      const parent = canvas.parentElement;
      if (!parent) return;
      const dpr = window.devicePixelRatio || 1;
      const width = parent.clientWidth || 1440;
      const height = parent.clientHeight || 492;

      if (canvas.width !== Math.round(width * dpr) || canvas.height !== Math.round(height * dpr)) {
        canvas.width = Math.round(width * dpr);
        canvas.height = Math.round(height * dpr);
      }

      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
      ctx.clearRect(0, 0, width, height);

      const isDark = document.documentElement.classList.contains('dark');
      const cols = Math.max(54, Math.min(116, Math.floor(width / 12.5)));
      const rows = Math.max(22, Math.min(40, Math.floor(height / 12.5)));
      const spacingX = width / cols;
      const spacingY = height / rows;

      for (let r = 0; r < rows; r++) {
        for (let c = 0; c < cols; c++) {
          const baseX = (c + 0.5) * spacingX;
          const baseY = (r + 0.5) * spacingY;

          const nx = baseX / width;
          const ny = baseY / height;
          const wavePrimary = Math.sin(nx * Math.PI * 3.4 - this.wavePhase + ny * 2.1);
          const waveSecondary = Math.cos(ny * Math.PI * 2.6 + this.wavePhase * 0.72 - nx * 1.8);
          const wave = (wavePrimary + waveSecondary) * 0.5;

          let mouseInfluence = 0;
          if (this.mouseX >= 0 && this.mouseY >= 0) {
            const distMouse = Math.hypot(baseX - this.mouseX, baseY - this.mouseY);
            mouseInfluence = Math.max(0, 1 - distMouse / 170);
          }

          const crest = Math.max(0, (wave + 1) * 0.5);
          const energy = Math.min(1, crest * 0.72 + mouseInfluence * 0.85);
          const dy = wave * 3.2 + mouseInfluence * -3.4;
          const dx = Math.cos(r * 0.22 + this.wavePhase) * 1.5;
          const radius = 0.85 + energy * 0.75;

          const baseAlpha = isDark ? 0.16 : 0.14;
          const peakAlpha = isDark ? 0.30 : 0.24;
          const alpha = baseAlpha + energy * peakAlpha;

          ctx.beginPath();
          ctx.arc(baseX + dx, baseY + dy, radius, 0, Math.PI * 2);
          ctx.fillStyle = energy > 0.64
            ? (isDark ? `rgba(96, 165, 250, ${alpha.toFixed(3)})` : `rgba(37, 99, 235, ${alpha.toFixed(3)})`)
            : energy > 0.36
              ? (isDark ? `rgba(59, 130, 246, ${(alpha * 0.85).toFixed(3)})` : `rgba(96, 155, 242, ${(alpha * 0.85).toFixed(3)})`)
              : (isDark ? `rgba(37, 73, 138, ${(alpha * 0.72).toFixed(3)})` : `rgba(148, 163, 184, ${(alpha * 0.72).toFixed(3)})`);
          ctx.fill();
        }
      }

      if (!prefersReduced) {
        this.wavePhase += 0.024;
        this.rafId = requestAnimationFrame(renderFrame);
      }
    };

    renderFrame();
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
