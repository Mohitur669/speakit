import {
  Component,
  Input,
  Output,
  EventEmitter,
  OnChanges,
  OnDestroy,
  SimpleChanges,
  signal,
} from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';

@Component({
  selector: 'app-avatar-crop-modal',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="avatar-crop-title"
      class="fixed inset-0 z-[220] flex items-center justify-center p-4 bg-[#F0F5FC]/72 dark:bg-[#0A0F17]/76 backdrop-blur-[14px] motion-safe:animate-fade-in"
    >
      <button
        type="button"
        aria-label="Close crop dialog"
        class="fixed inset-0 z-0 w-full h-full cursor-default"
        (click)="onCancel()"
      ></button>

      <div
        class="relative z-10 w-full max-w-[420px] bg-[var(--m-card)] border border-[var(--m-border)] rounded-[10px] p-5 shadow-[0_16px_40px_rgba(0,0,0,0.16)] dark:shadow-[0_16px_40px_rgba(0,0,0,0.5)] flex flex-col gap-4"
      >
        <!-- Header -->
        <div class="flex items-start justify-between gap-3">
          <div>
            <h3 id="avatar-crop-title" class="font-display text-[17px] font-bold text-[var(--m-ink)]">
              Crop Profile Photo
            </h3>
            <p class="text-[12px] text-[var(--m-muted)] mt-0.5">
              Drag to reposition and adjust zoom to fit the frame.
            </p>
          </div>
          <button
            type="button"
            aria-label="Close dialog"
            (click)="onCancel()"
            class="inline-flex items-center justify-center w-7 h-7 -mt-1 -mr-1.5 rounded-[6px] text-[var(--m-muted)] hover:text-[var(--m-ink)] hover:bg-[var(--m-control)] transition-colors cursor-pointer"
          >
            <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M6 18L18 6M6 6l12 12" />
            </svg>
          </button>
        </div>

        <!-- Crop Viewport -->
        <div
          class="relative w-full h-[310px] rounded-[8px] bg-[#0B0D12] overflow-hidden flex items-center justify-center select-none touch-none"
          [class.cursor-grab]="!dragging()"
          [class.cursor-grabbing]="dragging()"
          (pointerdown)="onPointerDown($event)"
          (pointermove)="onPointerMove($event)"
          (pointerup)="onPointerUp($event)"
          (pointercancel)="onPointerUp($event)"
          (wheel)="onWheel($event)"
        >
          @if (imageUrl(); as src) {
            <img
              [src]="src"
              alt="Avatar crop preview"
              draggable="false"
              (load)="onImageLoad($event)"
              [style.width.px]="baseWidth() * scale()"
              [style.height.px]="baseHeight() * scale()"
              [style.transform]="'translate(' + offsetX() + 'px, ' + offsetY() + 'px)'"
              class="max-w-none pointer-events-none select-none will-change-transform"
            />
          }

          <!-- Circular mask & guide ring -->
          <div
            aria-hidden="true"
            class="pointer-events-none absolute w-[260px] h-[260px] rounded-full border-2 border-white/85 shadow-[0_0_0_9999px_rgba(0,0,0,0.62)]"
          ></div>
        </div>

        <!-- Zoom Controls -->
        <div class="flex items-center gap-3">
          <span class="text-[12px] font-semibold text-[var(--m-muted)] shrink-0">Zoom</span>
          <input
            type="range"
            min="1"
            max="4"
            step="0.02"
            [ngModel]="scale()"
            (ngModelChange)="onScaleSliderChange($event)"
            aria-label="Zoom level"
            class="flex-1 accent-[var(--m-cobalt)] cursor-pointer"
          />
          <span class="text-[12px] font-semibold text-[var(--m-ink)] tabular-nums w-[38px] text-right">
            {{ scale() | number: '1.1-1' }}x
          </span>
          <button
            type="button"
            (click)="resetTransform()"
            class="h-[28px] px-2.5 rounded-[5px] bg-[var(--m-control)] hover:bg-[var(--m-sheet)] border border-[var(--m-border)] text-[11px] font-semibold text-[var(--m-ink)] transition-colors cursor-pointer"
          >
            Reset
          </button>
        </div>

        <!-- Actions -->
        <div class="flex items-center justify-end gap-2.5 pt-2 border-t border-[var(--m-border)]">
          <button
            type="button"
            (click)="onCancel()"
            class="h-[38px] px-4 rounded-[6px] bg-[var(--m-card)] hover:bg-[var(--m-control)] border border-[var(--m-border)] text-[var(--m-ink)] text-[13px] font-medium transition-colors cursor-pointer"
          >
            Cancel
          </button>
          <button
            type="button"
            [disabled]="!imageLoaded() || processing()"
            (click)="confirmCrop()"
            class="h-[38px] px-4 rounded-[6px] bg-[var(--m-cobalt)] hover:bg-[var(--m-cobalt-hover)] disabled:opacity-50 disabled:cursor-not-allowed text-white text-[13px] font-semibold transition-colors cursor-pointer"
          >
            {{ processing() ? 'Processing…' : 'Save Photo' }}
          </button>
        </div>
      </div>
    </div>
  `,
})
export class AvatarCropModalComponent implements OnChanges, OnDestroy {
  @Input({ required: true }) imageFile!: File;
  @Output() cropped = new EventEmitter<File>();
  @Output() cancelled = new EventEmitter<void>();

  private readonly cropDiameter = 260;
  private readonly outputDimension = 512;

  imageUrl = signal<string | null>(null);
  imageLoaded = signal(false);
  processing = signal(false);
  dragging = signal(false);

  baseWidth = signal(this.cropDiameter);
  baseHeight = signal(this.cropDiameter);
  scale = signal(1);
  offsetX = signal(0);
  offsetY = signal(0);

  private imgElement: HTMLImageElement | null = null;
  private dragStartX = 0;
  private dragStartY = 0;
  private dragOriginOffsetX = 0;
  private dragOriginOffsetY = 0;

  ngOnChanges(changes: SimpleChanges): void {
    if (changes['imageFile'] && this.imageFile) {
      this.revokeCurrentUrl();
      this.resetTransform();
      this.imageLoaded.set(false);
      this.imageUrl.set(URL.createObjectURL(this.imageFile));
    }
  }

  ngOnDestroy(): void {
    this.revokeCurrentUrl();
  }

  private revokeCurrentUrl(): void {
    const url = this.imageUrl();
    if (url) {
      URL.revokeObjectURL(url);
      this.imageUrl.set(null);
    }
  }

  onImageLoad(event: Event): void {
    const img = event.target as HTMLImageElement;
    this.imgElement = img;
    const w = img.naturalWidth || this.cropDiameter;
    const h = img.naturalHeight || this.cropDiameter;
    const aspect = w / h;

    if (aspect >= 1) {
      this.baseHeight.set(this.cropDiameter);
      this.baseWidth.set(this.cropDiameter * aspect);
    } else {
      this.baseWidth.set(this.cropDiameter);
      this.baseHeight.set(this.cropDiameter / aspect);
    }
    this.resetTransform();
    this.imageLoaded.set(true);
  }

  resetTransform(): void {
    this.scale.set(1);
    this.offsetX.set(0);
    this.offsetY.set(0);
  }

  onPointerDown(event: PointerEvent): void {
    if (!this.imageLoaded()) return;
    (event.currentTarget as HTMLElement).setPointerCapture(event.pointerId);
    this.dragging.set(true);
    this.dragStartX = event.clientX;
    this.dragStartY = event.clientY;
    this.dragOriginOffsetX = this.offsetX();
    this.dragOriginOffsetY = this.offsetY();
  }

  onPointerMove(event: PointerEvent): void {
    if (!this.dragging()) return;
    const dx = event.clientX - this.dragStartX;
    const dy = event.clientY - this.dragStartY;
    const clamped = this.clampOffset(
      this.dragOriginOffsetX + dx,
      this.dragOriginOffsetY + dy,
      this.scale()
    );
    this.offsetX.set(clamped.x);
    this.offsetY.set(clamped.y);
  }

  onPointerUp(event: PointerEvent): void {
    if (!this.dragging()) return;
    try {
      (event.currentTarget as HTMLElement).releasePointerCapture(event.pointerId);
    } catch {
      // Ignore if pointer already released
    }
    this.dragging.set(false);
  }

  onWheel(event: WheelEvent): void {
    if (!this.imageLoaded()) return;
    event.preventDefault();
    const delta = -event.deltaY * 0.0025;
    this.applyScale(this.scale() + delta);
  }

  onScaleSliderChange(value: number): void {
    this.applyScale(Number(value));
  }

  private applyScale(next: number): void {
    const clampedScale = Math.min(4, Math.max(1, next));
    this.scale.set(clampedScale);
    const clamped = this.clampOffset(this.offsetX(), this.offsetY(), clampedScale);
    this.offsetX.set(clamped.x);
    this.offsetY.set(clamped.y);
  }

  private clampOffset(x: number, y: number, s: number): { x: number; y: number } {
    const currentW = this.baseWidth() * s;
    const currentH = this.baseHeight() * s;
    const maxX = Math.max(0, (currentW - this.cropDiameter) / 2);
    const maxY = Math.max(0, (currentH - this.cropDiameter) / 2);
    return {
      x: Math.min(maxX, Math.max(-maxX, x)),
      y: Math.min(maxY, Math.max(-maxY, y)),
    };
  }

  confirmCrop(): void {
    if (!this.imgElement || this.processing()) return;
    this.processing.set(true);

    const canvas = document.createElement('canvas');
    canvas.width = this.outputDimension;
    canvas.height = this.outputDimension;
    const ctx = canvas.getContext('2d');
    if (!ctx) {
      this.processing.set(false);
      return;
    }

    const factor = this.outputDimension / this.cropDiameter;
    const drawW = this.baseWidth() * this.scale() * factor;
    const drawH = this.baseHeight() * this.scale() * factor;
    const drawX = (this.outputDimension - drawW) / 2 + this.offsetX() * factor;
    const drawY = (this.outputDimension - drawH) / 2 + this.offsetY() * factor;

    ctx.drawImage(this.imgElement, drawX, drawY, drawW, drawH);

    canvas.toBlob(
      (blob) => {
        this.processing.set(false);
        if (!blob) return;
        const croppedFile = new File([blob], 'avatar.jpg', { type: 'image/jpeg' });
        this.cropped.emit(croppedFile);
      },
      'image/jpeg',
      0.85
    );
  }

  onCancel(): void {
    this.cancelled.emit();
  }
}
