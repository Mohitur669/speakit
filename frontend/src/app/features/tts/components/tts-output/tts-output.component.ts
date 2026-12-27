import { Component, ElementRef, EventEmitter, Input, OnChanges, Output, SimpleChanges, ViewChild } from '@angular/core';

@Component({
  selector: 'app-tts-output',
  standalone: true,
  template: `
    @if (audioUrl) {
      <div class="flex flex-wrap sm:flex-nowrap items-center gap-4 w-full min-w-0">
        <audio
          #audioPlayer
          [src]="audioUrl"
          (timeupdate)="onTimeUpdate()"
          (loadedmetadata)="onLoadedMetadata()"
          (ended)="onEnded()"
          (play)="isPlaying = true"
          (pause)="isPlaying = false"
          preload="metadata"
        ></audio>

        <!-- Figma Deck Player (24:225) -->
        <div class="flex-1 min-w-[220px] flex items-center gap-[14px] px-[16px] py-[8px] rounded-[6px]">
          <button
            type="button"
            (click)="togglePlayPause()"
            [attr.aria-label]="isPlaying ? 'Pause generated audio' : 'Play generated audio'"
            class="w-[42px] h-[42px] rounded-full bg-[#0F52BA] hover:bg-[#1967D2] text-white flex items-center justify-center shrink-0 transition-colors cursor-pointer"
          >
            @if (isPlaying) {
              <svg class="w-[16px] h-[16px]" viewBox="0 0 24 24" fill="currentColor">
                <rect x="6" y="5" width="4" height="14" rx="1"></rect>
                <rect x="14" y="5" width="4" height="14" rx="1"></rect>
              </svg>
            } @else {
              <svg class="w-[16px] h-[16px] ml-0.5" viewBox="0 0 24 24" fill="currentColor">
                <path d="M8 5.14v14l11-7-11-7z"></path>
              </svg>
            }
          </button>

          <!-- Interactive 20-bar Waveform Track -->
          <div
            role="slider"
            tabindex="0"
            aria-label="Audio playback progress"
            [attr.aria-valuemin]="0"
            [attr.aria-valuemax]="duration || 100"
            [attr.aria-valuenow]="currentTime"
            (click)="seekAudio($event)"
            (keydown.arrowright)="nudgeTime(2)"
            (keydown.arrowleft)="nudgeTime(-2)"
            class="flex-1 min-w-0 flex items-center justify-between gap-[3px] h-[26px] cursor-pointer focus-visible:outline focus-visible:outline-1 focus-visible:outline-[#60A5FA] rounded-[3px]"
          >
            @for (barH of eqBars; track $index) {
              <span
                class="w-[3px] rounded-[1px] transition-[height,background-color] duration-150"
                [style.height.px]="isPlaying && isBarActive($index) ? Math.min(26, barH + (($index % 2 === 0) ? 2 : -1)) : barH"
                [class.bg-[#0F52BA]]="isBarActive($index)"
                [class.bg-[#3E4552]]="!isBarActive($index)"
              ></span>
            }
          </div>

          <span class="text-[12px] font-medium text-[#DCE0E6] tabular-nums shrink-0 whitespace-nowrap">
            {{ formatTime(currentTime) }} / {{ formatTime(duration) }}
          </span>
        </div>

        <!-- Deck Download Btn (24:251) -->
        <button
          type="button"
          (click)="download.emit()"
          class="h-[42px] px-[18px] rounded-[6px] bg-[#1C2029] hover:bg-[#252A36] border border-[#2E3440] text-white text-[14px] font-medium inline-flex items-center gap-[8px] transition-colors shrink-0 cursor-pointer"
        >
          <svg class="w-[15px] h-[15px] text-white" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24">
            <path stroke-linecap="round" stroke-linejoin="round" d="M4 16v2a2 2 0 002 2h12a2 2 0 002-2v-2M7 10l5 5 5-5M12 15V3"></path>
          </svg>
          <span>Download MP3</span>
        </button>
      </div>
    }
  `,
  styles: [
    `
      :host {
        display: flex;
        flex: 1 1 0%;
        min-width: 0;
      }
    `,
  ],
})
export class TtsOutputComponent implements OnChanges {
  @Input() audioUrl: string | null = null;
  @Output() download = new EventEmitter<void>();

  @ViewChild('audioPlayer') audioPlayerRef?: ElementRef<HTMLAudioElement>;

  protected readonly Math = Math;
  readonly eqBars = [10, 18, 24, 14, 22, 16, 26, 12, 20, 14, 24, 18, 10, 22, 16, 12, 20, 14, 8, 15];

  isPlaying = false;
  currentTime = 0;
  duration = 0;

  ngOnChanges(changes: SimpleChanges): void {
    if (changes['audioUrl']) {
      this.isPlaying = false;
      this.currentTime = 0;
      this.duration = 0;
    }
  }

  togglePlayPause(): void {
    const audio = this.audioPlayerRef?.nativeElement;
    if (!audio) return;
    if (audio.paused) {
      audio.play().catch(() => {});
    } else {
      audio.pause();
    }
  }

  seekAudio(event: MouseEvent): void {
    const audio = this.audioPlayerRef?.nativeElement;
    if (!audio || !this.duration) return;
    const rect = (event.currentTarget as HTMLElement).getBoundingClientRect();
    const ratio = Math.min(1, Math.max(0, (event.clientX - rect.left) / rect.width));
    audio.currentTime = ratio * this.duration;
    this.currentTime = audio.currentTime;
  }

  nudgeTime(deltaSeconds: number): void {
    const audio = this.audioPlayerRef?.nativeElement;
    if (!audio || !this.duration) return;
    audio.currentTime = Math.min(this.duration, Math.max(0, audio.currentTime + deltaSeconds));
    this.currentTime = audio.currentTime;
  }

  onTimeUpdate(): void {
    const audio = this.audioPlayerRef?.nativeElement;
    if (audio) {
      this.currentTime = audio.currentTime;
    }
  }

  onLoadedMetadata(): void {
    const audio = this.audioPlayerRef?.nativeElement;
    if (audio && Number.isFinite(audio.duration)) {
      this.duration = audio.duration;
    }
  }

  onEnded(): void {
    this.isPlaying = false;
    this.currentTime = 0;
  }

  isBarActive(index: number): boolean {
    if (!this.duration) return false;
    const ratio = this.currentTime / this.duration;
    return (index + 1) / this.eqBars.length <= ratio;
  }

  formatTime(sec: number): string {
    if (!Number.isFinite(sec) || sec < 0) return '00:00';
    const m = Math.floor(sec / 60);
    const s = Math.floor(sec % 60);
    return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
  }
}
