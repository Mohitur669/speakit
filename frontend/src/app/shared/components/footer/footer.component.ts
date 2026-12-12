import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { FeatureFlagService } from '../../../core/services/feature-flag.service';

@Component({
  selector: 'app-footer',
  standalone: true,
  imports: [CommonModule, RouterLink],
  template: `
    <footer class="bg-[var(--m-bg)] border-t border-[var(--m-border)] pt-[56px] pb-[36px] transition-colors">
      <div class="max-w-[1440px] mx-auto px-4 sm:px-8 lg:px-[72px]">
        <div class="flex flex-col md:flex-row gap-10 md:gap-12 mb-10">
          <div class="md:w-[340px] shrink-0 flex flex-col gap-4">
            <a routerLink="/" class="inline-flex items-center gap-[10px] w-fit">
              <div class="w-8 h-8 rounded-[6px] bg-[var(--m-logo-bg)] border border-[var(--m-logo-border)] flex items-center justify-center gap-[2px] shrink-0" aria-hidden="true">
                <span class="w-[2px] h-2 bg-white rounded-[1px]"></span>
                <span class="w-[2px] h-4 bg-[#60A5FA] rounded-[1px]"></span>
                <span class="w-[2px] h-3 bg-white rounded-[1px]"></span>
                <span class="w-[2px] h-[18px] bg-white rounded-[1px]"></span>
                <span class="w-[2px] h-[9px] bg-white rounded-[1px]"></span>
              </div>
              <span class="font-display text-[18px] font-bold text-[var(--m-ink)] tracking-[-0.36px]">SpeakIT</span>
            </a>
            <p class="text-[14px] leading-[22px] text-[var(--m-muted)] max-w-[280px]">
              AI speech synthesis, live transcription, and long-form audiobook tools built for Indian and global languages.
            </p>
            <div class="flex items-center gap-4 pt-1">
              <a href="https://x.com/Mohitur02" target="_blank" rel="noopener noreferrer" class="text-[var(--m-muted)] hover:text-[var(--m-cobalt-text)] transition-colors" aria-label="Twitter">
                <svg class="w-4 h-4" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" viewBox="0 0 24 24"><path d="M22 4s-.7 2.1-2 3.4c1.6 10-9.4 17.3-18 11.6 2.2.1 4.4-.6 6-2C3 15.5.5 9.6 3 5c2.2 2.6 5.6 4.1 9 4-.9-4.2 4-6.6 7-3.8 1.1 0 3-1.2 3-1.2z"/></svg>
              </a>
              <a href="https://github.com/Mohitur669" target="_blank" rel="noopener noreferrer" class="text-[var(--m-muted)] hover:text-[var(--m-cobalt-text)] transition-colors" aria-label="GitHub">
                <svg class="w-4 h-4" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" viewBox="0 0 24 24"><path d="M15 22v-4a4.8 4.8 0 0 0-1-3.5c3 0 6-2 6-5.5.08-1.25-.27-2.48-1-3.5.28-1.15.28-2.35 0-3.5 0 0-1 0-3 1.5-2.64-.5-5.36-.5-8 0C6 2 5 2 5 2c-.3 1.15-.3 2.35 0 3.5A5.403 5.403 0 0 0 4 9c0 3.5 3 5.5 6 5.5-.39.49-.68 1.05-.85 1.65-.17.6-.22 1.23-.15 1.85v4"/><path d="M9 18c-4.51 2-5-2-7-2"/></svg>
              </a>
              <a href="https://www.linkedin.com/in/mohiturrahaman" target="_blank" rel="noopener noreferrer" class="text-[var(--m-muted)] hover:text-[var(--m-cobalt-text)] transition-colors" aria-label="LinkedIn">
                <svg class="w-4 h-4" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" viewBox="0 0 24 24"><path d="M16 8a6 6 0 0 1 6 6v7h-4v-7a2 2 0 0 0-2-2 2 2 0 0 0-2 2v7h-4v-7a6 6 0 0 1 6-6z"/><rect width="4" height="12" x="2" y="9"/><circle cx="4" cy="4" r="2"/></svg>
              </a>
            </div>
          </div>
          <div class="grid grid-cols-3 gap-8 md:gap-12 flex-1">
            <div class="flex flex-col gap-3.5">
              <h4 class="text-[14px] font-semibold text-[var(--m-ink)]">Product</h4>
              <a routerLink="/" fragment="features" class="text-[14px] text-[var(--m-muted)] hover:text-[var(--m-ink)] transition-colors">Features</a>
              <a routerLink="/" fragment="pricing" class="text-[14px] text-[var(--m-muted)] hover:text-[var(--m-ink)] transition-colors">Pricing</a>
              <a routerLink="/login" class="text-[14px] text-[var(--m-muted)] hover:text-[var(--m-ink)] transition-colors">Studio Demo</a>
            </div>
            <div class="flex flex-col gap-3.5">
              <h4 class="text-[14px] font-semibold text-[var(--m-ink)]">Company</h4>
              <a routerLink="/about" class="text-[14px] text-[var(--m-muted)] hover:text-[var(--m-ink)] transition-colors">About Us</a>
              <a routerLink="/blog" class="text-[14px] text-[var(--m-muted)] hover:text-[var(--m-ink)] transition-colors">Blogs</a>
              <a routerLink="/contact" class="text-[14px] text-[var(--m-muted)] hover:text-[var(--m-ink)] transition-colors">Contact Us</a>
            </div>
            <div class="flex flex-col gap-3.5">
              <h4 class="text-[14px] font-semibold text-[var(--m-ink)]">Legal</h4>
              <a routerLink="/privacy" class="text-[14px] text-[var(--m-muted)] hover:text-[var(--m-ink)] transition-colors">Privacy Policy</a>
              <a routerLink="/terms" class="text-[14px] text-[var(--m-muted)] hover:text-[var(--m-ink)] transition-colors">Terms of Service</a>
            </div>
          </div>
        </div>
        <div class="pt-6 border-t border-[var(--m-border)] flex flex-col sm:flex-row items-center justify-between gap-4">
          <p class="text-[12px] text-[var(--m-muted)]">&copy; {{ currentYear }} SpeakIT. All rights reserved. Built for professional voice generation.</p>
          <span class="text-[12px] text-[var(--m-ink)] flex items-center gap-1.5 font-medium">
            @if (systemStatus() === 'Operational') {
              <svg class="w-3.5 h-3.5 text-[var(--m-emerald-text)] shrink-0" aria-hidden="true" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5" d="M5 13l4 4L19 7"/></svg>
            } @else if (systemStatus() === 'Maintenance') {
              <svg class="w-3.5 h-3.5 text-amber-600 dark:text-amber-400 shrink-0" aria-hidden="true" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 9v2m0 4h.01M21 12a9 9 0 11-18 0 9 9 0 0118 0z"/></svg>
            } @else {
              <svg class="w-3.5 h-3.5 text-[var(--m-danger-text)] shrink-0" aria-hidden="true" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M6 18L18 6M6 6l12 12"/></svg>
            }
            System Status: {{ systemStatus() }}
          </span>
        </div>
      </div>
    </footer>
  `
})
export class FooterComponent implements OnInit {
  private featureFlags = inject(FeatureFlagService);

  currentYear = new Date().getFullYear();
  systemStatus = signal('Operational');

  async ngOnInit() {
    const status = await this.featureFlags.getLive('SYSTEM_STATUS', 'Operational');
    this.systemStatus.set(status);
  }
}
