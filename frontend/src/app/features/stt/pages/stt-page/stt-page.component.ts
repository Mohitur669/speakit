import { Component, inject, signal, computed, OnInit, OnDestroy, DestroyRef } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';

import { NavbarComponent } from '../../../../shared/components/navbar/navbar.component';
import { AuthService } from '../../../../core/auth/auth.service';
import { SttService } from '../../services/stt.service';
import { LivePcmRecorder } from '../../services/live-pcm-recorder';
import { UploadAreaComponent } from '../../components/upload-area/upload-area.component';
import { AudioRecorderComponent } from '../../components/audio-recorder/audio-recorder.component';
import { TranscriptCardComponent } from '../../components/transcript-card/transcript-card.component';
import { LockedFeatureCardComponent } from '../../components/locked-feature-card/locked-feature-card.component';
import {
  CustomDropdownComponent,
  DropdownOption,
} from '../../../../shared/components/custom-dropdown/custom-dropdown.component';
import { SttResult, INDIC_CORE_LANGUAGES } from '../../models/stt.models';
import { ToastService } from '../../../../core/services/toast.service';
import { ActivatedRoute, Router } from '@angular/router';
import { RazorpayService } from '../../../../core/services/razorpay.service';
import { FeatureFlagService } from '../../../../core/services/feature-flag.service';
import { getSpeakersForLanguage, DEFAULT_SPEAKERS } from '../../models/sarvam-voices.config';


@Component({
  selector: 'app-stt-page',
  standalone: true,
  imports: [
    FormsModule,
    NavbarComponent,
    UploadAreaComponent,
    AudioRecorderComponent,
    TranscriptCardComponent,
    LockedFeatureCardComponent,
    CustomDropdownComponent,
  ],
  template: `
    <div class="min-h-screen md:h-screen flex flex-col bg-[var(--m-bg)] text-[var(--m-ink)] font-sans antialiased">
      <app-navbar mode="studio"></app-navbar>

      @if (!hasAccess()) {
        <main class="flex-1 flex items-center justify-center p-6 bg-[var(--m-sheet)]">
          <app-locked-feature-card></app-locked-feature-card>
        </main>
      } @else {
        <!-- Two-Pane Speech to Text Studio -->
        <div class="flex-1 flex flex-col md:flex-row min-h-0 md:overflow-hidden">
          <!-- Left Capture Setup Rail (340px Desktop) -->
          <aside class="w-full md:w-[340px] shrink-0 bg-[var(--m-bg)] md:border-r border-b md:border-b-0 border-[var(--m-border)] flex flex-col justify-between p-4 sm:p-6 gap-5 md:overflow-y-auto">
            <!-- Mobile Compact Bar -->
            <div class="flex md:hidden items-center justify-between gap-3">
              <div class="min-w-0">
                <div class="text-[11px] font-semibold text-[var(--m-muted)]">Capture Engine</div>
                <div class="text-[14px] font-semibold text-[var(--m-ink)] truncate">
                  {{ selectedProvider === 'SARVAM' ? 'Indian Regional' : 'International' }} · {{ selectedLanguage }}
                </div>
              </div>
              <button
                type="button"
                (click)="showSettings.set(true)"
                class="h-[38px] px-3.5 rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] text-[13px] font-semibold text-[var(--m-cobalt-text)] shrink-0"
              >
                Configure Capture
              </button>
            </div>

            <!-- Desktop Configuration Stack -->
            <div class="hidden md:flex flex-col justify-between flex-1 gap-6 min-h-0">
              @if (activeTab() === 'translate') {
                <!-- Live Translation Left Rail (Figma 25:513) -->
                <div class="flex flex-col gap-[16px]">
                  <h2 class="text-[15px] font-bold text-[var(--m-ink)]">
                    Translation Routing
                  </h2>

                  <div class="bg-[var(--m-control)] border border-[var(--m-border)] rounded-[6px] px-[12px] py-[10px] flex flex-col gap-[8px]">
                    <div class="flex items-center justify-between gap-2">
                      @if (editingSpeaker() === 1) {
                        <input
                          type="text"
                          [ngModel]="speaker1Name()"
                          (ngModelChange)="speaker1Name.set($event || 'Speaker 1')"
                          (blur)="editingSpeaker.set(null)"
                          (keydown.enter)="editingSpeaker.set(null)"
                          autofocus
                          class="flex-1 min-w-0 h-[26px] px-2 rounded-[4px] bg-[var(--m-card)] border border-[var(--m-border-cobalt)] text-[13px] font-semibold text-[var(--m-ink)] focus:outline-none"
                        />
                      } @else {
                        <span class="text-[13px] font-semibold text-[var(--m-ink)] truncate">
                          Speaker 1: {{ speaker1Name() }}
                        </span>
                      }
                      <button
                        type="button"
                        (click)="editingSpeaker.set(editingSpeaker() === 1 ? null : 1)"
                        aria-label="Edit Speaker 1 name"
                        class="text-[var(--m-muted)] hover:text-[var(--m-ink)] transition-colors cursor-pointer shrink-0"
                      >
                        <svg class="w-[14px] h-[14px]" fill="none" stroke="currentColor" stroke-width="1.8" viewBox="0 0 24 24">
                          <path stroke-linecap="round" stroke-linejoin="round" d="M15.232 5.232l3.536 3.536m-2.036-5.036a2.5 2.5 0 113.536 3.536L6.5 21.036H3v-3.572L16.732 3.732z" />
                        </svg>
                      </button>
                    </div>

                    <div class="border-t border-[var(--m-border)] pt-[8px] flex items-center justify-between gap-2">
                      @if (editingSpeaker() === 2) {
                        <input
                          type="text"
                          [ngModel]="speaker2Name()"
                          (ngModelChange)="speaker2Name.set($event || 'Speaker 2')"
                          (blur)="editingSpeaker.set(null)"
                          (keydown.enter)="editingSpeaker.set(null)"
                          autofocus
                          class="flex-1 min-w-0 h-[26px] px-2 rounded-[4px] bg-[var(--m-card)] border border-[var(--m-border-cobalt)] text-[13px] font-semibold text-[var(--m-ink)] focus:outline-none"
                        />
                      } @else {
                        <span class="text-[13px] font-semibold text-[var(--m-ink)] truncate">
                          Speaker 2: {{ speaker2Name() }}
                        </span>
                      }
                      <button
                        type="button"
                        (click)="editingSpeaker.set(editingSpeaker() === 2 ? null : 2)"
                        aria-label="Edit Speaker 2 name"
                        class="text-[var(--m-muted)] hover:text-[var(--m-ink)] transition-colors cursor-pointer shrink-0"
                      >
                        <svg class="w-[14px] h-[14px]" fill="none" stroke="currentColor" stroke-width="1.8" viewBox="0 0 24 24">
                          <path stroke-linecap="round" stroke-linejoin="round" d="M15.232 5.232l3.536 3.536m-2.036-5.036a2.5 2.5 0 113.536 3.536L6.5 21.036H3v-3.572L16.732 3.732z" />
                        </svg>
                      </button>
                    </div>
                  </div>

                  <div>
                    <label class="block text-[12px] font-semibold text-[var(--m-muted)] mb-[6px]">Engine</label>
                    <app-custom-dropdown
                      [options]="engines"
                      [value]="selectedProvider"
                      (valueChange)="onProviderChange($event)"
                      [disabled]="isProviderLocked() || activeSpeakerMic() !== null"
                      placeholder="Sarvam (Default)"
                      direction="down"
                    ></app-custom-dropdown>
                    @if (isProviderLocked()) {
                      <p class="mt-1.5 text-[11px] text-[var(--m-muted)] font-medium">
                        Pro Plus required for additional engines.
                      </p>
                    }
                  </div>

                  <div>
                    <label class="block text-[12px] font-semibold text-[var(--m-muted)] mb-[6px]">
                      {{ speaker1Name() }}'s Language
                    </label>
                    <app-custom-dropdown
                      [options]="languages"
                      [value]="speaker1Lang()"
                      (valueChange)="speaker1Lang.set($event)"
                      [disabled]="activeSpeakerMic() !== null"
                      placeholder="Hindi (hi-IN)"
                      direction="down"
                    ></app-custom-dropdown>
                  </div>

                  <div>
                    <label class="block text-[12px] font-semibold text-[var(--m-muted)] mb-[6px]">
                      {{ speaker2Name() }}'s Language
                    </label>
                    <app-custom-dropdown
                      [options]="languages"
                      [value]="speaker2Lang()"
                      (valueChange)="speaker2Lang.set($event)"
                      [disabled]="activeSpeakerMic() !== null"
                      placeholder="English (en-IN)"
                      direction="down"
                    ></app-custom-dropdown>
                  </div>

                  <div>
                    <label class="block text-[12px] font-semibold text-[var(--m-muted)] mb-[6px]">
                      Auto-Readout Voice
                    </label>
                    <app-custom-dropdown
                      [options]="narratorOptions()"
                      [value]="selectedNarrator()"
                      (valueChange)="selectedNarrator.set($event)"
                      [disabled]="activeSpeakerMic() !== null"
                      placeholder="Kavya (Bilingual)"
                      direction="down"
                    ></app-custom-dropdown>
                  </div>
                </div>

                <!-- Two-Speaker Bridge Footer -->
                <div class="pt-[16px] border-t border-[var(--m-border)] w-full flex flex-col gap-[6px]">
                  <div class="text-[12px] font-semibold text-[var(--m-ink)]">Two-Speaker Bridge</div>
                  <p class="text-[12px] text-[var(--m-muted)] leading-normal">
                    Instant bilingual turn detection with optional spoken readout.
                  </p>
                </div>
              } @else {
                <div class="flex flex-col gap-3.5">
                  <div class="flex items-center justify-between gap-2 pb-1 border-b border-[var(--m-border)]">
                    <h2 class="font-display text-[16px] font-bold text-[var(--m-ink)] tracking-[-0.2px]">
                      Capture Setup
                    </h2>
                    <span class="text-[12px] font-medium text-[var(--m-cobalt-text)]">
                      {{ selectedMode }}
                    </span>
                  </div>

                  <div>
                    <label class="block text-[12px] font-semibold text-[var(--m-muted)] mb-1.5">Engine</label>
                    <app-custom-dropdown
                      [options]="engines"
                      [value]="selectedProvider"
                      (valueChange)="onProviderChange($event)"
                      [disabled]="isProviderLocked() || isRecording()"
                      placeholder="Sarvam (Default)"
                      direction="down"
                    ></app-custom-dropdown>
                    @if (isProviderLocked()) {
                      <p class="mt-1.5 text-[11px] text-[var(--m-muted)] font-medium">
                        Pro Plus required for additional engines.
                      </p>
                    }
                  </div>

                  <div>
                    <label class="block text-[12px] font-semibold text-[var(--m-muted)] mb-1.5">Language</label>
                    <app-custom-dropdown
                      [options]="languages"
                      [value]="selectedLanguage"
                      (valueChange)="onLanguageChange($event)"
                      [disabled]="isRecording()"
                      placeholder="English (IN)"
                      direction="down"
                    ></app-custom-dropdown>
                  </div>

                  <div>
                    <label class="block text-[12px] font-semibold text-[var(--m-muted)] mb-1.5">Processing Mode</label>
                    <app-custom-dropdown
                      [options]="modes"
                      [value]="selectedMode"
                      (valueChange)="selectedMode = $event"
                      [disabled]="isRecording()"
                      placeholder="Standard (Transcribe)"
                      direction="down"
                    ></app-custom-dropdown>
                  </div>

                  @if (isSarvamSupported()) {
                    <div class="motion-safe:animate-slide-up">
                      <label class="block text-[12px] font-semibold text-[var(--m-muted)] mb-1.5">Narrator Voice</label>
                      <app-custom-dropdown
                        [options]="narratorOptions()"
                        [value]="selectedNarrator()"
                        (valueChange)="selectedNarrator.set($event)"
                        [disabled]="isRecording()"
                        placeholder="Select Speaker..."
                        direction="down"
                      ></app-custom-dropdown>
                    </div>
                  }
                </div>

                <!-- STT Session Quota Footer -->
                <div class="pt-5 border-t border-[var(--m-border)] w-full flex flex-col gap-2">
                  <div class="text-[13px] font-semibold text-[var(--m-ink)] mb-0.5">Session Limits</div>
                  <div class="flex items-center justify-between py-1.5 border-b border-[var(--m-border)] text-[12px]">
                    <span class="text-[var(--m-muted)]">Max File Size</span>
                    <span class="font-semibold text-[var(--m-ink)] tabular-nums">{{ maxFileSize }} MB</span>
                  </div>
                  <div class="flex items-center justify-between py-1.5 text-[12px]">
                    <span class="text-[var(--m-muted)]">Max Audio Length</span>
                    <span class="font-semibold text-[var(--m-cobalt-text)] tabular-nums">{{ maxDuration }} minutes</span>
                  </div>
                </div>
              }
            </div>
          </aside>

          <!-- Right Main Stage -->
          <main class="flex-1 flex flex-col min-w-0 min-h-0 bg-[var(--m-bg)]">
            <!-- 52px Mode Bar -->
            <div class="h-[52px] shrink-0 px-5 sm:px-9 bg-[var(--m-bg)] border-b border-[var(--m-border)] flex items-center justify-between gap-4">
              <div class="flex items-center gap-6 h-full">
                <button
                  type="button"
                  (click)="selectRecordTab()"
                  [disabled]="isRecording() || loading()"
                  [class]="activeTab() === 'record'
                    ? 'h-full inline-flex items-center gap-2 text-[14px] text-[var(--m-ink)] font-semibold border-b-2 border-[var(--m-cobalt)] -mb-px cursor-pointer whitespace-nowrap disabled:opacity-50'
                    : 'h-full inline-flex items-center gap-2 text-[14px] text-[var(--m-muted)] hover:text-[var(--m-ink)] font-medium border-b-2 border-transparent -mb-px cursor-pointer whitespace-nowrap disabled:opacity-50'"
                >
                  @if (!isProPlusOrAbove()) {
                    <svg class="w-3.5 h-3.5 text-[var(--m-muted)]" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                      <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 15v2m-6 4h12a2 2 0 002-2v-6a2 2 0 00-2-2H6a2 2 0 00-2 2v6a2 2 0 002 2zm10-10V7a4 4 0 00-8 0v4h8z"></path>
                    </svg>
                  }
                  <span>Record Voice</span>
                  @if (isRecording()) {
                    <span class="px-1.5 py-0.5 text-[10px] font-semibold rounded-[4px] bg-[var(--m-tint-danger)] text-[var(--m-danger-text)]">REC</span>
                  } @else if (recordedBlob()) {
                    <span class="px-1.5 py-0.5 text-[10px] font-semibold rounded-[4px] bg-[var(--m-tint-emerald)] text-[var(--m-emerald-text)]">Ready</span>
                  }
                </button>

                <button
                  type="button"
                  (click)="activeTab.set('upload')"
                  [disabled]="isRecording() || loading()"
                  [class]="activeTab() === 'upload'
                    ? 'h-full inline-flex items-center gap-2 text-[14px] text-[var(--m-ink)] font-semibold border-b-2 border-[var(--m-cobalt)] -mb-px cursor-pointer whitespace-nowrap disabled:opacity-50'
                    : 'h-full inline-flex items-center gap-2 text-[14px] text-[var(--m-muted)] hover:text-[var(--m-ink)] font-medium border-b-2 border-transparent -mb-px cursor-pointer whitespace-nowrap disabled:opacity-50'"
                >
                  <span>Upload Audio File</span>
                  @if (selectedFile()) {
                    <span class="px-1.5 py-0.5 text-[10px] font-semibold rounded-[4px] bg-[var(--m-tint-cobalt)] text-[var(--m-cobalt-text)]">Selected</span>
                  }
                </button>

                <button
                  type="button"
                  (click)="activeTab.set('translate')"
                  [disabled]="isRecording() || loading()"
                  [class]="activeTab() === 'translate'
                    ? 'h-full inline-flex items-center gap-2 text-[14px] text-[var(--m-ink)] font-semibold border-b-2 border-[var(--m-cobalt)] -mb-px cursor-pointer whitespace-nowrap disabled:opacity-50'
                    : 'h-full inline-flex items-center gap-2 text-[14px] text-[var(--m-muted)] hover:text-[var(--m-ink)] font-medium border-b-2 border-transparent -mb-px cursor-pointer whitespace-nowrap disabled:opacity-50'"
                >
                  <span>Live Translation</span>
                </button>
              </div>

              <span class="hidden sm:inline text-[12px] text-[var(--m-muted)]">
                {{ selectedProvider === 'SARVAM' ? 'Indian Engine' : 'International Engine' }}
              </span>
            </div>

            <!-- Scrollable Stage -->
            <div class="flex-1 overflow-y-auto px-5 sm:px-10 md:px-12 py-6 md:py-9 flex flex-col gap-5 min-h-0">
              <div class="flex flex-col gap-1.5 max-w-[1000px]">
                <h1 class="font-display text-[26px] sm:text-[28px] font-bold tracking-[-0.6px] text-[var(--m-ink)] leading-tight">
                  Speech to Text Workbench
                </h1>
                <p class="text-[14px]/[22px] text-[var(--m-muted)] max-w-[660px]">
                  Record live audio or upload media files to generate accurate transcripts, regional translations, and audio playback.
                </p>
              </div>

              <div class="flex flex-col gap-5 max-w-[1000px] w-full">
                @if (activeTab() === 'upload') {
                  <app-upload-area (fileChange)="onFileSelected($event)"></app-upload-area>
                } @else if (activeTab() === 'translate') {
                  <!-- Two-Speaker Live Translation Stage (Figma 25:513 + iOS LiveStudioMode.conversation) -->
                  <div class="flex flex-col gap-4 w-full">
                    <div class="flex flex-wrap items-center justify-between gap-3">
                      <div>
                        <h2 class="font-display text-[22px] font-bold text-[var(--m-ink)] tracking-[-0.4px]">Live Translation</h2>
                        <p class="text-[13.5px] text-[var(--m-muted)] mt-0.5">Two-speaker real-time translation with optional spoken readout.</p>
                      </div>
                      <div class="flex items-center gap-3">
                        <label class="inline-flex items-center gap-2 text-[12px] font-medium text-[var(--m-muted)] cursor-pointer select-none">
                          <input type="checkbox" [(ngModel)]="autoReadout" class="rounded border-[var(--m-border)] accent-[var(--m-cobalt)]" />
                          <span>Auto-Readout</span>
                        </label>
                        <span class="px-3 py-1.5 rounded-[6px] bg-[var(--m-tint-cobalt)] border border-[var(--m-border-cobalt)]/25 text-[12px] font-semibold text-[var(--m-cobalt-text)]">
                          {{ speaker1Lang() }} &harr; {{ speaker2Lang() }}
                        </span>
                      </div>
                    </div>

                    @if (livePartialText()) {
                      <div class="p-4 rounded-[8px] bg-[var(--m-tint-cobalt)]/40 border border-[var(--m-border-cobalt)]/40 flex flex-col gap-1 motion-safe:animate-fade-in">
                        <div class="text-[11px] font-semibold text-[var(--m-cobalt-text)]">
                          Listening (Speaker {{ activeSpeakerMic() }})...
                        </div>
                        <div class="text-[14px] text-[var(--m-ink)]">{{ livePartialText() }}</div>
                      </div>
                    }

                    @if (conversationBubbles().length === 0 && !livePartialText()) {
                      <div class="w-full min-h-[248px] px-[24px] py-[42px] rounded-[12px] bg-[var(--m-card)] border-[1.5px] border-dashed border-[var(--m-border-cobalt)] flex flex-col items-center justify-center text-center gap-[12px]">
                        <div class="w-[48px] h-[48px] rounded-full bg-[var(--m-tint-cobalt)] text-[var(--m-cobalt-text)] flex items-center justify-center shrink-0">
                          <svg class="w-[22px] h-[22px]" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24">
                            <path stroke-linecap="round" stroke-linejoin="round" d="M3 5h12M9 3v2m1.048 9.5A18.022 18.022 0 016.412 9m6.088 9h7M11 21l5-10 5 10M12.751 5C11.783 10.77 8.07 15.61 3 18.129"></path>
                          </svg>
                        </div>
                        <div class="font-display text-[18px] font-bold text-[var(--m-ink)]">No live translation turns yet</div>
                        <div class="text-[13.5px] text-[var(--m-muted)]">
                          Use Speaker 1 or Speaker 2 mic below to start translating in real time.
                        </div>
                      </div>
                    }

                    @for (b of conversationBubbles(); track b.id) {
                      <div class="p-5 rounded-[8px] bg-[var(--m-card)] border border-[var(--m-border)] flex flex-col gap-1.5">
                        <div
                          class="text-[12px] font-semibold"
                          [class]="b.speaker === 1 ? 'text-[var(--m-cobalt-text)]' : 'text-[var(--m-emerald-text)]'"
                        >
                          {{ b.speaker === 1 ? speaker1Name() : speaker2Name() }} ({{ b.sourceLang }} &rarr; {{ b.targetLang }})
                        </div>
                        <div class="text-[15px] font-medium text-[var(--m-ink)]">{{ b.originalText }}</div>
                        @if (b.isTranslating) {
                          <div class="text-[13px] text-[var(--m-muted)]">Translating…</div>
                        } @else if (b.translatedText) {
                          <div class="text-[13.5px] text-[var(--m-muted)]">{{ b.translatedText }}</div>
                        }
                      </div>
                    }
                  </div>
                } @else {
                  @if (recordedBlob()) {
                    <!-- Recorded Audio Review State -->
                    <div class="flex flex-col items-center justify-center p-8 bg-[var(--m-card)] border border-[var(--m-border)] rounded-[8px] motion-safe:animate-slide-up gap-5 w-full">
                      <div class="w-12 h-12 rounded-[6px] bg-[var(--m-tint-cobalt)] text-[var(--m-cobalt-text)] border border-[var(--m-border)] flex items-center justify-center">
                        <svg class="w-6 h-6" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                          <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9 19V6l12-3v13M9 19c0 1.105-1.343 2-3 2s-3-.895-3-2 1.343-2 3-2 3 .895 3 2zm12-3c0 1.105-1.343 2-3 2s-3-.895-3-2 1.343-2 3-2 3 .895 3 2zM9 10l12-3"></path>
                        </svg>
                      </div>

                      <div class="text-center">
                        <h4 class="font-display text-base font-bold text-[var(--m-ink)]">Voice Recording Ready</h4>
                        <p class="text-xs text-[var(--m-muted)] mt-1">Review your captured audio before starting transcription</p>
                      </div>

                      <div class="w-full max-w-lg bg-[#111318] rounded-[6px] px-[16px] py-[12px] text-[#DCE0E6]">
                        <div class="flex items-center gap-[14px] w-full">
                          <button
                            type="button"
                            [attr.aria-label]="isPlaying() ? 'Pause recorded audio' : 'Play recorded audio'"
                            (click)="togglePlayback(audioPlayer)"
                            class="w-[42px] h-[42px] rounded-full bg-[#0F52BA] hover:bg-[#1967D2] text-white flex items-center justify-center transition-colors shrink-0 cursor-pointer"
                          >
                            @if (!isPlaying()) {
                              <svg class="w-[16px] h-[16px] ml-0.5" fill="currentColor" viewBox="0 0 24 24">
                                <path d="M8 5.14v14l11-7-11-7z" />
                              </svg>
                            } @else {
                              <svg class="w-[16px] h-[16px]" fill="currentColor" viewBox="0 0 24 24">
                                <rect x="6" y="5" width="4" height="14" rx="1"></rect>
                                <rect x="14" y="5" width="4" height="14" rx="1"></rect>
                              </svg>
                            }
                          </button>

                          <div
                            role="slider"
                            tabindex="0"
                            aria-label="Recording playback timeline"
                            [attr.aria-valuemin]="0"
                            [attr.aria-valuemax]="duration()"
                            [attr.aria-valuenow]="currentTime()"
                            (click)="seekAudio(audioPlayer, $event)"
                            class="flex-1 min-w-0 flex items-center justify-between gap-[3px] h-[26px] cursor-pointer"
                          >
                            @for (barH of [10, 18, 24, 14, 22, 16, 26, 12, 20, 14, 24, 18, 10, 22, 16, 12, 20, 14, 8, 15]; track $index) {
                              <span
                                class="w-[3px] rounded-[1px] transition-colors duration-150"
                                [style.height.px]="barH"
                                [class.bg-[#0F52BA]]="duration() > 0 && ($index + 1) / 20 <= (currentTime() / duration())"
                                [class.bg-[#3E4552]]="!(duration() > 0 && ($index + 1) / 20 <= (currentTime() / duration()))"
                              ></span>
                            }
                          </div>

                          <span class="text-[12px] font-medium text-[#DCE0E6] tabular-nums shrink-0 whitespace-nowrap">
                            {{ formatTime(currentTime()) }} / {{ formatTime(duration()) }}
                          </span>
                        </div>

                        <audio
                          #audioPlayer
                          [src]="audioUrl()"
                          (timeupdate)="onTimeUpdate(audioPlayer)"
                          (loadedmetadata)="onLoadedMetadata(audioPlayer)"
                          (play)="isPlaying.set(true)"
                          (pause)="isPlaying.set(false)"
                          (ended)="isPlaying.set(false)"
                          class="hidden"
                        ></audio>
                      </div>
                    </div>
                  } @else {
                    <app-audio-recorder
                      (recordingStarted)="onRecordingStarted()"
                      (recordingCancelled)="onRecordingCancelled()"
                      (recordingComplete)="onRecordingComplete($event)"
                      (recordingDuration)="onRecordingDuration($event)"
                    ></app-audio-recorder>
                  }
                }

                @if (error()) {
                  <div class="px-4 py-3 bg-[var(--m-tint-danger)] text-[var(--m-danger-text)] rounded-[6px] text-[13px] font-medium border border-[var(--m-border-danger)]">
                    {{ error() }}
                  </div>
                }

                @if (result()) {
                  <app-transcript-card
                    [result]="result()!"
                    [defaultNarratorVoice]="selectedNarrator()"
                    [defaultNarratorLanguage]="selectedLanguage"
                  ></app-transcript-card>
                }
              </div>
            </div>

            <!-- Docked #111318 80px Bottom Transport Deck -->
            <footer class="min-h-[80px] bg-[var(--m-transport)] border-t border-[#2E3440] px-5 sm:px-9 py-4 flex flex-wrap items-center justify-between gap-4 shrink-0 text-white">
              @if (activeTab() === 'translate') {
                <div class="flex flex-wrap items-center gap-3">
                  <button
                    type="button"
                    (click)="onLiveTranslateMic(1)"
                    [class]="activeSpeakerMic() === 1
                      ? 'h-[40px] px-4 rounded-[6px] bg-[var(--m-danger-text)] hover:opacity-90 text-white text-[13px] font-semibold inline-flex items-center gap-2 transition-opacity cursor-pointer'
                      : 'h-[40px] px-4 rounded-[6px] bg-[var(--m-cobalt)] hover:bg-[var(--m-cobalt-hover)] text-white text-[13px] font-semibold inline-flex items-center gap-2 transition-colors cursor-pointer'"
                  >
                    <svg class="w-4 h-4" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24">
                      <rect x="9" y="3" width="6" height="10" rx="3"></rect>
                      <path stroke-linecap="round" d="M5.5 11a6.5 6.5 0 0013 0M12 17.5V21M8.5 21h7"></path>
                    </svg>
                    <span>{{ activeSpeakerMic() === 1 ? 'Stop Speaker 1' : 'Mic: Speaker 1 (' + speaker1Lang() + ')' }}</span>
                  </button>
                  <button
                    type="button"
                    (click)="onLiveTranslateMic(2)"
                    [class]="activeSpeakerMic() === 2
                      ? 'h-[40px] px-4 rounded-[6px] bg-[var(--m-danger-text)] hover:opacity-90 text-white text-[13px] font-semibold inline-flex items-center gap-2 transition-opacity cursor-pointer'
                      : 'h-[40px] px-4 rounded-[6px] bg-[#181B22] hover:bg-[#222732] border border-[#2E3440] text-white text-[13px] font-semibold inline-flex items-center gap-2 transition-colors cursor-pointer'"
                  >
                    <svg class="w-4 h-4" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24">
                      <rect x="9" y="3" width="6" height="10" rx="3"></rect>
                      <path stroke-linecap="round" d="M5.5 11a6.5 6.5 0 0013 0M12 17.5V21M8.5 21h7"></path>
                    </svg>
                    <span>{{ activeSpeakerMic() === 2 ? 'Stop Speaker 2' : 'Mic: Speaker 2 (' + speaker2Lang() + ')' }}</span>
                  </button>
                </div>
                <div class="flex items-center gap-3">
                  @if (conversationBubbles().length > 0) {
                    <button
                      type="button"
                      [disabled]="savingConversation()"
                      (click)="saveConversationSession()"
                      class="h-[40px] px-4 rounded-[6px] bg-[var(--m-cobalt)] hover:bg-[var(--m-cobalt-hover)] disabled:opacity-50 text-white text-[13px] font-semibold transition-colors cursor-pointer"
                    >
                      {{ savingConversation() ? 'Saving…' : 'Save Session' }}
                    </button>
                  } @else {
                    <span class="hidden sm:inline text-[12.5px] text-[#9EA6B3]">
                      Tap a speaker mic to start live translation
                    </span>
                  }
                </div>
              } @else if (activeTab() === 'upload') {
                <div class="flex items-center gap-3 text-[13px] text-[#9EA6B3]">
                  <span
                    class="w-2 h-2 rounded-full shrink-0"
                    [class.bg-[#10B981]]="!!selectedFile()"
                    [class.bg-[#555B66]]="!selectedFile()"
                  ></span>
                  <span class="truncate max-w-[340px]">
                    {{ selectedFile()?.name || 'Select an MP3, WAV, M4A, or OGG file above' }}
                  </span>
                </div>

                <button
                  type="button"
                  (click)="onTranscribe()"
                  [disabled]="loading() || !selectedFile()"
                  class="h-[44px] px-5 rounded-[6px] bg-[#0F52BA] hover:bg-[#1967D2] disabled:opacity-45 disabled:cursor-not-allowed text-white text-[14px] font-semibold inline-flex items-center gap-2 transition-colors cursor-pointer shrink-0"
                >
                  @if (loading()) {
                    <svg class="w-4 h-4 animate-spin" fill="none" viewBox="0 0 24 24">
                      <circle class="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4"></circle>
                      <path class="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4z"></path>
                    </svg>
                    <span>Transcribing...</span>
                  } @else {
                    <span>Start Transcription</span>
                  }
                </button>
              } @else if (recordedBlob()) {
                <div class="flex items-center gap-3 text-[13px] text-[#9EA6B3]">
                  <span class="w-2 h-2 rounded-full bg-[#10B981] shrink-0"></span>
                  <span>Recording ready for transcription</span>
                </div>

                <div class="flex items-center gap-3">
                  <button
                    type="button"
                    (click)="discardRecording()"
                    [disabled]="loading()"
                    class="h-[42px] px-4 rounded-[6px] bg-[#181B22] hover:bg-[#222732] border border-[#2E3440] text-white text-[13px] font-semibold disabled:opacity-45 transition-colors cursor-pointer"
                  >
                    Record Again
                  </button>
                  <button
                    type="button"
                    (click)="transcribeRecordedAudio()"
                    [disabled]="loading()"
                    class="h-[42px] px-5 rounded-[6px] bg-[#0F52BA] hover:bg-[#1967D2] text-white text-[13.5px] font-semibold disabled:opacity-45 transition-colors inline-flex items-center gap-2 cursor-pointer"
                  >
                    @if (loading()) {
                      <svg class="w-4 h-4 animate-spin" fill="none" viewBox="0 0 24 24">
                        <circle class="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4"></circle>
                        <path class="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4z"></path>
                      </svg>
                      <span>Transcribing...</span>
                    } @else {
                      <span>Transcribe Recording</span>
                    }
                  </button>
                </div>
              } @else {
                <div class="flex items-center gap-3 text-[13px] text-[#9EA6B3]">
                  <span
                    class="w-2 h-2 rounded-full shrink-0"
                    [class.bg-[#10B981]]="isRecording()"
                    [class.animate-pulse]="isRecording()"
                    [class.bg-[#555B66]]="!isRecording()"
                  ></span>
                  <span>
                    {{ isRecording() ? 'Recording live microphone audio...' : 'Ready for live capture (up to ' + maxDuration + ' minutes per recording)' }}
                  </span>
                </div>
              }
            </footer>
          </main>
        </div>

        <!-- STT Settings Modal (Mobile Only) -->
        @if (showSettings()) {
          <div
            role="dialog"
            aria-modal="true"
            aria-labelledby="stt-settings-title"
            class="fixed inset-0 bg-black/50 backdrop-blur-sm z-50 flex items-end sm:items-center justify-center p-0 sm:p-4"
          >
            <button
              type="button"
              aria-label="Close speech to text settings dialog"
              class="fixed inset-0 z-0 w-full h-full cursor-default"
              (click)="showSettings.set(false)"
            ></button>
            <div
              class="relative z-10 bg-[var(--m-card)] rounded-t-[12px] sm:rounded-[10px] border border-[var(--m-border)] shadow-[var(--shadow-elevated)] w-full max-w-md overflow-hidden motion-safe:animate-slide-up flex flex-col max-h-[85vh]"
            >
              <div class="px-5 py-4 border-b border-[var(--m-border)] flex items-center justify-between bg-[var(--m-sheet)]">
                <h3 id="stt-settings-title" class="font-display text-sm font-bold text-[var(--m-ink)]">Speech to Text Settings</h3>
                <button
                  type="button"
                  aria-label="Close settings"
                  (click)="showSettings.set(false)"
                  class="min-w-[36px] min-h-[36px] inline-flex items-center justify-center -mr-1 text-[var(--m-muted)] hover:text-[var(--m-ink)] rounded-[6px] hover:bg-[var(--m-control)] transition-colors"
                >
                  &times;
                </button>
              </div>

              <div class="p-5 overflow-y-auto space-y-4 flex-1">
                <div>
                  <label class="block text-xs font-semibold text-[var(--m-muted)] mb-1.5">Engine</label>
                  <app-custom-dropdown
                    [options]="engines"
                    [value]="selectedProvider"
                    (valueChange)="onProviderChange($event)"
                    [disabled]="isProviderLocked() || isRecording()"
                    placeholder="Sarvam (Default)"
                    direction="down"
                  ></app-custom-dropdown>
                  @if (isProviderLocked()) {
                    <p class="mt-1.5 text-xs text-[var(--m-muted)] font-medium">
                      Pro Plus required for additional engines.
                    </p>
                  }
                </div>

                <div>
                  <label class="block text-xs font-semibold text-[var(--m-muted)] mb-1.5">Language</label>
                  <app-custom-dropdown
                    [options]="languages"
                    [value]="selectedLanguage"
                    (valueChange)="onLanguageChange($event)"
                    [disabled]="isRecording()"
                    placeholder="English (IN)"
                    direction="down"
                  ></app-custom-dropdown>
                </div>

                <div>
                  <label class="block text-xs font-semibold text-[var(--m-muted)] mb-1.5">Processing Mode</label>
                  <app-custom-dropdown
                    [options]="modes"
                    [value]="selectedMode"
                    (valueChange)="selectedMode = $event"
                    [disabled]="isRecording()"
                    placeholder="Standard (Transcribe)"
                    direction="down"
                  ></app-custom-dropdown>
                </div>

                @if (isSarvamSupported()) {
                  <div>
                    <label class="block text-xs font-semibold text-[var(--m-muted)] mb-1.5">Narrator Voice</label>
                    <app-custom-dropdown
                      [options]="narratorOptions()"
                      [value]="selectedNarrator()"
                      (valueChange)="selectedNarrator.set($event)"
                      [disabled]="isRecording()"
                      placeholder="Select Speaker..."
                      direction="down"
                    ></app-custom-dropdown>
                  </div>
                }

                <div class="pt-3 border-t border-[var(--m-border)] text-xs text-[var(--m-muted)]">
                  Plan limits: files up to {{ maxFileSize }} MB and {{ maxDuration }} minutes.
                </div>
              </div>

              <div class="px-5 py-3.5 border-t border-[var(--m-border)] flex justify-end bg-[var(--m-sheet)]">
                <button
                  type="button"
                  (click)="showSettings.set(false)"
                  class="min-h-[40px] px-5 py-2 rounded-[6px] text-sm font-semibold text-white bg-[#0F52BA] hover:bg-[#1967D2] transition-colors"
                >
                  Apply Settings
                </button>
              </div>
            </div>
          </div>
        }
      }
    </div>
  `,
})
export class SttPageComponent implements OnInit, OnDestroy {
  private authService = inject(AuthService);
  private destroyRef = inject(DestroyRef);
  private sttService = inject(SttService);
  private toast = inject(ToastService);
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private razorpayService = inject(RazorpayService);
  private featureFlags = inject(FeatureFlagService);

  loading = signal(false);
  showSettings = signal(false);
  error = signal('');
  selectedFile = signal<File | null>(null);
  selectedLanguage = 'auto';
  selectedProvider = 'SARVAM';
  recordResult = signal<SttResult | null>(null);
  uploadResult = signal<SttResult | null>(null);
  result = computed(() => {
    const tab = this.activeTab();
    if (tab === 'record') return this.recordResult();
    if (tab === 'upload') return this.uploadResult();
    return null;
  });

  selectedNarrator = signal('');
  narratorOptions = signal<DropdownOption[]>([]);
  isSarvamSupported = signal(false);

  activeTab = signal<'upload' | 'record' | 'translate'>('record');
  isRecording = signal(false);

  recordedBlob = signal<Blob | null>(null);
  audioUrl = signal<string | null>(null);
  isPlaying = signal(false);
  currentTime = signal(0);
  duration = signal(0);
  recordedDuration = signal(0);

  transcribeProgress = signal(0);
  private progressInterval?: any;

  // Dual-mic Live Translation state
  speaker1Name = signal('Aarav');
  speaker2Name = signal('Maya');
  editingSpeaker = signal<1 | 2 | null>(null);
  speaker1Lang = signal('hi-IN');
  speaker2Lang = signal('en-IN');
  activeSpeakerMic = signal<1 | 2 | null>(null);
  livePartialText = signal('');
  autoReadout = true;
  savingConversation = signal(false);
  conversationBubbles = signal<Array<{
    id: string;
    speaker: 1 | 2;
    sourceLang: string;
    targetLang: string;
    originalText: string;
    translatedText?: string;
    isTranslating: boolean;
  }>>([]);
  private liveWs: WebSocket | null = null;
  private pcmRecorder: LivePcmRecorder | null = null;
  private conversationStartMs = 0;

  engines: DropdownOption[] = [
    { value: 'SARVAM', label: 'Indian' },
    { value: 'ELEVEN_LABS', label: 'International' },
  ];

  modes: DropdownOption[] = [
    { value: 'transcribe', label: 'Standard (Transcribe)' },
    { value: 'translate', label: 'Translate to English' },
    { value: 'codemix', label: 'Code-mixed (Hinglish)' },
    { value: 'translit', label: 'Transliterate' },
  ];
  selectedMode = 'transcribe';

  languages: DropdownOption[] = [
    { value: 'auto', label: 'Auto-Detect' },
    { value: 'en-IN', label: 'English (IN)' },
    ...INDIC_CORE_LANGUAGES,
    { value: 'od-IN', label: 'Odia' },
  ];

  onProviderChange(provider: string) {
    this.selectedProvider = provider;
    this.updateNarratorOptions();
  }

  onLanguageChange(lang: string) {
    this.selectedLanguage = lang;
    this.updateNarratorOptions();
  }

  updateNarratorOptions() {
    const isSarvam = this.selectedProvider === 'SARVAM';
    const lang = this.selectedLanguage;
    
    if (isSarvam && lang && lang !== 'auto') {
      const speakers = getSpeakersForLanguage(lang);
      if (speakers.length > 0) {
        this.narratorOptions.set(speakers);
        this.isSarvamSupported.set(true);
        
        // Auto-switch to default speaker
        const defaultSpeaker = DEFAULT_SPEAKERS[lang] || speakers[0].value;
        this.selectedNarrator.set(defaultSpeaker);
        return;
      }
    }
    
    this.isSarvamSupported.set(false);
    this.narratorOptions.set([]);
    this.selectedNarrator.set('');
  }

  startProgressSimulation() {
    this.transcribeProgress.set(0);
    if (this.progressInterval) {
      clearInterval(this.progressInterval);
    }
    this.progressInterval = setInterval(() => {
      const current = this.transcribeProgress();
      if (current < 90) {
        const increment = Math.max(1, Math.floor((95 - current) / 6));
        this.transcribeProgress.set(current + increment);
      }
    }, 250);
  }

  stopProgressSimulation() {
    if (this.progressInterval) {
      clearInterval(this.progressInterval);
      this.progressInterval = undefined;
    }
    this.transcribeProgress.set(100);
  }

  ngOnInit(): void {
    // Lock provider to Sarvam if only on PRO plan
    if (this.authService.currentPlanType() === 'PRO') {
      this.selectedProvider = 'SARVAM';
    }

    // Initialize narrator options based on defaults
    this.updateNarratorOptions();

    // Set default active tab based on plan entitlement
    if (this.isProPlusOrAbove()) {
      this.activeTab.set('record');
    } else {
      this.activeTab.set('upload');
    }

    // Process autostart query parameter for upgrades
    this.route.queryParams.pipe(takeUntilDestroyed(this.destroyRef)).subscribe(async (params) => {
      const autostart = params['autostart'];
      if (autostart) {
        await this.invokeUpgrade(autostart);

        // Clear params after invoking the upgrade
        this.router.navigate([], {
          relativeTo: this.route,
          queryParams: { autostart: null },
          queryParamsHandling: 'merge',
        });
      }
    });
  }

  async invokeUpgrade(plan: string) {
    if (plan === 'ENTERPRISE') {
      this.router.navigate(['/contact']);
      return;
    }

    const amount =
      plan === 'PRO'
        ? await this.featureFlags.getLiveNumber('PRO_PLAN_PRICE_INR', 499)
        : await this.featureFlags.getLiveNumber('PRO_PLUS_PLAN_PRICE_INR', 1999);

    this.razorpayService.initiatePayment(plan, amount);
  }

  hasAccess(): boolean {
    const plan = this.authService.currentPlanType();
    return ['PRO', 'PRO_PLUS', 'ENTERPRISE'].includes(plan);
  }

  isProviderLocked(): boolean {
    const plan = this.authService.currentPlanType();
    return plan === 'PRO';
  }

  isProPlusOrAbove(): boolean {
    const plan = this.authService.currentPlanType();
    return ['PRO_PLUS', 'ENTERPRISE'].includes(plan);
  }

  selectRecordTab(): void {
    if (!this.isProPlusOrAbove()) {
      this.toast.show('Voice recording is a Pro Plus feature. Please upgrade to unlock.', 'info');
      void this.invokeUpgrade('PRO_PLUS');
      return;
    }
    this.activeTab.set('record');
  }

  get maxFileSize(): number {
    const plan = this.authService.currentPlanType();
    return plan === 'PRO_PLUS' || plan === 'ENTERPRISE' ? 50 : 25;
  }

  get maxDuration(): number {
    const plan = this.authService.currentPlanType();
    return plan === 'PRO_PLUS' || plan === 'ENTERPRISE' ? 30 : 15;
  }

  onFileSelected(file: File) {
    this.selectedFile.set(file);
    this.error.set('');
    this.uploadResult.set(null);
  }

  onRecordingStarted(): void {
    this.isRecording.set(true);
    this.recordResult.set(null);
    this.error.set('');
  }

  onRecordingCancelled(): void {
    this.isRecording.set(false);
  }

  onRecordingComplete(blob: Blob): void {
    this.isRecording.set(false);
    this.recordedBlob.set(blob);
    if (this.audioUrl()) {
      window.URL.revokeObjectURL(this.audioUrl()!);
    }
    this.audioUrl.set(window.URL.createObjectURL(blob));
    this.error.set('');
    this.recordResult.set(null);
  }

  discardRecording() {
    if (this.audioUrl()) {
      window.URL.revokeObjectURL(this.audioUrl()!);
      this.audioUrl.set(null);
    }
    this.recordedBlob.set(null);
    this.recordResult.set(null);
    this.isPlaying.set(false);
    this.currentTime.set(0);
    this.duration.set(0);
    this.recordedDuration.set(0);
    this.error.set('');
  }

  onRecordingDuration(duration: number): void {
    this.recordedDuration.set(duration);
    this.duration.set(duration);
  }

  togglePlayback(player: HTMLAudioElement): void {
    if (!player) return;
    if (this.isPlaying()) {
      player.pause();
    } else {
      void player.play().catch(() => {
        this.isPlaying.set(false);
      });
    }
  }

  private syncPlayerDuration(player: HTMLAudioElement): void {
    if (player.duration && Number.isFinite(player.duration)) {
      this.duration.set(player.duration);
    } else if (this.recordedDuration() > 0) {
      this.duration.set(this.recordedDuration());
    }
  }

  onTimeUpdate(player: HTMLAudioElement): void {
    this.currentTime.set(player.currentTime);
    this.syncPlayerDuration(player);
  }

  onLoadedMetadata(player: HTMLAudioElement): void {
    this.syncPlayerDuration(player);
  }

  seekAudio(player: HTMLAudioElement, event: MouseEvent): void {
    const bar = event.currentTarget as HTMLElement;
    if (player) {
      const rect = bar.getBoundingClientRect();
      const clickX = event.clientX - rect.left;
      const totalDuration = (Number.isFinite(player.duration) && player.duration > 0) ? player.duration : this.recordedDuration();
      if (totalDuration > 0) {
        player.currentTime = (clickX / rect.width) * totalDuration;
      }
    }
  }

  formatTime(secs: number): string {
    if (Number.isNaN(secs) || !Number.isFinite(secs)) return '0:00';
    const minutes = Math.floor(secs / 60);
    const seconds = Math.floor(secs % 60);
    return `${minutes}:${seconds < 10 ? '0' : ''}${seconds}`;
  }

  private executeTranscription(
    request$: import('rxjs').Observable<SttResult>,
    options: {
      forbiddenMsg: string;
      fallbackError: string;
      tooLargeMsg?: string;
      onSuccess?: () => void;
    }
  ): void {
    const targetTab = this.activeTab() === 'record' ? 'record' : 'upload';
    this.loading.set(true);
    this.startProgressSimulation();
    this.error.set('');
    if (targetTab === 'record') {
      this.recordResult.set(null);
    } else {
      this.uploadResult.set(null);
    }

    request$.subscribe({
      next: (res) => {
        this.stopProgressSimulation();
        if (targetTab === 'record') {
          this.recordResult.set(res);
        } else {
          this.uploadResult.set(res);
        }
        this.loading.set(false);
        options.onSuccess?.();
        this.toast.show('Transcription complete', 'success');
      },
      error: (err) => {
        this.stopProgressSimulation();
        this.loading.set(false);
        if (err.status === 403) {
          this.error.set(options.forbiddenMsg);
        } else if (err.status === 413 && options.tooLargeMsg) {
          this.error.set(options.tooLargeMsg);
        } else {
          this.error.set(err.error?.message || options.fallbackError);
        }
        this.toast.show('Operation failed', 'error');
      },
    });
  }

  transcribeRecordedAudio() {
    const blob = this.recordedBlob();
    if (!blob) return;

    this.executeTranscription(
      this.sttService.transcribeLive(blob, this.selectedLanguage, this.selectedProvider, this.selectedMode),
      {
        forbiddenMsg: 'Live Voice Recording is restricted to Pro Plus and Enterprise tiers.',
        fallbackError: 'Live voice transcription failed.',
        onSuccess: () => this.discardRecording(),
      }
    );
  }

  onLiveTranslateMic(speaker: 1 | 2): void {
    const current = this.activeSpeakerMic();
    if (current === speaker) {
      this.stopLiveTranslateStream(true);
      return;
    }
    if (current !== null) {
      this.stopLiveTranslateStream(true);
      setTimeout(() => this.startLiveTranslateStream(speaker), 250);
      return;
    }
    this.startLiveTranslateStream(speaker);
  }

  private startLiveTranslateStream(speaker: 1 | 2): void {
    const sourceLang = speaker === 1 ? this.speaker1Lang() : this.speaker2Lang();
    this.activeSpeakerMic.set(speaker);
    this.livePartialText.set('');
    if (!this.conversationStartMs) {
      this.conversationStartMs = Date.now();
    }

    this.authService.fetchWsTicket().pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: ({ ticket }) => {
        const wsUrl = this.sttService.buildLiveSttWebSocketUrl(ticket, sourceLang, 'transcribe');
        const ws = new WebSocket(wsUrl);
        ws.binaryType = 'arraybuffer';
        this.liveWs = ws;

        ws.onopen = async () => {
          ws.send(JSON.stringify({ model: 'saaras:v3-realtime', language_code: sourceLang, mode: 'transcribe' }));
          try {
            const rec = new LivePcmRecorder();
            this.pcmRecorder = rec;
            await rec.start((chunk) => {
              if (ws.readyState === WebSocket.OPEN) {
                ws.send(chunk);
              }
            });
          } catch (err: unknown) {
            const msg = err instanceof Error ? err.message : 'Unable to access microphone.';
            this.toast.error(msg);
            this.stopLiveTranslateStream(false);
          }
        };

        ws.onmessage = (evt) => {
          try {
            const data = JSON.parse(String(evt.data));
            if (data.type === 'transcript.partial' && data.text) {
              this.livePartialText.set(String(data.text));
            } else if (data.type === 'transcript.final' && data.text) {
              const finalText = String(data.text).trim();
              this.livePartialText.set('');
              if (finalText) {
                this.appendAndTranslateBubble(speaker, finalText);
              }
            } else if (data.type === 'error') {
              this.toast.error(data.message || 'Live transcription error.');
            }
          } catch {
            // ignore non-JSON frames
          }
        };

        ws.onerror = () => {
          this.toast.error('Live translation WebSocket connection failed.');
          this.stopLiveTranslateStream(false);
        };

        ws.onclose = () => {
          if (this.activeSpeakerMic() === speaker) {
            this.stopLiveTranslateStream(true);
          }
        };
      },
      error: () => {
        this.activeSpeakerMic.set(null);
        this.toast.error('Could not initialize live translation session.');
      },
    });
  }

  private stopLiveTranslateStream(commitPartial: boolean): void {
    const speaker = this.activeSpeakerMic();
    const partial = this.livePartialText().trim();
    this.activeSpeakerMic.set(null);
    this.livePartialText.set('');

    if (this.pcmRecorder) {
      this.pcmRecorder.stop();
      this.pcmRecorder = null;
    }
    if (this.liveWs) {
      try { this.liveWs.close(); } catch {}
      this.liveWs = null;
    }
    if (commitPartial && speaker && partial) {
      this.appendAndTranslateBubble(speaker, partial);
    }
  }

  private appendAndTranslateBubble(speaker: 1 | 2, originalText: string): void {
    const sourceLang = speaker === 1 ? this.speaker1Lang() : this.speaker2Lang();
    const targetLang = speaker === 1 ? this.speaker2Lang() : this.speaker1Lang();
    const id = `${Date.now()}-${Math.random().toString(36).slice(2, 7)}`;
    const needsTranslation = sourceLang !== targetLang;

    this.conversationBubbles.update((list) => [
      ...list,
      { id, speaker, sourceLang, targetLang, originalText, isTranslating: needsTranslation },
    ]);

    if (!needsTranslation) return;

    this.sttService.translate(originalText, sourceLang, targetLang).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (res) => {
        this.conversationBubbles.update((list) =>
          list.map((b) => (b.id === id ? { ...b, translatedText: res.translatedText, isTranslating: false } : b))
        );
        if (this.autoReadout && res.translatedText && 'speechSynthesis' in window) {
          const utter = new SpeechSynthesisUtterance(res.translatedText);
          utter.lang = targetLang;
          window.speechSynthesis.speak(utter);
        }
      },
      error: () => {
        this.conversationBubbles.update((list) =>
          list.map((b) => (b.id === id ? { ...b, isTranslating: false } : b))
        );
        this.toast.error('Translation failed for turn.');
      },
    });
  }

  saveConversationSession(): void {
    const bubbles = this.conversationBubbles();
    if (!bubbles.length) return;
    this.savingConversation.set(true);
    const transcript = bubbles
      .map((b) => `Speaker ${b.speaker}: ${b.originalText}${b.translatedText ? `\n→ ${b.translatedText}` : ''}`)
      .join('\n\n');
    const durationSeconds = this.conversationStartMs ? Math.max(1, Math.round((Date.now() - this.conversationStartMs) / 1000)) : 1;

    this.sttService.saveLiveSession({
      sessionType: 'CONVERSATION',
      title: `Live Translation (${this.speaker1Lang()} ↔ ${this.speaker2Lang()})`,
      language: `${this.speaker1Lang()},${this.speaker2Lang()}`,
      mode: 'translate',
      durationSeconds,
      transcript,
      characterCount: transcript.length,
      turns: bubbles.map((b) => ({
        speaker: `Speaker ${b.speaker}`,
        sourceLanguage: b.sourceLang,
        targetLanguage: b.targetLang,
        originalText: b.originalText,
        translatedText: b.translatedText,
      })),
    }).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: () => {
        this.savingConversation.set(false);
        this.toast.success('Live translation session saved to history.');
      },
      error: () => {
        this.savingConversation.set(false);
        this.toast.error('Failed to save session.');
      },
    });
  }

  onTranscribe() {
    const file = this.selectedFile();
    if (!file) return;

    if (file.size > this.maxFileSize * 1024 * 1024) {
      this.error.set('File is too large. Your plan limit is ' + this.maxFileSize + 'MB.');
      return;
    }

    this.executeTranscription(
      this.sttService.transcribe(file, this.selectedLanguage, this.selectedProvider, this.selectedMode),
      {
        forbiddenMsg: 'Speech-to-Text is available only for Pro plans.',
        tooLargeMsg: 'Audio file is too large for the server to process.',
        fallbackError: 'Transcription failed. Please check the file format.',
      }
    );
  }

  ngOnDestroy(): void {
    this.stopLiveTranslateStream(false);
    if (this.progressInterval) {
      clearInterval(this.progressInterval);
    }
    if (this.audioUrl()) {
      window.URL.revokeObjectURL(this.audioUrl()!);
    }
  }
}
