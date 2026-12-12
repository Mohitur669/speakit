import { Component, ElementRef, EventEmitter, Input, OnChanges, Output, SimpleChanges, ViewChild } from '@angular/core';

@Component({
  selector: 'app-tts-output',
  standalone: true,
  template: `
    @if (audioUrl) {
      <div class="flex flex-wrap items-center gap-3">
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

        <!-- Studio Dark Player Pill -->
        <div class="h-[46px] px-3.5 rounded-[6px] bg-[#181B22] border border-[#2E3440] flex items-center gap-3.5 min-w-[260px] sm:min-w-[320px]">
          <button
            type="button"
            (click)="togglePlayPause()"
            [attr.aria-label]="isPlaying ? 'Pause generated audio' : 'Play generated audio'"
            class="w-[32px] h-[32px] rounded-full bg-[#0F52BA] hover:bg-[#1967D2] text-white flex items-center justify-center shrink-0 transition-colors cursor-pointer"
          >
            @if (isPlaying) {
              <svg class="w-3.5 h-3.5" viewBox="0 0 24 24" fill="currentColor">
                <rect x="6" y="5" width="4" height="14" rx="1"></rect>
                <rect x="14" y="5" width="4" height="14" rx="1"></rect>
              </svg>
            } @else {
              <svg class="w-3.5 h-3.5 ml-0.5" viewBox="0 0 24 24" fill="currentColor">
                <path d="M8 5.14v14l11-7-11-7z"></path>
              </svg>
            }
          </button>

          <!-- Interactive 20-bar Equalizer Scrubber -->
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
            class="flex-1 flex items-center justify-between gap-[3px] h-[24px] cursor-pointer py-0.5 focus-visible:outline focus-visible:outline-1 focus-visible:outline-[#60A5FA] rounded-[3px]"
          >
            @for (barH of eqBars; track $index) {
              <span
                class="w-[3px] rounded-[2px] transition-[height,background-color] duration-150"
                [style.height.px]="isPlaying && isBarActive($index) ? Math.min(22, barH + (($index % 2 === 0) ? 2 : -1)) : barH"
                [class.bg-[#3B82F6]]="isBarActive($index)"
                [class.bg-[#3E4656]]="!isBarActive($index)"
              ></span>
            }
          </div>

          <span class="text-[12px] text-[#9EA6B3] tabular-nums shrink-0">
            {{ formatTime(currentTime) }} / {{ formatTime(duration) }}
          </span>
        </div>

        <!-- Download MP3 Button -->
        <button
          type="button"
          (click)="download.emit()"
          class="h-[46px] px-4 rounded-[6px] bg-[#181B22] hover:bg-[#222732] border border-[#2E3440] text-white text-[13px] font-semibold inline-flex items-center gap-2 transition-colors shrink-0 cursor-pointer"
        >
          <svg class="w-4 h-4 text-[#9EA6B3]" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24">
            <path stroke-linecap="round" stroke-linejoin="round" d="M4 16v2a2 2 0 002 2h12a2 2 0 002-2v-2M7 10l5 5 5-5M12 15V3"></path>
          </svg>
          <span>Download MP3</span>
        </button>
      </div>
    }
  `,
})
export class TtsOutputComponent implements OnChanges {
  @Input() audioUrl: string | null = null;
  @Output() download = new EventEmitter<void>();

  @ViewChild('audioPlayer') audioPlayerRef?: ElementRef<HTMLAudioElement>;

  protected readonly Math = Math;
  readonly eqBars = [10, 18, 13, 20, 16, 11, 19, 14, 22, 12, 17, 15, 21, 11, 16, 18, 12, 19, 14, 10];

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
