import { Component, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { NavbarComponent } from '../../shared/components/navbar/navbar.component';
import { ToastService } from '../../core/services/toast.service';

export type AudioToolTab = 'isolation' | 'voice-changer' | 'sound-effects';

@Component({
  selector: 'app-audio-tools',
  standalone: true,
  imports: [CommonModule, FormsModule, NavbarComponent],
  template: `
    <div class="min-h-screen bg-[var(--m-bg)] text-[var(--m-ink)] flex flex-col font-sans antialiased">
      <app-navbar mode="studio"></app-navbar>

      <div class="flex-1 flex flex-col lg:flex-row min-h-[calc(100vh-64px)]">
        <!-- Left Setup Rail (340px desktop) -->
        <aside class="w-full lg:w-[340px] shrink-0 bg-[var(--m-sheet)] border-b lg:border-b-0 lg:border-r border-[var(--m-border)] p-[24px] flex flex-col justify-between gap-6">
          <div class="flex flex-col gap-[16px]">
            <div class="flex items-center justify-between gap-2">
              <h2 class="text-[15px] font-bold text-[var(--m-ink)]">
                @switch (activeTab()) {
                  @case ('isolation') { Processing Setup }
                  @case ('voice-changer') { Voice Changer Setup }
                  @case ('sound-effects') { Sound Effects Setup }
                }
              </h2>
              <span class="text-[12px] font-semibold text-[var(--m-cobalt-text)]">
                {{ activeTab() === 'isolation' ? 'Pro & Pro Plus' : 'Pro Plus' }}
              </span>
            </div>

            @if (activeTab() === 'isolation') {
              <div class="flex flex-col gap-[6px]">
                <span class="text-[12px] font-semibold text-[var(--m-muted)]">Active Utility</span>
                <div class="h-[42px] px-[14px] rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] flex items-center justify-between">
                  <span class="text-[14px] font-medium text-[var(--m-ink)]">Audio Isolation</span>
                  <span class="text-[12px] font-semibold text-[var(--m-emerald-text)]">Pro</span>
                </div>
              </div>

              <div class="flex flex-col gap-[6px]">
                <label for="noise-mode" class="text-[12px] font-semibold text-[var(--m-muted)]">Noise Floor Target</label>
                <select
                  id="noise-mode"
                  [(ngModel)]="noiseMode"
                  class="w-full h-[42px] px-[14px] rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] text-[14px] font-medium text-[var(--m-ink)] focus:outline-none focus:border-[var(--m-border-cobalt)]"
                >
                  <option value="standard">Broadcast Clean (-36 dB)</option>
                  <option value="aggressive">Heavy Ambient (-48 dB)</option>
                  <option value="podcast">Podcast Voice Focus (-28 dB)</option>
                </select>
              </div>

              <div class="flex flex-col gap-[6px]">
                <span class="text-[12px] font-semibold text-[var(--m-muted)]">Output Codec</span>
                <div class="grid grid-cols-2 gap-[8px]">
                  <button
                    type="button"
                    (click)="outputCodec = 'mp3'"
                    [class]="outputCodec === 'mp3'
                      ? 'h-[38px] rounded-[6px] bg-[var(--m-ink)] text-[var(--m-bg)] text-[13px] font-semibold cursor-pointer transition-colors'
                      : 'h-[38px] rounded-[6px] bg-[var(--m-card)] border border-[var(--m-border)] text-[var(--m-muted)] hover:text-[var(--m-ink)] text-[13px] font-medium cursor-pointer transition-colors'"
                  >
                    MP3 48k
                  </button>
                  <button
                    type="button"
                    (click)="outputCodec = 'wav'"
                    [class]="outputCodec === 'wav'
                      ? 'h-[38px] rounded-[6px] bg-[var(--m-ink)] text-[var(--m-bg)] text-[13px] font-semibold cursor-pointer transition-colors'
                      : 'h-[38px] rounded-[6px] bg-[var(--m-card)] border border-[var(--m-border)] text-[var(--m-muted)] hover:text-[var(--m-ink)] text-[13px] font-medium cursor-pointer transition-colors'"
                  >
                    WAV
                  </button>
                </div>
              </div>
            }

            @if (activeTab() === 'voice-changer') {
              <div class="flex flex-col gap-[6px]">
                <label for="target-voice" class="text-[12px] font-semibold text-[var(--m-muted)]">Target Speaker</label>
                <select
                  id="target-voice"
                  [(ngModel)]="targetVoice"
                  class="w-full h-[42px] px-[14px] rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] text-[14px] font-medium text-[var(--m-ink)] focus:outline-none focus:border-[var(--m-border-cobalt)]"
                >
                  <option value="adam">Adam (Deep Narration)</option>
                  <option value="kavya">Kavya (hi-IN, Natural)</option>
                  <option value="aarav">Aarav (en-IN, Studio)</option>
                  <option value="rachel">Rachel (en-US, Warm)</option>
                </select>
              </div>
              <div class="flex flex-col gap-[6px]">
                <label for="vocal-stability" class="text-[12px] font-semibold text-[var(--m-muted)]">Vocal Stability</label>
                <select
                  id="vocal-stability"
                  [(ngModel)]="vocalStability"
                  class="w-full h-[42px] px-[14px] rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] text-[14px] font-medium text-[var(--m-ink)] focus:outline-none focus:border-[var(--m-border-cobalt)]"
                >
                  <option value="0.75">0.75 (Balanced)</option>
                  <option value="0.50">0.50 (Expressive)</option>
                  <option value="0.90">0.90 (Consistent)</option>
                </select>
              </div>
              <div class="flex flex-col gap-[6px]">
                <label for="pre-denoise" class="text-[12px] font-semibold text-[var(--m-muted)]">Pre-denoise Source</label>
                <select
                  id="pre-denoise"
                  [(ngModel)]="preDenoise"
                  class="w-full h-[42px] px-[14px] rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] text-[14px] font-medium text-[var(--m-ink)] focus:outline-none focus:border-[var(--m-border-cobalt)]"
                >
                  <option value="enabled">Enabled (-36 dB)</option>
                  <option value="disabled">Disabled (Raw)</option>
                </select>
              </div>
            }

            @if (activeTab() === 'sound-effects') {
              <div class="flex flex-col gap-[6px]">
                <label for="sfx-duration" class="text-[12px] font-semibold text-[var(--m-muted)]">Duration (seconds)</label>
                <select
                  id="sfx-duration"
                  [(ngModel)]="sfxDuration"
                  class="w-full h-[42px] px-[14px] rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] text-[14px] font-medium text-[var(--m-ink)] focus:outline-none focus:border-[var(--m-border-cobalt)]"
                >
                  <option [ngValue]="5">5.0 seconds</option>
                  <option [ngValue]="10">10.0 seconds</option>
                  <option [ngValue]="15">15.0 seconds</option>
                  <option [ngValue]="22">22.0 seconds</option>
                </select>
              </div>
              <div class="flex flex-col gap-[6px]">
                <label for="sfx-adherence" class="text-[12px] font-semibold text-[var(--m-muted)]">Prompt Adherence</label>
                <select
                  id="sfx-adherence"
                  [(ngModel)]="promptAdherence"
                  class="w-full h-[42px] px-[14px] rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] text-[14px] font-medium text-[var(--m-ink)] focus:outline-none focus:border-[var(--m-border-cobalt)]"
                >
                  <option value="high">High (0.65)</option>
                  <option value="balanced">Balanced (0.45)</option>
                  <option value="strict">Strict (0.85)</option>
                </select>
              </div>
              <div class="flex flex-col gap-[6px]">
                <label for="sfx-format" class="text-[12px] font-semibold text-[var(--m-muted)]">Output Format</label>
                <select
                  id="sfx-format"
                  [(ngModel)]="outputFormat"
                  class="w-full h-[42px] px-[14px] rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] text-[14px] font-medium text-[var(--m-ink)] focus:outline-none focus:border-[var(--m-border-cobalt)]"
                >
                  <option value="mp3">MP3 44.1 kHz</option>
                  <option value="wav">WAV (Lossless)</option>
                </select>
              </div>
            }
          </div>

          <div class="pt-[16px] border-t border-[var(--m-border)] text-[12px] text-[var(--m-muted)] leading-normal flex flex-col gap-[6px]">
            <div class="font-semibold text-[var(--m-ink)]">
              @switch (activeTab()) {
                @case ('isolation') { Audio Utilities Quota }
                @case ('voice-changer') { Speech-to-Speech Transfer }
                @case ('sound-effects') { Custom Foley Generation }
              }
            </div>
            <span>
              @switch (activeTab()) {
                @case ('isolation') { Isolate ambient noise on Pro, or unlock Speech-to-Speech Voice Changer and Sound Effects on Pro Plus. }
                @case ('voice-changer') { Preserves original timing, pauses, and vocal inflection onto target voice. }
                @case ('sound-effects') { Describe acoustic environment, texture, and timing cues up to 22 seconds. }
              }
            </span>
          </div>
        </aside>

        <!-- Main Stage + 80px Bottom Dock -->
        <main class="flex-1 flex flex-col min-w-0">
          <!-- Submenu Tabs Bar -->
          <div class="h-[52px] px-6 sm:px-[36px] border-b border-[var(--m-border)] flex items-center justify-between gap-4 overflow-x-auto shrink-0">
            <div class="flex items-center gap-[24px] h-full">
              <button
                type="button"
                (click)="activeTab.set('isolation')"
                class="h-full inline-flex items-center text-[14px] border-b-2 -mb-px whitespace-nowrap transition-colors cursor-pointer"
                [ngClass]="
                  activeTab() === 'isolation'
                    ? 'border-[var(--m-cobalt)] text-[var(--m-ink)] font-semibold'
                    : 'border-transparent text-[var(--m-muted)] hover:text-[var(--m-ink)] font-medium'
                "
              >
                Audio Isolation
              </button>
              <button
                type="button"
                (click)="activeTab.set('voice-changer')"
                class="h-full inline-flex items-center text-[14px] border-b-2 -mb-px whitespace-nowrap transition-colors cursor-pointer"
                [ngClass]="
                  activeTab() === 'voice-changer'
                    ? 'border-[var(--m-cobalt)] text-[var(--m-ink)] font-semibold'
                    : 'border-transparent text-[var(--m-muted)] hover:text-[var(--m-ink)] font-medium'
                "
              >
                Voice Changer
              </button>
              <button
                type="button"
                (click)="activeTab.set('sound-effects')"
                class="h-full inline-flex items-center text-[14px] border-b-2 -mb-px whitespace-nowrap transition-colors cursor-pointer"
                [ngClass]="
                  activeTab() === 'sound-effects'
                    ? 'border-[var(--m-cobalt)] text-[var(--m-ink)] font-semibold'
                    : 'border-transparent text-[var(--m-muted)] hover:text-[var(--m-ink)] font-medium'
                "
              >
                Sound Effects
              </button>
            </div>
            <span class="hidden sm:inline text-[12px] font-medium text-[var(--m-muted)] whitespace-nowrap">
              @switch (activeTab()) {
                @case ('isolation') { Max upload 50 MB }
                @case ('voice-changer') { Speech-to-Speech Pro Plus }
                @case ('sound-effects') { Custom SFX 0.5s to 22s }
              }
            </span>
          </div>

          <!-- Active Tool Workspace -->
          <div class="flex-1 p-6 sm:p-10 lg:px-[48px] lg:py-[32px] flex flex-col gap-[20px]">
            @if (activeTab() === 'isolation') {
              <div>
                <h1 class="font-display text-[26px] font-bold tracking-[-0.6px] text-[var(--m-ink)]">Audio Isolation Workbench</h1>
                <p class="text-[15px] text-[var(--m-muted)] mt-1">
                  Upload field recordings, interviews, or voice memos to remove ambient hum and isolate clean vocals.
                </p>
              </div>
              <label
                class="w-full min-h-[248px] rounded-[12px] border-[1.5px] border-dashed border-[var(--m-border-cobalt)] bg-[var(--m-card)] hover:bg-[var(--m-tint-cobalt)]/20 flex flex-col items-center justify-center gap-[12px] px-[24px] py-[42px] text-center cursor-pointer transition-colors"
              >
                <input type="file" accept="audio/*" class="sr-only" (change)="onFileSelected($event)" />
                <div class="w-[48px] h-[48px] rounded-full bg-[var(--m-tint-cobalt)] text-[var(--m-cobalt-text)] flex items-center justify-center shrink-0">
                  <svg class="w-[22px] h-[22px]" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24">
                    <path stroke-linecap="round" stroke-linejoin="round" d="M4 16v2a2 2 0 002 2h12a2 2 0 002-2v-2M12 4v11m0-11l-4 4m4-4l4 4"></path>
                  </svg>
                </div>
                <div class="font-display text-[18px] font-bold text-[var(--m-ink)]">
                  {{ selectedFileName() || 'Drag and drop audio file' }}
                </div>
                <div class="text-[13.5px] text-[var(--m-muted)]">
                  {{ selectedFileName() ? 'Click to replace audio file.' : 'or click to browse from computer (No audio file selected yet).' }}
                </div>
                <div class="text-[13px] text-[var(--m-muted)]">
                  Supported formats: MP3, WAV, M4A, OGG, FLAC (max 50 MB)
                </div>
              </label>
            }

            @if (activeTab() === 'voice-changer') {
              <div>
                <h1 class="font-display text-[26px] font-bold tracking-[-0.6px] text-[var(--m-ink)]">Voice Changer Workbench</h1>
                <p class="text-[15px] text-[var(--m-muted)] mt-1">
                  Transfer cadence and delivery from source speech onto any target international or regional voice.
                </p>
              </div>
              <label
                class="w-full min-h-[248px] rounded-[12px] border-[1.5px] border-dashed border-[var(--m-border-cobalt)] bg-[var(--m-card)] hover:bg-[var(--m-tint-cobalt)]/20 flex flex-col items-center justify-center gap-[12px] px-[24px] py-[42px] text-center cursor-pointer transition-colors"
              >
                <input type="file" accept="audio/*" class="sr-only" (change)="onFileSelected($event)" />
                <div class="w-[48px] h-[48px] rounded-full bg-[var(--m-tint-cobalt)] text-[var(--m-cobalt-text)] flex items-center justify-center shrink-0">
                  <svg class="w-[22px] h-[22px]" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24">
                    <path stroke-linecap="round" stroke-linejoin="round" d="M4 16v2a2 2 0 002 2h12a2 2 0 002-2v-2M12 4v11m0-11l-4 4m4-4l4 4"></path>
                  </svg>
                </div>
                <div class="font-display text-[18px] font-bold text-[var(--m-ink)]">
                  {{ selectedFileName() || 'Upload source speech track' }}
                </div>
                <div class="text-[13.5px] text-[var(--m-muted)]">
                  {{ selectedFileName() ? 'Click to replace audio file.' : 'or click to browse from computer (No audio file selected yet).' }}
                </div>
                <div class="text-[13px] text-[var(--m-muted)]">
                  Supported formats: MP3, WAV, M4A, OGG, FLAC (max 50 MB)
                </div>
              </label>
            }

            @if (activeTab() === 'sound-effects') {
              <div>
                <h1 class="font-display text-[26px] font-bold tracking-[-0.6px] text-[var(--m-ink)]">Sound Effects Workbench</h1>
                <p class="text-[15px] text-[var(--m-muted)] mt-1">
                  Generate broadcast-ready ambient foley, transitions, and sound beds from natural language prompts.
                </p>
              </div>
              <div class="bg-[var(--m-card)] border border-[var(--m-border)] rounded-[8px] p-[20px] flex flex-col gap-[12px]">
                <label for="sfx-prompt" class="text-[12px] font-semibold text-[var(--m-muted)]">Acoustic Prompt</label>
                <textarea
                  id="sfx-prompt"
                  [(ngModel)]="sfxPrompt"
                  rows="3"
                  placeholder="Gentle rain falling on a corrugated tin roof at night with distant low rolling thunder."
                  class="w-full px-[14px] py-[12px] rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] text-[14px] text-[var(--m-ink)] leading-relaxed focus:outline-none focus:border-[var(--m-border-cobalt)] resize-y"
                ></textarea>
                <div class="flex flex-wrap items-center gap-[8px]">
                  <button
                    type="button"
                    (click)="sfxPrompt = 'Gentle rain falling on a corrugated tin roof at night with distant low rolling thunder.'"
                    class="px-[10px] py-[5px] rounded-[4px] bg-[var(--m-control)] border border-[var(--m-border)] text-[12px] font-medium text-[var(--m-muted)] hover:text-[var(--m-ink)] transition-colors cursor-pointer"
                  >
                    Rain and Thunder
                  </button>
                  <button
                    type="button"
                    (click)="sfxPrompt = 'Crisp broadcast newsroom transition sting with subtle synth swell.'"
                    class="px-[10px] py-[5px] rounded-[4px] bg-[var(--m-control)] border border-[var(--m-border)] text-[12px] font-medium text-[var(--m-muted)] hover:text-[var(--m-ink)] transition-colors cursor-pointer"
                  >
                    Broadcast Sting
                  </button>
                  <button
                    type="button"
                    (click)="sfxPrompt = 'Warm ambient espresso bar murmur with soft ceramic cup clinks.'"
                    class="px-[10px] py-[5px] rounded-[4px] bg-[var(--m-control)] border border-[var(--m-border)] text-[12px] font-medium text-[var(--m-muted)] hover:text-[var(--m-ink)] transition-colors cursor-pointer"
                  >
                    Studio Cafe Ambience
                  </button>
                </div>
              </div>
            }
          </div>

          <!-- Consistent 80px Dark Bottom Dock -->
          <div class="h-[80px] px-6 sm:px-9 bg-[var(--m-transport)] border-t border-[var(--m-border)] flex items-center justify-between gap-4 shrink-0">
            <button
              type="button"
              (click)="onPrimaryAction()"
              class="h-[42px] px-5 rounded-[6px] bg-[var(--m-cobalt)] hover:bg-[var(--m-cobalt-hover)] text-white text-[14px] font-semibold transition-colors cursor-pointer shrink-0"
            >
              @switch (activeTab()) {
                @case ('isolation') { Isolate Audio }
                @case ('voice-changer') { Convert Voice }
                @case ('sound-effects') { Generate Sound Effect }
              }
            </button>

            <span class="hidden sm:inline text-[13px] text-[#A0A8B8] truncate">
              {{ selectedFileName() || (activeTab() === 'sound-effects' ? 'Enter a prompt to generate audio.' : 'No audio file selected yet.') }}
            </span>

            <button
              type="button"
              (click)="resetCurrent()"
              class="h-[40px] px-4 rounded-[6px] bg-white/10 hover:bg-white/15 border border-white/15 text-white text-[13px] font-medium transition-colors cursor-pointer shrink-0"
            >
              Clear
            </button>
          </div>
        </main>
      </div>
    </div>
  `,
})
export class AudioToolsComponent {
  private toastService = inject(ToastService);

  activeTab = signal<AudioToolTab>('isolation');
  selectedFileName = signal('');
  noiseMode = 'standard';
  outputCodec: 'mp3' | 'wav' = 'mp3';
  targetVoice = 'adam';
  vocalStability = '0.75';
  preDenoise = 'enabled';
  sfxPrompt = '';
  sfxDuration = 5;
  promptAdherence = 'high';
  outputFormat = 'mp3';

  onFileSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    if (file) {
      this.selectedFileName.set(file.name);
    }
  }

  onPrimaryAction(): void {
    if (this.activeTab() === 'sound-effects') {
      if (!this.sfxPrompt.trim()) {
        this.toastService.error('Please enter a sound effect prompt first.');
        return;
      }
      this.toastService.info('Sound Effects backend endpoint is not connected yet.');
      return;
    }
    if (!this.selectedFileName()) {
      this.toastService.error('Please select an audio file first.');
      return;
    }
    const label = this.activeTab() === 'isolation' ? 'Audio Isolation' : 'Voice Changer';
    this.toastService.info(`${label} backend endpoint is not connected yet.`);
  }

  resetCurrent(): void {
    this.selectedFileName.set('');
    this.sfxPrompt = '';
  }
}
