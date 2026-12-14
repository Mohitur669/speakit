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
      class="relative group cursor-pointer w-full min-h-[248px] flex flex-col items-center justify-center border-[1.5px] border-dashed border-[var(--m-border-cobalt)] bg-[var(--m-card)] hover:bg-[var(--m-tint-cobalt)]/20 rounded-[12px] px-[24px] py-[42px] text-center transition-colors"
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

      <div class="flex flex-col items-center justify-center gap-[12px]">
        <div
          class="w-[48px] h-[48px] rounded-full bg-[var(--m-tint-cobalt)] text-[var(--m-cobalt-text)] flex items-center justify-center shrink-0"
        >
          <svg class="w-[22px] h-[22px]" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24">
            <path stroke-linecap="round" stroke-linejoin="round" d="M4 16v2a2 2 0 002 2h12a2 2 0 002-2v-2M12 4v11m0-11l-4 4m4-4l4 4"></path>
          </svg>
        </div>

        @if (!selectedFile()) {
          <h3 class="font-display text-[18px] font-bold text-[var(--m-ink)]">
            Drag and drop audio file
          </h3>
          <p class="text-[13.5px] text-[var(--m-muted)]">
            or click to browse from computer (No audio file selected yet).
          </p>
        } @else {
          <h3 class="font-display text-[18px] font-bold text-[var(--m-cobalt-text)]">
            {{ selectedFile()?.name }}
          </h3>
          <p class="text-[13.5px] text-[var(--m-muted)] tabular-nums">
            {{ (selectedFile()?.size || 0) / 1024 / 1024 | number: '1.1-2' }} MB selected — click to replace
          </p>
        }

        <p class="text-[13px] text-[var(--m-muted)]">
          Supported formats: MP3, WAV, M4A, OGG, FLAC (max 500 MB)
        </p>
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
