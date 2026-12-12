import { Component, EventEmitter, Input, Output } from '@angular/core';
import { FormsModule } from '@angular/forms';

@Component({
  selector: 'app-tts-input',
  standalone: true,
  imports: [FormsModule],
  template: `
    <div class="flex flex-col gap-4 w-full h-full">
      <div class="flex flex-col gap-1.5">
        <h1 class="font-display text-[26px] sm:text-[28px] font-bold tracking-[-0.6px] text-[var(--m-ink)] leading-tight">
          Text to Speech Workbench
        </h1>
        <p class="text-[14px]/[22px] text-[var(--m-muted)] max-w-[680px]">
          Write or paste narration script below. Natural pauses, punctuation, and regional phrasing adapt automatically to your active voice.
        </p>
      </div>

      <div class="flex-1 flex flex-col min-h-[260px] pt-2">
        <label for="tts-script-input" class="sr-only">Script to convert to speech</label>
        <textarea
          id="tts-script-input"
          name="ttsScriptInput"
          [ngModel]="text"
          (ngModelChange)="onTextChange($event)"
          [maxlength]="maxChars > 0 ? maxChars + 500 : null"
          placeholder="Start typing or paste your script here... Use commas for natural breaths and periods for clear sentence boundaries."
          class="w-full flex-1 min-h-[260px] max-w-[780px] bg-transparent border-0 p-1 -m-1 rounded-[4px] text-[16px]/[27px] text-[var(--m-ink)] placeholder:text-[var(--m-muted)] focus:outline-none focus-visible:ring-2 focus-visible:ring-[var(--m-halo)] resize-none font-sans"
        ></textarea>
      </div>

      @if (text.length > maxChars) {
        <div class="px-3.5 py-2 rounded-[6px] bg-[var(--m-tint-danger)] border border-[var(--m-border-danger)] text-[12px] text-[var(--m-danger-text)] max-w-[780px]">
          Script exceeds your {{ maxChars }} character request limit. Trim {{ text.length - maxChars }} characters or switch to Document to Audiobook.
        </div>
      }
    </div>
  `,
  styles: [
    `
      :host {
        display: flex;
        flex-direction: column;
        flex: 1 1 0%;
        min-height: 0;
      }
    `,
  ],
})
export class TtsInputComponent {
  @Input() text = '';
  @Input() maxChars = 3000;
  @Input() usage: any = null;
  @Output() textChange = new EventEmitter<string>();

  onTextChange(val: string): void {
    this.text = val;
    this.textChange.emit(val);
  }
}
