import { Component, Input, Output, EventEmitter, signal, HostListener } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Country } from '../../models/country.model';
import { COUNTRIES, toggleDropdown, selectCountry } from '../../utils/form.utils';
import { Subject } from 'rxjs';

@Component({
  selector: 'app-country-selector',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="relative w-20 shrink-0 h-full">
      <button
        type="button"
        [disabled]="disabled"
        [attr.aria-expanded]="showDropdown()"
        aria-haspopup="listbox"
        [attr.aria-label]="'Country dialing code ' + selectedCountry.code"
        (click)="!disabled && onToggleDropdown($event)"
        class="w-full h-full min-h-[42px] flex items-center justify-between gap-1 px-2.5 py-2.5 rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] text-[var(--m-ink)] transition-colors text-xs sm:text-sm"
        [ngClass]="disabled ? 'opacity-70 cursor-not-allowed' : 'hover:border-[var(--m-border-cobalt)]'"
      >
        <span class="flex items-center gap-1">
          <span>{{ selectedCountry.flag }}</span>
          <span class="font-medium">{{ selectedCountry.code }}</span>
        </span>
        @if (!disabled) {
          <svg
            [ngClass]="showDropdown() ? 'rotate-180' : ''"
            class="w-3 h-3 text-[var(--m-muted)] transition-transform"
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
        }
      </button>

      <!-- Dropdown -->
      @if (showDropdown()) {
        <div
          class="absolute top-full left-0 mt-1.5 w-64 bg-[var(--m-card)] border border-[var(--m-border)] rounded-[8px] shadow-[var(--shadow-elevated)] z-[100] overflow-hidden motion-safe:animate-fade-in"
        >
          <div class="p-2 border-b border-[var(--m-border)]">
            <label for="country-search-input" class="sr-only">Search country or dialing code</label>
            <input
              id="country-search-input"
              [(ngModel)]="searchQuery"
              name="search"
              type="text"
              placeholder="Search country..."
              (click)="$event.stopPropagation()"
              class="w-full px-3 py-2 rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] text-xs text-[var(--m-ink)] focus:outline-none focus:border-[var(--m-border-cobalt)] focus:ring-2 focus:ring-[var(--m-halo)]"
            />
          </div>
          <div class="max-h-60 overflow-y-auto custom-scrollbar p-1">
            @for (c of filteredCountries(); track c) {
              <button
                type="button"
                (click)="onSelectCountry(c, $event)"
                class="w-full flex items-center gap-3 px-3 py-2 rounded-[6px] text-sm text-left hover:bg-[var(--m-control)] transition-colors group"
              >
                <span class="text-base">{{ c.flag }}</span>
                <span class="flex-grow text-[var(--m-ink)]">{{ c.name }}</span>
                <span class="text-xs font-semibold text-[var(--m-muted)] group-hover:text-[var(--m-cobalt-text)]">{{
                  c.code
                }}</span>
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
    `,
  ],
})
export class CountrySelectorComponent {
  @Input() selectedCountry!: Country;
  @Input() disabled: boolean = true;
  @Output() selectedCountryChange = new EventEmitter<Country>();

  @Input() phoneSubject?: Subject<string>;
  @Input() phoneNumber: string = '';

  showDropdown = signal(false);
  searchQuery = '';
  countries = COUNTRIES;

  @HostListener('document:click')
  closeDropdown() {
    this.showDropdown.set(false);
  }

  onToggleDropdown(event: Event) {
    toggleDropdown(event, this.showDropdown);
  }

  onSelectCountry(country: Country, event: Event) {
    if (this.phoneSubject) {
      selectCountry(
        country,
        event,
        signal(this.selectedCountry) as any,
        this.showDropdown,
        this.phoneSubject,
        this.phoneNumber,
      );
    } else {
      event.stopPropagation();
      this.showDropdown.set(false);
    }
    this.selectedCountry = country;
    this.selectedCountryChange.emit(country);
    this.searchQuery = '';
  }

  filteredCountries() {
    if (!this.searchQuery) return this.countries;
    const s = this.searchQuery.toLowerCase();
    return this.countries.filter((c) => c.name.toLowerCase().includes(s) || c.code.includes(s));
  }
}
