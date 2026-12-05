import {
  Component,
  Input,
  Output,
  EventEmitter,
  signal,
  ViewChild,
  ElementRef,
} from '@angular/core';
import { CommonModule } from '@angular/common';

@Component({
  selector: 'app-tts-output',
  standalone: true,
  imports: [CommonModule],
  template: `
    <div
      class="bg-white dark:bg-primary-900 rounded-xl border border-primary-300 dark:border-primary-700 overflow-hidden"
    >
      <div class="px-6 py-4 border-b border-primary-200 dark:border-primary-800">
        <h2 class="text-lg sm:text-sm font-semibold text-primary-900 dark:text-white">
          Generated Audio
        </h2>
      </div>
      <div class="p-6">
        <div class="flex flex-col sm:flex-row items-center justify-between gap-6 w-full">
          <div class="flex items-center gap-4 w-full sm:flex-1">
            <button
              type="button"
              [attr.aria-label]="isPlaying ? 'Pause generated audio' : 'Play generated audio'"
              (click)="togglePlayPause()"
              class="w-14 h-14 rounded-full bg-[#6366F1] hover:bg-[#4F46E5] text-white flex items-center justify-center active:scale-95 transition-colors shadow-sm shrink-0"
            >
              @if (!isPlaying) {
                <svg class="w-6 h-6 ml-0.5" fill="currentColor" viewBox="0 0 24 24">
                  <path d="M8 5v14l11-7z" />
                </svg>
              }
              @if (isPlaying) {
                <svg class="w-5 h-5" fill="currentColor" viewBox="0 0 24 24">
                  <path d="M6 4h4v16H6V4zm8 0h4v16h-4V4z" />
                </svg>
              }
            </button>

            <div class="flex-1 w-full">
              <div class="flex justify-between text-xs text-primary-500 mb-1">
                <span>{{ currentTime | number: '1.1-1' }}s</span>
                <span>{{ duration | number: '1.1-1' }}s</span>
              </div>
              <button
                type="button"
                role="slider"
                aria-label="Audio playback timeline"
                [attr.aria-valuemin]="0"
                [attr.aria-valuemax]="duration"
                [attr.aria-valuenow]="currentTime"
                (click)="seekAudio($event)"
                class="w-full h-11 flex items-center cursor-pointer group"
              >
                <span class="w-full h-2 bg-primary-100 dark:bg-primary-800 rounded-full overflow-hidden block">
                  <span
                    class="block h-full bg-[#6366F1] rounded-full"
                    [style.width.%]="progressPercent"
                  ></span>
                </span>
              </button>
            </div>
          </div>

          <button
            type="button"
            (click)="download.emit()"
            class="flex items-center justify-center gap-2 w-full sm:w-40 min-h-[48px] h-12 rounded-xl font-semibold text-sm text-white bg-accent-600 hover:bg-accent-700 transition-colors shadow-sm active:scale-95 shrink-0"
          >
            <svg class="w-5 h-5 shrink-0" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path
                stroke-linecap="round"
                stroke-linejoin="round"
                stroke-width="2"
                d="M4 16v1a3 3 0 003 3h10a3 3 0 003-3v-1m-4-4l-4 4m0 0l-4-4m4 4V4"
              ></path>
            </svg>
            <span class="whitespace-nowrap">Download</span>
          </button>
        </div>
      </div>
      <audio
        #audioPlayer
        [src]="audioUrl"
        (timeupdate)="onTimeUpdate($event)"
        (play)="isPlaying = true"
        (pause)="isPlaying = false"
        (ended)="isPlaying = false"
      ></audio>
    </div>
  `,
})
export class TtsOutputComponent {
  @Input() audioUrl: string | null = null;
  @Output() download = new EventEmitter<void>();

  @ViewChild('audioPlayer') audioPlayerRef!: ElementRef<HTMLAudioElement>;

  isPlaying = false;
  currentTime = 0;
  duration = 0;

  get progressPercent(): number {
    return this.duration ? (this.currentTime / this.duration) * 100 : 0;
  }

  onTimeUpdate(event: Event): void {
    const audio = event.target as HTMLAudioElement;
    this.currentTime = audio.currentTime;
    this.duration = audio.duration || 0;
  }

  togglePlayPause(): void {
    const audio = this.audioPlayerRef.nativeElement;
    if (!audio) return;
    this.isPlaying ? audio.pause() : audio.play();
  }

  seekAudio(event: MouseEvent): void {
    const bar = event.currentTarget as HTMLElement;
    const audio = this.audioPlayerRef.nativeElement;
    if (audio && audio.duration) {
      audio.currentTime = (event.offsetX / bar.clientWidth) * audio.duration;
    }
  }
}
