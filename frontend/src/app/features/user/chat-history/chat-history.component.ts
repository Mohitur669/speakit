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
} from '../../../shared';

@Component({
  selector: 'app-chat-history',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, NavbarComponent, ConfirmModalComponent],
  template: `
    <div class="min-h-screen bg-primary-50 dark:bg-primary-950">
      <app-navbar></app-navbar>

      <div
        class="max-w-5xl mx-auto px-4 sm:px-6 lg:px-8 py-8 md:py-12 flex flex-col gap-2 md:gap-8"
      >
        <!-- Page Header -->
        <div class="mb-4 flex items-start justify-between">
          <div>
            <h1 class="text-3xl font-bold text-primary-900 dark:text-white mb-2">Activity History</h1>
            <p class="text-base text-primary-500 dark:text-primary-400">
              View and manage your past Text-to-Speech and Speech-to-Text generations
            </p>
          </div>
          <a
            routerLink="/tts"
            aria-label="Back to Studio"
            class="min-w-[44px] min-h-[44px] inline-flex items-center justify-center p-2 -mt-2 rounded-xl text-primary-400 hover:text-primary-600 dark:hover:text-primary-200 hover:bg-white dark:hover:bg-primary-900 border border-transparent hover:border-primary-200 dark:hover:border-primary-700 transition-colors shadow-sm"
            title="Back to Studio"
          >
            <svg class="w-6 h-6" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path
                stroke-linecap="round"
                stroke-linejoin="round"
                stroke-width="2"
                d="M6 18L18 6M6 6l12 12"
              ></path>
            </svg>
          </a>
        </div>

        <!-- Filter Tabs -->
        <div class="flex items-center gap-2 mb-1">
          <button
            type="button"
            (click)="setFilter('ALL')"
            [attr.aria-pressed]="filterType() === 'ALL'"
            [ngClass]="filterType() === 'ALL' ? 'bg-[#6366F1] text-white shadow-sm' : 'bg-white dark:bg-primary-900 text-primary-600 dark:text-primary-400 border border-primary-200 dark:border-primary-700 hover:bg-primary-50 dark:hover:bg-primary-800'"
            class="min-h-[40px] px-3.5 py-1.5 rounded-lg text-xs font-semibold transition-colors cursor-pointer"
          >
            All Activity
          </button>
          <button
            type="button"
            (click)="setFilter('TTS')"
            [attr.aria-pressed]="filterType() === 'TTS'"
            [ngClass]="filterType() === 'TTS' ? 'bg-[#6366F1] text-white shadow-sm' : 'bg-white dark:bg-primary-900 text-primary-600 dark:text-primary-400 border border-primary-200 dark:border-primary-700 hover:bg-primary-50 dark:hover:bg-primary-800'"
            class="min-h-[40px] px-3.5 py-1.5 rounded-lg text-xs font-semibold transition-colors flex items-center gap-1.5 cursor-pointer"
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
            [ngClass]="filterType() === 'STT' ? 'bg-[#6366F1] text-white shadow-sm' : 'bg-white dark:bg-primary-900 text-primary-600 dark:text-primary-400 border border-primary-200 dark:border-primary-700 hover:bg-primary-50 dark:hover:bg-primary-800'"
            class="min-h-[40px] px-3.5 py-1.5 rounded-lg text-xs font-semibold transition-colors flex items-center gap-1.5 cursor-pointer"
          >
            <svg class="w-3.5 h-3.5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M19 11a7 7 0 01-7 7m0 0a7 7 0 01-7-7m7 7v4m0 0H8m4 0h4m-4-8a3 3 0 100-6 3 3 0 000 6z" />
            </svg>
            Speech-to-Text
          </button>
        </div>

        <!-- History Table -->
        <div
          class="bg-white dark:bg-primary-900 rounded-xl border border-primary-200 dark:border-primary-700 shadow-xl overflow-hidden motion-safe:animate-slide-up"
        >
          <div class="overflow-x-auto max-h-150 custom-scrollbar">
            <table class="w-full text-left border-separate border-spacing-0">
              <thead class="sticky top-0 z-10">
                <tr
                  class="bg-primary-50/95 dark:bg-primary-800/95 backdrop-blur-sm border-t border-primary-100 dark:border-primary-800"
                >
                  <th
                    class="px-4 py-4 w-10 sm:w-12 border-b border-r border-primary-100 dark:border-primary-800 text-center text-xs font-bold text-primary-500"
                  >
                    Sel
                  </th>
                  <th
                    class="px-4 py-4 text-[10px] sm:text-xs font-bold text-primary-500 tracking-wider border-b border-r border-primary-100 dark:border-primary-800 whitespace-nowrap"
                  >
                    Voice
                  </th>
                  <th
                    class="px-4 py-4 text-[10px] sm:text-xs font-bold text-primary-500 tracking-wider border-b border-r border-primary-100 dark:border-primary-800 whitespace-nowrap"
                  >
                    Text Snippet
                  </th>
                  <th
                    class="px-4 py-4 text-[10px] sm:text-xs font-bold text-primary-500 tracking-wider border-b border-r border-primary-100 dark:border-primary-800 text-right whitespace-nowrap"
                  >
                    Chars
                  </th>
                  <th
                    class="px-4 py-4 text-[10px] sm:text-xs font-bold text-primary-500 tracking-wider border-b border-primary-100 dark:border-primary-800 whitespace-nowrap"
                  >
                    Date & Time
                  </th>
                </tr>
              </thead>
              <tbody>
                @if (!loading()) {
                  @for (item of history(); track item) {
                    <tr
                      class="hover:bg-primary-50/50 dark:hover:bg-primary-800/30 transition-colors group"
                    >
                      <td
                        class="px-4 py-2.5 md:py-5 border-b border-r border-primary-100 dark:border-primary-800 align-top"
                      >
                        <input
                          type="checkbox"
                          [checked]="selectedIds().has(item.id)"
                          (change)="toggleSelect(item.id)"
                          aria-label="Select history item"
                          class="w-4 h-4 rounded border-primary-300 text-brand-blue focus:ring-brand-blue/50"
                        />
                      </td>
                      <td
                        class="px-4 py-2.5 md:py-5 border-b border-r border-primary-100 dark:border-primary-800 whitespace-nowrap align-top"
                      >
                        <div class="flex items-center gap-1.5 sm:gap-2">
                          <span
                            class="px-1.5 py-0.5 rounded text-[8px] sm:text-[10px] font-bold"
                            [ngClass]="getVoiceClass(item)"
                          >
                            {{ getVoiceLabel(item) }}
                          </span>
                          <span
                            class="text-xs sm:text-sm text-primary-700 dark:text-primary-200 font-medium"
                            >{{ item.voiceName || item.voiceId }}</span
                          >
                        </div>
                      </td>
                      <td
                        class="px-4 py-2.5 md:py-5 border-b border-r border-primary-100 dark:border-primary-800 min-w-37.5 max-w-xs align-top"
                      >
                        <div class="flex items-start justify-between gap-2 group/text">
                          <div class="flex-1 min-w-0">
                            <p
                              class="text-xs sm:text-sm text-primary-600 dark:text-primary-400 md:line-clamp-2 md:whitespace-normal leading-relaxed"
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
                              <div class="mt-1 flex items-center gap-1.5 text-[11px] text-primary-500 dark:text-primary-400 italic">
                                <span class="text-[11px] font-semibold not-italic px-1.5 py-0.5 rounded bg-primary-100 dark:bg-primary-800 text-primary-600 dark:text-primary-300">Translit</span>
                                <span class="truncate">"{{ item.transliteration.length > 45 ? (item.transliteration | slice: 0 : 45) + '...' : item.transliteration }}"</span>
                              </div>
                            }
                          </div>
                          <button
                            type="button"
                            aria-label="Copy snippet to clipboard"
                            (click)="copyToClipboard(item.fullText || item.textSnippet)"
                            class="min-w-[36px] min-h-[36px] flex items-center justify-center p-1.5 rounded-lg bg-primary-50 dark:bg-primary-800 text-primary-400 hover:text-[#6366F1] opacity-0 group-hover/text:opacity-100 focus:opacity-100 transition-opacity shadow-sm shrink-0 cursor-pointer"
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
                        class="px-4 py-2.5 md:py-5 border-b border-r border-primary-100 dark:border-primary-800 text-right whitespace-nowrap align-top"
                      >
                        <span class="text-xs sm:text-sm font-mono text-primary-500 font-medium">{{
                          item.characterCount | number
                        }}</span>
                      </td>
                      <td
                        class="px-4 py-2.5 md:py-5 border-b border-primary-100 dark:border-primary-800 whitespace-nowrap align-top"
                      >
                        <div class="flex items-baseline gap-2">
                          <span
                            class="text-xs sm:text-sm font-medium text-primary-900 dark:text-white"
                            >{{ item.createdAt | date: 'mediumDate' }}</span
                          >
                          <span class="text-[10px] sm:text-xs text-primary-400 font-mono">{{
                            item.createdAt | date: 'shortTime'
                          }}</span>
                        </div>
                      </td>
                    </tr>
                  }
                  <!-- Empty State -->
                  @if (history().length === 0) {
                    <tr>
                      <td colspan="5" class="p-20 text-center">
                        <div class="flex flex-col items-center gap-4">
                          <div
                            class="w-16 h-16 rounded-full bg-primary-100 dark:bg-primary-800 flex items-center justify-center text-primary-400"
                          >
                            <svg
                              class="w-8 h-8"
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
                            <h3 class="text-lg font-bold text-primary-900 dark:text-white">
                              No {{ filterType() === 'ALL' ? 'activity' : (filterType() === 'TTS' ? 'TTS' : 'STT') }} history yet
                            </h3>
                            <p class="text-sm text-primary-500">
                              {{ filterType() === 'STT' ? 'Transcriptions will appear here once you record or upload audio in STT Studio.' : 'Generations will appear here once you start using the studio.' }}
                            </p>
                          </div>
                          <a
                            [routerLink]="filterType() === 'STT' ? '/stt' : '/tts'"
                            class="mt-2 inline-flex items-center min-h-[44px] px-6 py-2.5 bg-[#6366F1] text-white font-bold rounded-xl shadow-sm hover:bg-[#4F46E5] transition-colors cursor-pointer"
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
                        class="px-4 py-5 border-b border-r border-primary-100 dark:border-primary-800"
                      >
                        <div
                          class="w-4 h-4 bg-primary-200 dark:bg-primary-700 rounded mx-auto"
                        ></div>
                      </td>
                      <td
                        class="px-4 py-5 border-b border-r border-primary-100 dark:border-primary-800"
                      >
                        <div class="flex items-center gap-2">
                          <div class="w-12 h-4 bg-primary-200 dark:bg-primary-700 rounded"></div>
                          <div class="w-20 h-4 bg-primary-200 dark:bg-primary-700 rounded"></div>
                        </div>
                      </td>
                      <td
                        class="px-4 py-5 border-b border-r border-primary-100 dark:border-primary-800"
                      >
                        <div
                          class="w-full h-4 bg-primary-100 dark:bg-primary-800 rounded mb-2"
                        ></div>
                        <div class="w-2/3 h-4 bg-primary-100 dark:bg-primary-800 rounded"></div>
                      </td>
                      <td
                        class="px-4 py-5 border-b border-r border-primary-100 dark:border-primary-800"
                      >
                        <div
                          class="w-10 h-4 bg-primary-100 dark:bg-primary-800 rounded ml-auto"
                        ></div>
                      </td>
                      <td class="px-4 py-5 border-b border-primary-100 dark:border-primary-800">
                        <div class="w-24 h-4 bg-primary-100 dark:bg-primary-800 rounded"></div>
                      </td>
                    </tr>
                  }
                }

                <!-- Skeleton Loader -->
              </tbody>
            </table>
          </div>

          <!-- Pagination -->
          @if (totalPages() > 1) {
            <div
              class="py-2 px-4 bg-white dark:bg-primary-900 border-t border-primary-100 dark:border-primary-800 flex items-center justify-between"
            >
              <span class="text-xs text-primary-500 dark:text-primary-400 font-medium">
                Showing {{ history().length }} of {{ totalElements() }} entries
              </span>
              <div class="flex items-center gap-2">
                <button
                  (click)="changePage(currentPage() - 1)"
                  [disabled]="currentPage() === 0 || loading()"
                  class="p-2 rounded-lg hover:bg-primary-100 dark:hover:bg-primary-800 disabled:opacity-30 transition-colors text-primary-600 dark:text-primary-300"
                >
                  <svg class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                    <path
                      stroke-linecap="round"
                      stroke-linejoin="round"
                      stroke-width="2"
                      d="M15 19l-7-7 7-7"
                    ></path>
                  </svg>
                </button>
                <span class="text-sm font-bold text-primary-700 dark:text-primary-200"
                  >{{ currentPage() + 1 }} / {{ totalPages() }}</span
                >
                <button
                  (click)="changePage(currentPage() + 1)"
                  [disabled]="currentPage() >= totalPages() - 1 || loading()"
                  class="p-2 rounded-lg hover:bg-primary-100 dark:hover:bg-primary-800 disabled:opacity-30 transition-colors text-primary-600 dark:text-primary-300"
                >
                  <svg class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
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

        <!-- Action Buttons (Bottom Right) -->
        @if (history().length > 0) {
          <div class="flex justify-end gap-3 motion-safe:animate-fade-in mt-2">
            <button
              (click)="toggleSelectAll()"
              class="min-h-[44px] px-4 py-2 bg-[#6366F1] hover:bg-[#4F46E5] text-white text-sm font-bold rounded-xl shadow-sm transition-colors flex items-center gap-2"
            >
              <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path
                  stroke-linecap="round"
                  stroke-linejoin="round"
                  stroke-width="2"
                  d="M9 5H7a2 2 0 00-2 2v12a2 2 0 002 2h10a2 2 0 002-2V7a2 2 0 00-2-2h-2M9 5a2 2 0 002 2h2a2 2 0 002-2M9 5a2 2 0 012-2h2a2 2 0 012 2m-6 9l2 2 4-4"
                ></path>
              </svg>
              {{ isAllSelected() ? 'Deselect All' : 'Select All' }}
            </button>
            @if (selectedIds().size > 0) {
              <button
                (click)="deleteSelected()"
                class="min-h-[44px] px-4 py-2 bg-red-600 hover:bg-red-700 text-white text-sm font-bold rounded-xl shadow-sm transition-colors flex items-center gap-2"
              >
                <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path
                    stroke-linecap="round"
                    stroke-linejoin="round"
                    stroke-width="2"
                    d="M19 7l-.867 12.142A2 2 0 0116.138 21H7.862a2 2 0 01-1.995-1.858L5 7m5 4v6m4-6v6m1-10V4a1 1 0 00-1-1h-4a1 1 0 00-1 1v3M4 7h16"
                  ></path>
                </svg>
                Delete ({{ selectedIds().size }})
              </button>
            }
            <button
              (click)="clearAll()"
              class="min-h-[44px] px-4 py-2 bg-white dark:bg-primary-900 border border-primary-200 dark:border-primary-700 text-primary-600 dark:text-primary-400 text-sm font-bold rounded-xl hover:bg-primary-50 dark:hover:bg-primary-800 transition-colors"
            >
              Clear All
            </button>
          </div>
        }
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
    this.loading.set(true);
    this.ttsService.getHistory(this.currentPage(), this.pageSize, this.filterType()).subscribe({
      next: (res) => {
        this.history.set(res.content || []);
        this.totalPages.set(res.page.totalPages);
        this.totalElements.set(res.page.totalElements);
        this.loading.set(false);
      },
      error: () => {
        this.toast.show('Failed to load history', 'error');
        this.loading.set(false);
      },
    });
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
