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
        <aside class="w-full lg:w-[340px] shrink-0 bg-[var(--m-sheet)] border-b lg:border-b-0 lg:border-r border-[var(--m-border)] p-6 flex flex-col justify-between gap-6">
          <div class="flex flex-col gap-5">
            <h2 class="font-display text-[16px] font-bold text-[var(--m-ink)]">
              @switch (activeTab()) {
                @case ('isolation') { Isolation Setup }
                @case ('voice-changer') { Voice Changer Setup }
                @case ('sound-effects') { Sound Effect Setup }
              }
            </h2>

            @if (activeTab() === 'isolation') {
              <div class="flex flex-col gap-1.5">
                <label for="noise-mode" class="text-[12px] font-semibold text-[var(--m-muted)]">Noise Reduction Mode</label>
                <select
                  id="noise-mode"
                  [(ngModel)]="noiseMode"
                  class="w-full h-[40px] px-3 rounded-[6px] bg-[var(--m-card)] border border-[var(--m-border)] text-[14px] text-[var(--m-ink)] focus:outline-none focus:border-[var(--m-border-cobalt)]"
                >
                  <option value="standard">Studio Clean (Balanced)</option>
                  <option value="aggressive">Heavy Ambient Removal</option>
                  <option value="podcast">Podcast Voice Focus</option>
                </select>
              </div>
              <div class="flex flex-col gap-1.5">
                <div class="flex items-center justify-between text-[12px] font-semibold text-[var(--m-muted)]">
                  <label for="isolation-strength">Strength</label>
                  <span class="tabular-nums text-[var(--m-ink)]">{{ isolationStrength }}%</span>
                </div>
                <input
                  id="isolation-strength"
                  type="range"
                  min="10"
                  max="100"
                  [(ngModel)]="isolationStrength"
                  class="w-full accent-[var(--m-cobalt)]"
                />
              </div>
            }

            @if (activeTab() === 'voice-changer') {
              <div class="flex flex-col gap-1.5">
                <label for="target-voice" class="text-[12px] font-semibold text-[var(--m-muted)]">Target Voice</label>
                <select
                  id="target-voice"
                  [(ngModel)]="targetVoice"
                  class="w-full h-[40px] px-3 rounded-[6px] bg-[var(--m-card)] border border-[var(--m-border)] text-[14px] text-[var(--m-ink)] focus:outline-none focus:border-[var(--m-border-cobalt)]"
                >
                  <option value="kavya">Kavya (hi-IN, Natural)</option>
                  <option value="aarav">Aarav (en-IN, Studio)</option>
                  <option value="adam">Adam (en-US, Broadcast)</option>
                  <option value="rachel">Rachel (en-US, Warm)</option>
                </select>
              </div>
              <div class="flex flex-col gap-1.5">
                <label for="pitch-shift" class="text-[12px] font-semibold text-[var(--m-muted)]">Cadence Preservation</label>
                <select
                  id="pitch-shift"
                  [(ngModel)]="cadenceMode"
                  class="w-full h-[40px] px-3 rounded-[6px] bg-[var(--m-card)] border border-[var(--m-border)] text-[14px] text-[var(--m-ink)] focus:outline-none focus:border-[var(--m-border-cobalt)]"
                >
                  <option value="natural">Preserve Speaker Emotion</option>
                  <option value="neutral">Smooth Studio Neutral</option>
                </select>
              </div>
            }

            @if (activeTab() === 'sound-effects') {
              <div class="flex flex-col gap-1.5">
                <div class="flex items-center justify-between text-[12px] font-semibold text-[var(--m-muted)]">
                  <label for="sfx-duration">Duration</label>
                  <span class="tabular-nums text-[var(--m-ink)]">{{ sfxDuration }}s</span>
                </div>
                <input
                  id="sfx-duration"
                  type="range"
                  min="1"
                  max="20"
                  [(ngModel)]="sfxDuration"
                  class="w-full accent-[var(--m-cobalt)]"
                />
              </div>
              <div class="flex flex-col gap-1.5">
                <label for="sfx-format" class="text-[12px] font-semibold text-[var(--m-muted)]">Output Format</label>
                <select
                  id="sfx-format"
                  [(ngModel)]="outputFormat"
                  class="w-full h-[40px] px-3 rounded-[6px] bg-[var(--m-card)] border border-[var(--m-border)] text-[14px] text-[var(--m-ink)] focus:outline-none focus:border-[var(--m-border-cobalt)]"
                >
                  <option value="mp3">MP3 (44.1 kHz)</option>
                  <option value="wav">WAV (Lossless)</option>
                </select>
              </div>
            }
          </div>

          <div class="pt-4 border-t border-[var(--m-border)] text-[12px] text-[var(--m-muted)] leading-relaxed">
            <div class="font-semibold text-[var(--m-ink)] mb-1">Audio Tools Preview</div>
            UI ready for backend integration. Connect audio processing endpoints to enable live output.
          </div>
        </aside>

        <!-- Main Stage + 80px Bottom Dock -->
        <main class="flex-1 flex flex-col min-w-0">
          <!-- Submenu Tabs Bar -->
          <div class="h-[52px] px-6 sm:px-9 border-b border-[var(--m-border)] flex items-center gap-6 overflow-x-auto shrink-0">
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

          <!-- Active Tool Workspace -->
          <div class="flex-1 p-6 sm:p-10 lg:px-12 flex flex-col gap-6">
            @if (activeTab() === 'isolation') {
              <div>
                <h1 class="font-display text-[28px] font-bold tracking-[-0.6px] text-[var(--m-ink)]">Audio Isolation</h1>
                <p class="text-[14px] text-[var(--m-muted)] mt-1">
                  Remove background noise and isolate clean speech from field recordings.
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
                <h1 class="font-display text-[28px] font-bold tracking-[-0.6px] text-[var(--m-ink)]">Voice Changer</h1>
                <p class="text-[14px] text-[var(--m-muted)] mt-1">
                  Transform recorded speech into another studio voice while keeping pacing intact.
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
                <h1 class="font-display text-[28px] font-bold tracking-[-0.6px] text-[var(--m-ink)]">Sound Effects</h1>
                <p class="text-[14px] text-[var(--m-muted)] mt-1">
                  Describe the ambience or effect you need and generate downloadable audio.
                </p>
              </div>
              <textarea
                [(ngModel)]="sfxPrompt"
                rows="6"
                placeholder="Describe a sound effect, e.g. Soft monsoon rain on a tin roof with distant thunder..."
                class="w-full p-4 rounded-[8px] bg-[var(--m-card)] border border-[var(--m-border)] text-[14px] text-[var(--m-ink)] leading-relaxed focus:outline-none focus:border-[var(--m-border-cobalt)] resize-y"
              ></textarea>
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
                @case ('sound-effects') { Generate Effect }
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
  isolationStrength = 75;
  targetVoice = 'kavya';
  cadenceMode = 'natural';
  sfxPrompt = '';
  sfxDuration = 6;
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
