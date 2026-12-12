import { Component, OnInit, signal, computed, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { TtsService, TtsHistoryDto } from '../../../core/services/tts.service';
import { ToastService } from '../../../core/services/toast.service';
import { NavbarComponent } from '../../../shared/components/navbar/navbar.component';
import { ConfirmModalComponent } from '../../../shared/components/confirm-modal/confirm-modal.component';
import {
  getVoiceTypeLabel,
  getVoiceTypeClass,
  getVoiceLabelFromType,
  getVoiceClassFromType,
  loadPagedHistory,
} from '../../../shared';

@Component({
  selector: 'app-chat-history',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, NavbarComponent, ConfirmModalComponent],
  template: `
    <div class="min-h-screen bg-[var(--m-sheet)] text-[var(--m-ink)] flex flex-col font-sans antialiased">
      <app-navbar mode="studio"></app-navbar>

      <div
        class="max-w-[1440px] w-full mx-auto px-4 sm:px-8 lg:px-[72px] py-8 md:py-9 flex flex-col gap-6"
      >
        <!-- Page Header -->
        <div class="flex flex-col gap-1.5">
          <h1 class="font-display text-[28px] sm:text-[32px] font-bold tracking-[-0.8px] text-[var(--m-ink)]">Account and Activity</h1>
          <p class="text-[15px] text-[var(--m-muted)]">
            Review generated broadcasts, manage live transcripts, and manage saved activity.
          </p>
        </div>

        <!-- 4-Tab Account Subnav -->
        <nav aria-label="Account Navigation" class="flex overflow-x-auto border-b border-[var(--m-border)] gap-7">
          <a
            routerLink="/settings/history"
            class="pb-3 min-h-[42px] inline-flex items-center text-[14px] font-semibold border-b-2 border-[var(--m-cobalt)] text-[var(--m-ink)] -mb-px whitespace-nowrap"
          >
            Activity History
          </a>
          <a
            routerLink="/settings/plan"
            class="pb-3 min-h-[42px] inline-flex items-center text-[14px] font-medium text-[var(--m-muted)] hover:text-[var(--m-ink)] border-b-2 border-transparent -mb-px whitespace-nowrap transition-colors"
          >
            Billing and Plans
          </a>
          <a
            routerLink="/settings/payments"
            class="pb-3 min-h-[42px] inline-flex items-center text-[14px] font-medium text-[var(--m-muted)] hover:text-[var(--m-ink)] border-b-2 border-transparent -mb-px whitespace-nowrap transition-colors"
          >
            Payment History
          </a>
          <a
            routerLink="/settings/profile"
            class="pb-3 min-h-[42px] inline-flex items-center text-[14px] font-medium text-[var(--m-muted)] hover:text-[var(--m-ink)] border-b-2 border-transparent -mb-px whitespace-nowrap transition-colors"
          >
            Profile Settings
          </a>
        </nav>

        <!-- Filter Tabs & Top Action Strip -->
        <div class="flex flex-wrap items-center justify-between gap-4">
          <div class="flex flex-wrap items-center gap-2">
            <button
              type="button"
              (click)="setFilter('ALL')"
              [attr.aria-pressed]="filterType() === 'ALL'"
              [ngClass]="filterType() === 'ALL' ? 'bg-[var(--m-cobalt)] text-white border-[var(--m-cobalt)]' : 'bg-[var(--m-card)] text-[var(--m-muted)] border-[var(--m-border)] hover:text-[var(--m-ink)] hover:bg-[var(--m-control)]'"
              class="min-h-[38px] px-3.5 py-1.5 rounded-[6px] border text-xs font-semibold transition-colors cursor-pointer"
            >
              All Activity
            </button>
            <button
              type="button"
              (click)="setFilter('TTS')"
              [attr.aria-pressed]="filterType() === 'TTS'"
              [ngClass]="filterType() === 'TTS' ? 'bg-[var(--m-cobalt)] text-white border-[var(--m-cobalt)]' : 'bg-[var(--m-card)] text-[var(--m-muted)] border-[var(--m-border)] hover:text-[var(--m-ink)] hover:bg-[var(--m-control)]'"
              class="min-h-[38px] px-3.5 py-1.5 rounded-[6px] border text-xs font-semibold transition-colors flex items-center gap-1.5 cursor-pointer"
            >
              <svg class="w-3.5 h-3.5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M19 11a7 7 0 01-7 7m0 0a7 7 0 01-7-7m7 7v4m0 0H8m4 0h4m-4-8a3 3 0 100-6 3 3 0 000 6z" />
              </svg>
              Text-to-Speech
            </button>
            <button
              type="button"
              (click)="setFilter('STT')"
              [attr.aria-pressed]="filterType() === 'STT'"
              [ngClass]="filterType() === 'STT' ? 'bg-[var(--m-cobalt)] text-white border-[var(--m-cobalt)]' : 'bg-[var(--m-card)] text-[var(--m-muted)] border-[var(--m-border)] hover:text-[var(--m-ink)] hover:bg-[var(--m-control)]'"
              class="min-h-[38px] px-3.5 py-1.5 rounded-[6px] border text-xs font-semibold transition-colors flex items-center gap-1.5 cursor-pointer"
            >
              <svg class="w-3.5 h-3.5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M19 11a7 7 0 01-7 7m0 0a7 7 0 01-7-7m7 7v4m0 0H8m4 0h4m-4-8a3 3 0 100-6 3 3 0 000 6z" />
              </svg>
              Speech-to-Text
            </button>
          </div>

          @if (history().length > 0) {
            <div class="flex items-center gap-2.5">
              <button
                type="button"
                (click)="toggleSelectAll()"
                class="min-h-[38px] px-3.5 rounded-[6px] bg-[var(--m-card)] hover:bg-[var(--m-control)] border border-[var(--m-border)] text-[var(--m-ink)] text-xs font-semibold transition-colors cursor-pointer"
              >
                {{ isAllSelected() ? 'Deselect All' : 'Select All' }}
              </button>
              @if (selectedIds().size > 0) {
                <button
                  type="button"
                  (click)="deleteSelected()"
                  class="min-h-[38px] px-3.5 rounded-[6px] bg-[var(--m-danger-text)] hover:opacity-90 text-white text-xs font-semibold transition-opacity cursor-pointer"
                >
                  Delete ({{ selectedIds().size }})
                </button>
              }
              <button
                type="button"
                (click)="clearAll()"
                class="min-h-[38px] px-3.5 rounded-[6px] bg-[var(--m-card)] border border-[var(--m-border)] text-[var(--m-danger-text)] hover:bg-[var(--m-tint-danger)] text-xs font-semibold transition-colors cursor-pointer"
              >
                Clear All
              </button>
            </div>
          }
        </div>

        <!-- History Table -->
        <div
          class="bg-[var(--m-card)] rounded-[8px] border border-[var(--m-border)] overflow-hidden motion-safe:animate-slide-up"
        >
          <div class="overflow-x-auto max-h-150 custom-scrollbar">
            <table class="w-full text-left border-separate border-spacing-0">
              <thead class="sticky top-0 z-10">
                <tr
                  class="bg-[var(--m-table-head)]"
                >
                  <th
                    class="px-4 py-3.5 w-12 border-b border-r border-[var(--m-border)] text-center font-display text-xs font-semibold text-[var(--m-muted)]"
                  >
                    Sel
                  </th>
                  <th
                    class="px-4 py-3.5 font-display text-xs font-semibold text-[var(--m-muted)] border-b border-r border-[var(--m-border)] whitespace-nowrap"
                  >
                    Voice
                  </th>
                  <th
                    class="px-4 py-3.5 font-display text-xs font-semibold text-[var(--m-muted)] border-b border-r border-[var(--m-border)] whitespace-nowrap"
                  >
                    Text Snippet
                  </th>
                  <th
                    class="px-4 py-3.5 font-display text-xs font-semibold text-[var(--m-muted)] border-b border-r border-[var(--m-border)] text-right whitespace-nowrap"
                  >
                    Chars
                  </th>
                  <th
                    class="px-4 py-3.5 font-display text-xs font-semibold text-[var(--m-muted)] border-b border-[var(--m-border)] whitespace-nowrap"
                  >
                    Date &amp; Time
                  </th>
                </tr>
              </thead>
              <tbody>
                @if (!loading()) {
                  @for (item of history(); track item) {
                    <tr
                      class="hover:bg-[var(--m-control)] transition-colors group"
                    >
                      <td
                        class="px-4 py-3.5 border-b border-r border-[var(--m-border)] align-top text-center"
                      >
                        <input
                          type="checkbox"
                          [checked]="selectedIds().has(item.id)"
                          (change)="toggleSelect(item.id)"
                          aria-label="Select history item"
                          class="w-4 h-4 rounded border-[var(--m-border)] accent-[var(--m-cobalt)]"
                        />
                      </td>
                      <td
                        class="px-4 py-3.5 border-b border-r border-[var(--m-border)] whitespace-nowrap align-top"
                      >
                        <div class="flex items-center gap-2">
                          <span
                            class="px-1.5 py-0.5 rounded-[4px] text-[10px] font-semibold"
                            [ngClass]="getVoiceClass(item)"
                          >
                            {{ getVoiceLabel(item) }}
                          </span>
                          <span
                            class="text-xs sm:text-sm text-[var(--m-ink)] font-medium"
                            >{{ item.voiceName || item.voiceId }}</span
                          >
                        </div>
                      </td>
                      <td
                        class="px-4 py-3.5 border-b border-r border-[var(--m-border)] min-w-37.5 max-w-xs align-top"
                      >
                        <div class="flex items-start justify-between gap-2 group/text">
                          <div class="flex-1 min-w-0">
                            <p
                              class="text-xs sm:text-sm text-[var(--m-muted)] md:line-clamp-2 md:whitespace-normal leading-relaxed"
                              [title]="item.fullText || item.textSnippet"
                            >
                              <span class="md:hidden"
                                >"{{ formatMobileSnippet(item.textSnippet) }}"</span
                              >
                              <span class="hidden md:inline"
                                >"{{
                                  item.textSnippet.length > 60
                                    ? (item.textSnippet | slice: 0 : 60) + '...'
                                    : item.textSnippet
                                }}"</span
                              >
                            </p>
                            @if (item.transliteration) {
                              <div class="mt-1 flex items-center gap-1.5 text-[11px] text-[var(--m-muted)]">
                                <span class="text-[11px] font-semibold px-1.5 py-0.5 rounded-[4px] bg-[var(--m-control)] border border-[var(--m-border)] text-[var(--m-ink)]">Translit</span>
                                <span class="truncate">"{{ item.transliteration.length > 45 ? (item.transliteration | slice: 0 : 45) + '...' : item.transliteration }}"</span>
                              </div>
                            }
                          </div>
                          <button
                            type="button"
                            aria-label="Copy snippet to clipboard"
                            (click)="copyToClipboard(item.fullText || item.textSnippet)"
                            class="min-w-[34px] min-h-[34px] flex items-center justify-center p-1.5 rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] text-[var(--m-muted)] hover:text-[var(--m-cobalt-text)] opacity-0 group-hover/text:opacity-100 focus:opacity-100 transition-opacity shrink-0 cursor-pointer"
                            title="Copy to Clipboard"
                          >
                            <svg
                              class="w-3.5 h-3.5"
                              fill="none"
                              stroke="currentColor"
                              viewBox="0 0 24 24"
                            >
                              <path
                                stroke-linecap="round"
                                stroke-linejoin="round"
                                stroke-width="2"
                                d="M8 5H6a2 2 0 00-2 2v12a2 2 0 002 2h10a2 2 0 002-2v-1M8 5a2 2 0 002 2h2a2 2 0 002-2M8 5a2 2 0 012-2h2a2 2 0 012 2m0 0h2a2 2 0 012 2v3m2 4H10m0 0l3-3m-3 3l3 3"
                              ></path>
                            </svg>
                          </button>
                        </div>
                      </td>
                      <td
                        class="px-4 py-3.5 border-b border-r border-[var(--m-border)] text-right whitespace-nowrap align-top"
                      >
                        <span class="text-xs sm:text-sm font-mono tabular-nums text-[var(--m-ink)] font-medium">{{
                          item.characterCount | number
                        }}</span>
                      </td>
                      <td
                        class="px-4 py-3.5 border-b border-[var(--m-border)] whitespace-nowrap align-top"
                      >
                        <div class="flex items-baseline gap-2">
                          <span
                            class="text-xs sm:text-sm font-medium text-[var(--m-ink)]"
                            >{{ item.createdAt | date: 'mediumDate' }}</span
                          >
                          <span class="text-[10px] sm:text-xs text-[var(--m-muted)] font-mono">{{
                            item.createdAt | date: 'shortTime'
                          }}</span>
                        </div>
                      </td>
                    </tr>
                  }
                  <!-- Empty State -->
                  @if (history().length === 0) {
                    <tr>
                      <td colspan="5" class="p-16 text-center">
                        <div class="flex flex-col items-center gap-4">
                          <div
                            class="w-14 h-14 rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] flex items-center justify-center text-[var(--m-muted)]"
                          >
                            <svg
                              class="w-6 h-6"
                              fill="none"
                              stroke="currentColor"
                              viewBox="0 0 24 24"
                            >
                              <path
                                stroke-linecap="round"
                                stroke-linejoin="round"
                                stroke-width="2"
                                d="M12 8v4l3 3m6-3a9 9 0 11-18 0 9 9 0 0118 0z"
                              ></path>
                            </svg>
                          </div>
                          <div>
                            <h3 class="font-display text-base font-bold text-[var(--m-ink)]">
                              No {{ filterType() === 'ALL' ? 'activity' : (filterType() === 'TTS' ? 'TTS' : 'STT') }} history yet
                            </h3>
                            <p class="text-sm text-[var(--m-muted)] mt-1">
                              {{ filterType() === 'STT' ? 'Transcriptions will appear here once you record or upload audio in STT Studio.' : 'Generations will appear here once you start using the studio.' }}
                            </p>
                          </div>
                          <a
                            [routerLink]="filterType() === 'STT' ? '/stt' : '/tts'"
                            class="mt-1 inline-flex items-center min-h-[42px] px-5 py-2 bg-[var(--m-cobalt)] text-white text-sm font-semibold rounded-[6px] hover:bg-[var(--m-cobalt-hover)] transition-colors cursor-pointer"
                          >
                            {{ filterType() === 'STT' ? 'Go to STT Studio' : 'Go to Studio' }}
                          </a>
                        </div>
                      </td>
                    </tr>
                  }
                } @else {
                  @for (i of [1, 2, 3, 4, 5]; track i) {
                    <tr class="motion-safe:animate-pulse">
                      <td
                        class="px-4 py-4 border-b border-r border-[var(--m-border)]"
                      >
                        <div
                          class="w-4 h-4 bg-[var(--m-control)] rounded mx-auto"
                        ></div>
                      </td>
                      <td
                        class="px-4 py-4 border-b border-r border-[var(--m-border)]"
                      >
                        <div class="flex items-center gap-2">
                          <div class="w-12 h-4 bg-[var(--m-control)] rounded"></div>
                          <div class="w-20 h-4 bg-[var(--m-control)] rounded"></div>
                        </div>
                      </td>
                      <td
                        class="px-4 py-4 border-b border-r border-[var(--m-border)]"
                      >
                        <div
                          class="w-full h-4 bg-[var(--m-control)] rounded mb-2"
                        ></div>
                        <div class="w-2/3 h-4 bg-[var(--m-control)] rounded"></div>
                      </td>
                      <td
                        class="px-4 py-4 border-b border-r border-[var(--m-border)]"
                      >
                        <div
                          class="w-10 h-4 bg-[var(--m-control)] rounded ml-auto"
                        ></div>
                      </td>
                      <td class="px-4 py-4 border-b border-[var(--m-border)]">
                        <div class="w-24 h-4 bg-[var(--m-control)] rounded"></div>
                      </td>
                    </tr>
                  }
                }
              </tbody>
            </table>
          </div>

          <!-- Pagination -->
          @if (totalPages() > 1) {
            <div
              class="py-2.5 px-4 bg-[var(--m-card)] border-t border-[var(--m-border)] flex items-center justify-between"
            >
              <span class="text-xs text-[var(--m-muted)] font-medium tabular-nums">
                Showing {{ history().length }} of {{ totalElements() }} entries
              </span>
              <div class="flex items-center gap-2">
                <button
                  (click)="changePage(currentPage() - 1)"
                  [disabled]="currentPage() === 0 || loading()"
                  class="p-2 rounded-[6px] hover:bg-[var(--m-control)] disabled:opacity-30 transition-colors text-[var(--m-ink)]"
                >
                  <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                    <path
                      stroke-linecap="round"
                      stroke-linejoin="round"
                      stroke-width="2"
                      d="M15 19l-7-7 7-7"
                    ></path>
                  </svg>
                </button>
                <span class="text-xs font-semibold text-[var(--m-ink)] tabular-nums"
                  >{{ currentPage() + 1 }} / {{ totalPages() }}</span
                >
                <button
                  (click)="changePage(currentPage() + 1)"
                  [disabled]="currentPage() >= totalPages() - 1 || loading()"
                  class="p-2 rounded-[6px] hover:bg-[var(--m-control)] disabled:opacity-30 transition-colors text-[var(--m-ink)]"
                >
                  <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                    <path
                      stroke-linecap="round"
                      stroke-linejoin="round"
                      stroke-width="2"
                      d="M9 5l7 7-7 7"
                    ></path>
                  </svg>
                </button>
              </div>
            </div>
          }
        </div>
      </div>

      <!-- Custom Confirmation Modal -->
      @if (showConfirm()) {
        <app-confirm-modal
          [title]="confirmTitle"
          [message]="confirmMessage"
          [isDanger]="true"
          confirmText="Confirm"
          (confirm)="executeConfirmedAction()"
          (cancelled)="showConfirm.set(false)"
        >
        </app-confirm-modal>
      }
    </div>
  `,
  styles: [
    `
      :host {
        display: block;
      }
      .line-clamp-1 {
        display: -webkit-box;
        -webkit-line-clamp: 1;
        -webkit-box-orient: vertical;
        overflow: hidden;
      }
    `,
  ],
})
export class ChatHistoryComponent implements OnInit {
  private ttsService = inject(TtsService);
  private toast = inject(ToastService);

  history = signal<TtsHistoryDto[]>([]);
  loading = signal(false);
  filterType = signal<'ALL' | 'TTS' | 'STT'>('ALL');

  currentPage = signal(0);
  totalPages = signal(0);
  totalElements = signal(0);
  pageSize = 5;

  selectedIds = signal<Set<number>>(new Set());

  // Modal State
  showConfirm = signal(false);
  confirmTitle = '';
  confirmMessage = '';
  pendingAction: 'DELETE' | 'CLEAR' | null = null;

  isAllSelected = computed(() => {
    const currentHistory = this.history();
    return (
      currentHistory.length > 0 && currentHistory.every((item) => this.selectedIds().has(item.id))
    );
  });

  ngOnInit(): void {
    this.loadHistory();
  }

  setFilter(type: 'ALL' | 'TTS' | 'STT'): void {
    if (this.filterType() === type) return;
    this.filterType.set(type);
    this.currentPage.set(0);
    this.selectedIds.set(new Set());
    this.loadHistory();
  }

  getVoiceLabel(item: TtsHistoryDto): string {
    if (item.engineType === 'STT' || item.voiceType === 'STT') {
      return 'STT';
    }
    return getVoiceLabelFromType(item.voiceType);
  }

  getVoiceClass(item: TtsHistoryDto): string {
    if (item.engineType === 'STT' || item.voiceType === 'STT') {
      return 'bg-purple-100 text-purple-700 dark:bg-purple-900/40 dark:text-purple-300 border border-purple-200 dark:border-purple-800';
    }
    return getVoiceClassFromType(item.voiceType);
  }

  formatMobileSnippet(text: string): string {
    if (text.length <= 10) return text;
    return text.slice(0, 10) + '...';
  }

  loadHistory(): void {
    loadPagedHistory(
      this.ttsService.getHistory(this.currentPage(), this.pageSize, this.filterType()),
      {
        items: this.history,
        totalPages: this.totalPages,
        totalElements: this.totalElements,
        loading: this.loading,
      },
      () => this.toast.show('Failed to load history', 'error')
    );
  }

  changePage(page: number): void {
    this.currentPage.set(page);
    this.loadHistory();
    this.selectedIds.set(new Set()); // Reset selection on page change
  }

  toggleSelect(id: number): void {
    this.selectedIds.update((set) => {
      const newSet = new Set(set);
      if (newSet.has(id)) newSet.delete(id);
      else newSet.add(id);
      return newSet;
    });
  }

  toggleSelectAll(): void {
    if (this.isAllSelected()) {
      this.selectedIds.set(new Set());
    } else {
      const ids = this.history().map((item) => item.id);
      this.selectedIds.set(new Set(ids));
    }
  }

  deleteSelected(): void {
    const ids = Array.from(this.selectedIds());
    if (ids.length === 0) return;

    this.confirmTitle = 'Delete Generations';
    this.confirmMessage = `Are you sure you want to delete ${ids.length} selected items? This cannot be undone.`;
    this.pendingAction = 'DELETE';
    this.showConfirm.set(true);
  }

  clearAll(): void {
    this.confirmTitle = 'Clear History';
    this.confirmMessage =
      'Are you sure you want to clear your entire history? This will permanently delete all generations.';
    this.pendingAction = 'CLEAR';
    this.showConfirm.set(true);
  }

  copyToClipboard(text: string): void {
    navigator.clipboard
      .writeText(text)
      .then(() => {
        this.toast.show('Script copied to clipboard', 'success');
      })
      .catch(() => {
        this.toast.show('Failed to copy text', 'error');
      });
  }

  executeConfirmedAction(): void {
    this.showConfirm.set(false);

    if (this.pendingAction === 'DELETE') {
      const ids = Array.from(this.selectedIds());
      this.ttsService.deleteHistoryEntries(ids, this.filterType()).subscribe({
        next: () => {
          this.toast.show(`Deleted ${ids.length} entries`, 'success');
          this.selectedIds.set(new Set());
          this.loadHistory();
        },
        error: () => this.toast.show('Failed to delete entries', 'error'),
      });
    } else if (this.pendingAction === 'CLEAR') {
      this.ttsService.clearAllHistory(this.filterType()).subscribe({
        next: () => {
          this.toast.show('History cleared successfully', 'success');
          this.history.set([]);
          this.totalElements.set(0);
          this.totalPages.set(0);
          this.selectedIds.set(new Set());
        },
        error: () => this.toast.show('Failed to clear history', 'error'),
      });
    }

    this.pendingAction = null;
  }
}
