import { Component, Output, EventEmitter, signal } from '@angular/core';
import { CommonModule } from '@angular/common';

@Component({
  selector: 'app-upload-area',
  standalone: true,
  imports: [CommonModule],
  template: `
    <div
      (dragover)="onDragOver($event)"
      (dragleave)="onDragLeave($event)"
      (drop)="onDrop($event)"
      [class.border-[var(--m-border-cobalt)]]="isDragging()"
      [class.bg-[var(--m-tint-cobalt)]]="isDragging()"
      class="relative group cursor-pointer border border-dashed border-[var(--m-border)] bg-[var(--m-card)] rounded-[8px] p-8 sm:p-10 text-center transition-colors hover:border-[var(--m-border-cobalt)]"
    >
      <label for="stt-audio-upload" class="sr-only">Upload audio file for transcription</label>
      <input
        id="stt-audio-upload"
        type="file"
        (change)="onFileSelected($event)"
        accept=".mp3,.wav,.m4a,.ogg"
        class="absolute inset-0 w-full h-full opacity-0 cursor-pointer"
        #fileInput
      />

      <div class="flex flex-col items-center gap-3">
        <div
          class="w-12 h-12 rounded-[6px] bg-[var(--m-tint-cobalt)] border border-[var(--m-border)] flex items-center justify-center text-[var(--m-cobalt-text)]"
        >
          <svg class="w-6 h-6" fill="none" stroke="currentColor" viewBox="0 0 24 24">
            <path
              stroke-linecap="round"
              stroke-linejoin="round"
              stroke-width="2"
              d="M7 16a4 4 0 01-.88-7.903A5 5 0 1115.9 6L16 6a5 5 0 011 9.9M15 13l-3-3m0 0l-3 3m3-3v12"
            ></path>
          </svg>
        </div>

        @if (!selectedFile()) {
          <div>
            <h3 class="font-display text-base sm:text-lg font-bold text-[var(--m-ink)] mb-1">
              Drag and drop audio file
            </h3>
            <p class="text-sm text-[var(--m-muted)]">or click to browse from computer</p>
          </div>
        } @else {
          <div>
            <h3 class="font-display text-base sm:text-lg font-bold text-[var(--m-cobalt-text)] mb-1">{{ selectedFile()?.name }}</h3>
            <p class="text-sm text-[var(--m-muted)] tabular-nums">
              {{ (selectedFile()?.size || 0) / 1024 / 1024 | number: '1.1-2' }} MB
            </p>
          </div>
        }

        <div class="mt-2 flex flex-wrap justify-center gap-2">
          @for (fmt of ['MP3', 'WAV', 'M4A', 'OGG']; track fmt) {
            <span
              class="px-2.5 py-0.5 text-[11px] font-semibold rounded-[4px] bg-[var(--m-control)] border border-[var(--m-border)] text-[var(--m-muted)]"
            >
              {{ fmt }}
            </span>
          }
        </div>
      </div>
    </div>
  `,
})
export class UploadAreaComponent {
  @Output() fileChange = new EventEmitter<File>();

  isDragging = signal(false);
  selectedFile = signal<File | null>(null);

  onDragOver(event: DragEvent) {
    event.preventDefault();
    event.stopPropagation();
    this.isDragging.set(true);
  }

  onDragLeave(event: DragEvent) {
    event.preventDefault();
    event.stopPropagation();
    this.isDragging.set(false);
  }

  onDrop(event: DragEvent) {
    event.preventDefault();
    event.stopPropagation();
    this.isDragging.set(false);

    const files = event.dataTransfer?.files;
    if (files && files.length > 0) {
      this.handleFile(files[0]);
    }
  }

  onFileSelected(event: Event) {
    const input = event.target as HTMLInputElement;
    if (input.files && input.files.length > 0) {
      this.handleFile(input.files[0]);
    }
  }

  private handleFile(file: File) {
    this.selectedFile.set(file);
    this.fileChange.emit(file);
  }
}
