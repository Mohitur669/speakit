import {
  Component,
  Input,
  Output,
  EventEmitter,
  signal,
  HostListener,
  ElementRef,
  inject,
} from '@angular/core';

export interface DropdownOption {
  value: string;
  label: string;
}

@Component({
  selector: 'app-custom-dropdown',
  standalone: true,
  imports: [],
  template: `
    <div class="relative w-full" #dropdownRef>
      <button
        type="button"
        (click)="toggle()"
        [disabled]="disabled"
        [attr.aria-expanded]="isOpen()"
        aria-haspopup="listbox"
        class="w-full min-h-[42px] flex items-center justify-between px-3.5 py-2.5 rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] text-[var(--m-ink)] focus:outline-none focus:border-[var(--m-border-cobalt)] focus:ring-2 focus:ring-[var(--m-halo)] transition-colors disabled:opacity-60 disabled:cursor-not-allowed min-w-0"
        [class.border-[var(--m-border-cobalt)]]="isOpen()"
      >
        <span class="text-sm font-medium truncate flex-1 text-left pr-2 select-none">{{ selectedOption?.label || placeholder }}</span>
        <svg
          class="w-4 h-4 text-[var(--m-muted)] transition-transform duration-150 shrink-0"
          [class.rotate-180]="isOpen()"
          fill="none"
          stroke="currentColor"
          viewBox="0 0 24 24"
        >
          <path
            stroke-linecap="round"
            stroke-linejoin="round"
            stroke-width="2"
            d="M19 9l-7 7-7-7"
          ></path>
        </svg>
      </button>

      @if (isOpen()) {
        <div
          role="listbox"
          class="absolute z-50 w-full bg-[var(--m-card)] border border-[var(--m-border)] rounded-[8px] shadow-[var(--shadow-elevated)] overflow-hidden motion-safe:animate-fade-in"
          [class.left-0]="align === 'left'"
          [class.right-0]="align === 'right'"
          [class.bottom-full]="openUpward()"
          [class.mb-1.5]="openUpward()"
          [class.top-full]="!openUpward()"
          [class.mt-1.5]="!openUpward()"
        >
          <div class="max-h-60 overflow-y-auto custom-scrollbar p-1">
            @for (option of options; track option) {
              <button
                type="button"
                role="option"
                [attr.aria-selected]="option.value === value"
                (click)="select(option)"
                class="w-full flex items-center gap-3 px-3 py-2.5 min-h-[40px] rounded-[6px] text-sm text-left transition-colors whitespace-nowrap truncate"
                [class]="
                  option.value === value
                    ? 'bg-[var(--m-tint-cobalt)] text-[var(--m-cobalt-text)] font-semibold'
                    : 'text-[var(--m-ink)] hover:bg-[var(--m-control)] font-medium'
                "
              >
                <span class="truncate">{{ option.label }}</span>
              </button>
            }
          </div>
        </div>
      }
    </div>
  `,
  styles: [
    `
      :host {
        display: block;
      }
      .animate-fade-in {
        animation: fadeIn 0.15s ease-out;
      }
      @media (prefers-reduced-motion: reduce) {
        .animate-fade-in {
          animation: none;
        }
      }
      @keyframes fadeIn {
        from {
          opacity: 0;
          transform: translateY(-4px);
        }
        to {
          opacity: 1;
          transform: translateY(0);
        }
      }
    `,
  ],
})
export class CustomDropdownComponent {
  private elementRef = inject(ElementRef);

  @Input() options: DropdownOption[] = [];
  @Input() value: string = '';
  @Input() placeholder: string = 'Select an option';
  @Input() disabled: boolean = false;
  @Input() align: 'left' | 'right' = 'left';

  @Input() direction: 'up' | 'down' | 'auto' = 'auto';

  @Output() valueChange = new EventEmitter<string>();

  isOpen = signal(false);
  openUpward = signal(false);

  get selectedOption() {
    return this.options.find((o) => o.value === this.value);
  }

  toggle() {
    if (this.disabled) return;
    
    const opening = !this.isOpen();
    if (opening) {
      this.checkDirection();
    }
    
    this.isOpen.set(opening);
  }

  private checkDirection() {
    if (this.direction === 'up') {
      this.openUpward.set(true);
      return;
    }
    if (this.direction === 'down') {
      this.openUpward.set(false);
      return;
    }

    try {
      const rect = this.elementRef.nativeElement.getBoundingClientRect();
      const viewportHeight = window.innerHeight;
      const spaceBelow = viewportHeight - rect.bottom;
      
      // Estimated height of the dropdown dropdown element (max-h-60 is 240px + border/padding)
      const dropdownHeight = 260;
      
      if (spaceBelow < dropdownHeight && rect.top > spaceBelow) {
        this.openUpward.set(true);
      } else {
        this.openUpward.set(false);
      }
    } catch (e) {
      this.openUpward.set(false);
    }
  }

  select(option: DropdownOption) {
    this.value = option.value;
    this.valueChange.emit(option.value);
    this.isOpen.set(false);
  }

  @HostListener('document:click', ['$event'])
  onDocumentClick(event: MouseEvent) {
    if (!this.elementRef.nativeElement.contains(event.target)) {
      this.isOpen.set(false);
    }
  }
}
