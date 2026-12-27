import { Component, OnInit, OnDestroy, HostListener, signal, computed, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { TtsService, TtsHistoryDto, TtsUsage, UsageAnalyticsDto } from '../../../core/services/tts.service';
import { AuthService } from '../../../core/auth/auth.service';
import { ToastService } from '../../../core/services/toast.service';
import { NavbarComponent } from '../../../shared/components/navbar/navbar.component';
import { ConfirmModalComponent } from '../../../shared/components/confirm-modal/confirm-modal.component';
import {
  getVoiceLabelFromType,
  getVoiceClassFromType,
  loadPagedHistory,
} from '../../../shared';
import { formatPlanName } from '../../../shared/utils/plan.utils';

@Component({
  selector: 'app-chat-history',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, NavbarComponent, ConfirmModalComponent],
  template: `
    <div class="min-h-screen bg-[var(--m-sheet)] text-[var(--m-ink)] flex flex-col font-sans antialiased">
      <app-navbar mode="studio"></app-navbar>

      <div
        class="max-w-[1440px] w-full mx-auto px-4 sm:px-8 lg:px-[72px] py-8 md:py-9 flex flex-col gap-[22px]"
      >
        <!-- Page Header -->
        <div class="flex flex-col gap-[6px]">
          <h1 class="font-display text-[28px] sm:text-[32px] font-bold tracking-[-0.8px] text-[var(--m-ink)]">
            Account and Activity
          </h1>
          <p class="text-[15px] text-[var(--m-muted)]">
            Review generated broadcasts, manage live transcripts, and track character quota consumption.
          </p>
        </div>

        <!-- 4-Tab Account Subnav -->
        <nav aria-label="Account Navigation" class="flex overflow-x-auto overflow-y-hidden border-b border-[var(--m-border)] gap-[28px]">
          <a
            routerLink="/settings/history"
            class="pb-[12px] inline-flex items-center text-[14px] font-semibold border-b-2 border-[var(--m-cobalt)] text-[var(--m-ink)] -mb-px whitespace-nowrap"
          >
            Activity History
          </a>
          <a
            routerLink="/settings/plan"
            class="pb-[12px] inline-flex items-center text-[14px] font-medium text-[var(--m-muted)] hover:text-[var(--m-ink)] border-b-2 border-transparent -mb-px whitespace-nowrap transition-colors"
          >
            Billing and Plans
          </a>
          <a
            routerLink="/settings/payments"
            class="pb-[12px] inline-flex items-center text-[14px] font-medium text-[var(--m-muted)] hover:text-[var(--m-ink)] border-b-2 border-transparent -mb-px whitespace-nowrap transition-colors"
          >
            Payment History
          </a>
          <a
            routerLink="/settings/profile"
            class="pb-[12px] inline-flex items-center text-[14px] font-medium text-[var(--m-muted)] hover:text-[var(--m-ink)] border-b-2 border-transparent -mb-px whitespace-nowrap transition-colors"
          >
            Profile Settings
          </a>
        </nav>

        <!-- Quota Strip -->
        <div class="bg-[var(--m-card)] border border-[var(--m-border)] rounded-[6px] px-[20px] py-[16px] flex flex-col md:flex-row md:items-center justify-between gap-4">
          <div class="flex flex-wrap items-center gap-6 sm:gap-[36px]">
            <div class="flex flex-col gap-[2px]">
              <span class="text-[12px] font-medium text-[var(--m-muted)]">Active Plan</span>
              <span class="text-[15px] font-semibold text-[var(--m-cobalt-text)]">
                {{ formatPlanName(activePlan()) }}
              </span>
            </div>
            <div class="flex flex-col gap-[2px]">
              <span class="text-[12px] font-medium text-[var(--m-muted)]">Monthly Quota</span>
              <span class="text-[15px] font-semibold text-[var(--m-ink)] tabular-nums">
                {{ charactersUsed() | number }} / {{ monthlyLimit() | number }} chars
              </span>
            </div>
            <div class="flex flex-col gap-[2px]">
              <span class="text-[12px] font-medium text-[var(--m-muted)]">Syntheses Today</span>
              <span class="text-[15px] font-semibold text-[var(--m-ink)] tabular-nums">
                {{ dailyCount() | number }} runs
              </span>
            </div>
          </div>

          <div class="flex flex-col gap-[6px] w-full md:w-[240px] shrink-0">
            <div class="flex items-center justify-between text-[12px]">
              <span class="text-[var(--m-muted)]">Current Usage</span>
              <span class="font-semibold text-[var(--m-ink)] tabular-nums">
                {{ usagePercentage() | number: '1.0-1' }}%
              </span>
            </div>
            <div class="h-[6px] w-full rounded-[3px] bg-[var(--m-sheet)] overflow-hidden">
              <div
                class="h-full bg-[var(--m-cobalt)] rounded-[3px] transition-[width] duration-300"
                [style.width.%]="usagePercentage()"
              ></div>
            </div>
          </div>
        </div>

        <!-- History Filter Bar -->
        <div class="flex flex-wrap items-center justify-between gap-4">
          <div class="flex flex-wrap items-center gap-[8px]">
            <button
              type="button"
              (click)="setFilter('ALL')"
              [attr.aria-pressed]="filterType() === 'ALL'"
              [ngClass]="filterType() === 'ALL' ? 'bg-[var(--m-ink)] text-[var(--m-bg)] border-[var(--m-ink)] font-semibold' : 'bg-[var(--m-card)] text-[var(--m-muted)] border-[var(--m-border)] font-medium hover:text-[var(--m-ink)] hover:bg-[var(--m-control)]'"
              class="h-[34px] px-[14px] rounded-[6px] border text-[13px] transition-colors cursor-pointer"
            >
              All Activity
            </button>
            <button
              type="button"
              (click)="setFilter('TTS')"
              [attr.aria-pressed]="filterType() === 'TTS'"
              [ngClass]="filterType() === 'TTS' ? 'bg-[var(--m-ink)] text-[var(--m-bg)] border-[var(--m-ink)] font-semibold' : 'bg-[var(--m-card)] text-[var(--m-muted)] border-[var(--m-border)] font-medium hover:text-[var(--m-ink)] hover:bg-[var(--m-control)]'"
              class="h-[34px] px-[14px] rounded-[6px] border text-[13px] transition-colors cursor-pointer"
            >
              Text to Speech
            </button>
            <button
              type="button"
              (click)="setFilter('STT')"
              [attr.aria-pressed]="filterType() === 'STT'"
              [ngClass]="filterType() === 'STT' ? 'bg-[var(--m-ink)] text-[var(--m-bg)] border-[var(--m-ink)] font-semibold' : 'bg-[var(--m-card)] text-[var(--m-muted)] border-[var(--m-border)] font-medium hover:text-[var(--m-ink)] hover:bg-[var(--m-control)]'"
              class="h-[34px] px-[14px] rounded-[6px] border text-[13px] transition-colors cursor-pointer"
            >
              Speech to Text
            </button>
          </div>

          @if (history().length > 0) {
            <div class="flex items-center gap-[10px]">
              @if (selectedIds().size > 0) {
                <button
                  type="button"
                  (click)="deleteSelected()"
                  class="h-[34px] px-[18px] rounded-[6px] bg-[var(--m-tint-danger)] border border-[var(--m-border-danger)] text-[var(--m-danger-text)] hover:opacity-90 text-[13px] font-semibold transition-opacity cursor-pointer"
                >
                  Delete ({{ selectedIds().size }})
                </button>
              }
              <button
                type="button"
                (click)="clearAll()"
                class="h-[34px] px-[18px] rounded-[6px] bg-[var(--m-card)] border border-[var(--m-border)] text-[var(--m-muted)] hover:text-[var(--m-ink)] hover:bg-[var(--m-control)] text-[13px] font-medium transition-colors cursor-pointer"
              >
                Clear All
              </button>
            </div>
          }
        </div>

        <!-- Activity Ledger -->
        <div
          class="bg-[var(--m-card)] rounded-[6px] border border-[var(--m-border)] overflow-hidden motion-safe:animate-slide-up"
        >
          <div class="overflow-x-auto max-h-150 custom-scrollbar">
            <table class="w-full text-left border-separate border-spacing-0">
              <thead class="sticky top-0 z-10">
                <tr class="bg-[var(--m-sheet)]">
                  <th
                    class="pl-[20px] pr-2 py-[12px] w-[48px] border-b border-[var(--m-border)]"
                  >
                    <input
                      type="checkbox"
                      [checked]="isAllSelected()"
                      (change)="toggleSelectAll()"
                      aria-label="Select all activity items"
                      class="w-[18px] h-[18px] rounded-[4px] border border-[var(--m-border)] accent-[var(--m-cobalt)] cursor-pointer align-middle"
                    />
                  </th>
                  <th
                    class="px-3 py-[12px] w-[210px] text-[12px] font-semibold text-[var(--m-muted)] border-b border-[var(--m-border)] whitespace-nowrap"
                  >
                    Voice or Mode
                  </th>
                  <th
                    class="px-3 py-[12px] text-[12px] font-semibold text-[var(--m-muted)] border-b border-[var(--m-border)] whitespace-nowrap"
                  >
                    Script or Transcript Snippet
                  </th>
                  <th
                    class="px-3 py-[12px] w-[140px] text-center text-[12px] font-semibold text-[var(--m-muted)] border-b border-[var(--m-border)] whitespace-nowrap"
                  >
                    Type
                  </th>
                  <th
                    class="px-3 py-[12px] w-[100px] text-center text-[12px] font-semibold text-[var(--m-muted)] border-b border-[var(--m-border)] whitespace-nowrap"
                  >
                    Length
                  </th>
                  <th
                    class="px-3 py-[12px] w-[130px] text-center text-[12px] font-semibold text-[var(--m-muted)] border-b border-[var(--m-border)] whitespace-nowrap"
                  >
                    Date & Time
                  </th>
                  <th
                    class="pl-3 pr-[20px] py-[12px] w-[200px] text-center text-[12px] font-semibold text-[var(--m-muted)] border-b border-[var(--m-border)] whitespace-nowrap"
                  >
                    Audio and Export
                  </th>
                </tr>
              </thead>
              <tbody>
                @if (!loading()) {
                  @for (item of history(); track item.id) {
                    <tr
                      class="transition-colors group"
                      [ngClass]="selectedIds().has(item.id) ? 'bg-[var(--m-tint-cobalt)]' : 'hover:bg-[var(--m-control)]'"
                    >
                      <td class="pl-[20px] pr-2 py-[15px] border-b border-[var(--m-border)] align-middle">
                        <input
                          type="checkbox"
                          [checked]="selectedIds().has(item.id)"
                          (change)="toggleSelect(item.id)"
                          aria-label="Select history item"
                          class="w-[18px] h-[18px] rounded-[4px] border border-[var(--m-border)] accent-[var(--m-cobalt)] cursor-pointer align-middle"
                        />
                      </td>
                      <td class="px-3 py-[15px] border-b border-[var(--m-border)] whitespace-nowrap align-middle">
                        <div class="flex flex-col gap-[2px]">
                          <span class="text-[14px] font-semibold text-[var(--m-ink)]">
                            {{ item.voiceName || item.voiceId }}
                          </span>
                          <span class="text-[12px] font-medium text-[var(--m-muted)]">
                            {{ getVoiceSubtitle(item) }}
                          </span>
                        </div>
                      </td>
                      <td class="px-3 py-[15px] border-b border-[var(--m-border)] min-w-[220px] max-w-md align-middle">
                        <div class="flex items-center justify-between gap-2 group/text">
                          <div class="flex-1 min-w-0">
                            <p
                              class="text-[14px] text-[var(--m-ink)] truncate"
                              [title]="item.fullText || item.textSnippet"
                            >
                              {{ item.textSnippet }}
                            </p>
                            @if (item.transliteration) {
                              <div class="mt-0.5 flex items-center gap-1.5 text-[11px] text-[var(--m-muted)]">
                                <span class="font-semibold px-1.5 py-0.5 rounded-[4px] bg-[var(--m-control)] border border-[var(--m-border)] text-[var(--m-ink)]">Translit</span>
                                <span class="truncate">{{ item.transliteration }}</span>
                              </div>
                            }
                          </div>
                          <button
                            type="button"
                            aria-label="Copy snippet to clipboard"
                            (click)="copyToClipboard(item.fullText || item.textSnippet)"
                            class="w-[28px] h-[28px] flex items-center justify-center rounded-[5px] bg-[var(--m-control)] border border-[var(--m-border)] text-[var(--m-muted)] hover:text-[var(--m-cobalt-text)] opacity-0 group-hover/text:opacity-100 focus:opacity-100 transition-opacity shrink-0 cursor-pointer"
                            title="Copy to Clipboard"
                          >
                            <svg class="w-3.5 h-3.5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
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
                      <td class="px-3 py-[15px] border-b border-[var(--m-border)] text-center whitespace-nowrap align-middle">
                        @if (isSttItem(item)) {
                          <span class="inline-flex items-center px-[10px] py-[4px] rounded-[4px] bg-[var(--m-tint-emerald)] border border-[var(--m-border)] text-[12px] font-semibold text-[var(--m-emerald-text)]">
                            {{ item.mode || 'Live STT' }}
                          </span>
                        } @else {
                          <span
                            class="inline-flex items-center px-[10px] py-[4px] rounded-[4px] bg-[var(--m-sheet)] border border-[var(--m-border)] text-[12px] font-semibold"
                            [ngClass]="item.filename ? 'text-[var(--m-cobalt-text)]' : 'text-[var(--m-ink)]'"
                          >
                            {{ item.filename ? 'PDF Audiobook' : 'Text to Speech' }}
                          </span>
                        }
                      </td>
                      <td class="px-3 py-[15px] border-b border-[var(--m-border)] text-center whitespace-nowrap align-middle">
                        <span class="text-[13px] font-medium text-[var(--m-muted)] tabular-nums">
                          {{ item.characterCount | number }} chars
                        </span>
                      </td>
                      <td class="px-3 py-[15px] border-b border-[var(--m-border)] text-center whitespace-nowrap align-middle">
                        <div class="flex flex-col items-center gap-[2px] tabular-nums">
                          <span class="text-[13px] font-medium text-[var(--m-ink)]">
                            {{ item.createdAt | date: 'MMM d, y' }}
                          </span>
                          <span class="text-[11px] text-[var(--m-muted)]">
                            {{ item.createdAt | date: 'h:mm a' }}
                          </span>
                        </div>
                      </td>
                      <td class="pl-3 pr-[20px] py-[15px] border-b border-[var(--m-border)] text-center whitespace-nowrap align-middle">
                        @if (isSttItem(item)) {
                          <div class="flex items-center justify-center gap-[8px]">
                            <button
                              type="button"
                              (click)="copyToClipboard(item.fullText || item.textSnippet)"
                              class="h-[28px] px-[10px] rounded-[4px] border border-[var(--m-border)] bg-[var(--m-card)] hover:bg-[var(--m-control)] text-[12px] font-semibold text-[var(--m-ink)] transition-colors cursor-pointer"
                            >
                              Copy Text
                            </button>
                            <button
                              type="button"
                              (click)="toggleExportMenu($event, item)"
                              [attr.aria-expanded]="exportMenu()?.item?.id === item.id"
                              class="h-[28px] px-[10px] rounded-[4px] border border-[var(--m-border)] bg-[var(--m-card)] hover:bg-[var(--m-control)] text-[12px] font-semibold text-[var(--m-ink)] inline-flex items-center gap-1 transition-colors cursor-pointer"
                            >
                              <span>Export</span>
                              <svg class="w-3 h-3 text-[var(--m-muted)]" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                                <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M19 9l-7 7-7-7" />
                              </svg>
                            </button>
                          </div>
                        } @else {
                          <div class="flex items-center justify-center gap-[10px]">
                            <button
                              type="button"
                              (click)="togglePlay(item)"
                              [disabled]="loadingAudioId() === item.id"
                              [attr.aria-label]="playingId() === item.id ? 'Pause audio' : 'Play audio'"
                              class="w-[28px] h-[28px] rounded-full bg-[var(--m-ink)] text-[var(--m-bg)] flex items-center justify-center shrink-0 hover:opacity-85 disabled:opacity-50 transition-opacity cursor-pointer"
                            >
                              @if (loadingAudioId() === item.id) {
                                <svg class="w-3 h-3 animate-spin" fill="none" viewBox="0 0 24 24">
                                  <circle class="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" stroke-width="3"></circle>
                                  <path class="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8v3a5 5 0 00-5 5H4z"></path>
                                </svg>
                              } @else if (playingId() === item.id) {
                                <svg class="w-3 h-3" fill="currentColor" viewBox="0 0 24 24">
                                  <path d="M6 5h4v14H6zm8 0h4v14h-4z" />
                                </svg>
                              } @else {
                                <svg class="w-3 h-3 ml-0.5" fill="currentColor" viewBox="0 0 24 24">
                                  <path d="M8 5v14l11-7z" />
                                </svg>
                              }
                            </button>
                            <div class="flex items-center gap-[2px] h-[18px]" aria-hidden="true">
                              <span class="w-[2px] h-[8px]" [ngClass]="playingId() === item.id || selectedIds().has(item.id) ? 'bg-[var(--m-cobalt)]' : 'bg-[var(--m-border)]'"></span>
                              <span class="w-[2px] h-[14px]" [ngClass]="playingId() === item.id || selectedIds().has(item.id) ? 'bg-[var(--m-cobalt)]' : 'bg-[var(--m-border)]'"></span>
                              <span class="w-[2px] h-[18px]" [ngClass]="playingId() === item.id || selectedIds().has(item.id) ? 'bg-[var(--m-cobalt)]' : 'bg-[var(--m-border)]'"></span>
                              <span class="w-[2px] h-[10px] bg-[var(--m-border)]"></span>
                              <span class="w-[2px] h-[14px] bg-[var(--m-border)]"></span>
                              <span class="w-[2px] h-[9px] bg-[var(--m-border)]"></span>
                              <span class="w-[2px] h-[12px] bg-[var(--m-border)]"></span>
                            </div>
                            <button
                              type="button"
                              (click)="toggleExportMenu($event, item)"
                              [attr.aria-expanded]="exportMenu()?.item?.id === item.id"
                              class="h-[28px] px-[10px] rounded-[4px] border border-[var(--m-border)] bg-[var(--m-card)] hover:bg-[var(--m-control)] text-[12px] font-semibold text-[var(--m-cobalt-text)] inline-flex items-center gap-1 transition-colors cursor-pointer"
                            >
                              <span>Export</span>
                              <svg class="w-3 h-3" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                                <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M19 9l-7 7-7-7" />
                              </svg>
                            </button>
                          </div>
                        }
                      </td>
                    </tr>
                  }
                  <!-- Empty State -->
                  @if (history().length === 0) {
                    <tr>
                      <td colspan="7" class="p-16 text-center">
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
                      <td class="pl-[20px] pr-2 py-4 border-b border-[var(--m-border)]">
                        <div class="w-[18px] h-[18px] bg-[var(--m-control)] rounded-[4px]"></div>
                      </td>
                      <td class="px-3 py-4 border-b border-[var(--m-border)]">
                        <div class="w-28 h-4 bg-[var(--m-control)] rounded mb-1.5"></div>
                        <div class="w-16 h-3 bg-[var(--m-control)] rounded"></div>
                      </td>
                      <td class="px-3 py-4 border-b border-[var(--m-border)]">
                        <div class="w-full h-4 bg-[var(--m-control)] rounded"></div>
                      </td>
                      <td class="px-3 py-4 border-b border-[var(--m-border)]">
                        <div class="w-24 h-6 bg-[var(--m-control)] rounded-[4px] mx-auto"></div>
                      </td>
                      <td class="px-3 py-4 border-b border-[var(--m-border)]">
                        <div class="w-16 h-4 bg-[var(--m-control)] rounded mx-auto"></div>
                      </td>
                      <td class="px-3 py-4 border-b border-[var(--m-border)]">
                        <div class="w-20 h-4 bg-[var(--m-control)] rounded mx-auto mb-1"></div>
                        <div class="w-12 h-3 bg-[var(--m-control)] rounded mx-auto"></div>
                      </td>
                      <td class="pl-3 pr-[20px] py-4 border-b border-[var(--m-border)]">
                        <div class="w-32 h-6 bg-[var(--m-control)] rounded mx-auto"></div>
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
              class="py-2.5 px-[20px] bg-[var(--m-card)] border-t border-[var(--m-border)] flex items-center justify-between"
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
      @if (exportMenu(); as menu) {
        <div
          (click)="$event.stopPropagation()"
          [style.top.px]="menu.top"
          [style.left.px]="menu.left"
          role="menu"
          class="fixed z-50 w-[184px] rounded-[6px] bg-[var(--m-card)] border border-[var(--m-border)] shadow-lg py-1"
        >
          @if (isSttItem(menu.item)) {
            <button
              type="button"
              role="menuitem"
              (click)="exportSrt(menu.item); closeExportMenu()"
              class="w-full px-3 py-2 text-left text-[13px] font-medium text-[var(--m-ink)] hover:bg-[var(--m-control)] flex items-center justify-between cursor-pointer"
            >
              <span>Export SRT</span>
              <span class="text-[11px] text-[var(--m-muted)]">.srt</span>
            </button>
            <button
              type="button"
              role="menuitem"
              (click)="exportTxt(menu.item); closeExportMenu()"
              class="w-full px-3 py-2 text-left text-[13px] font-medium text-[var(--m-ink)] hover:bg-[var(--m-control)] flex items-center justify-between cursor-pointer"
            >
              <span>Export Text</span>
              <span class="text-[11px] text-[var(--m-muted)]">.txt</span>
            </button>
            @if (menu.item.audioUrl) {
              <button
                type="button"
                role="menuitem"
                (click)="downloadAudio(menu.item); closeExportMenu()"
                class="w-full px-3 py-2 text-left text-[13px] font-medium text-[var(--m-ink)] hover:bg-[var(--m-control)] flex items-center justify-between cursor-pointer"
              >
                <span>Download Audio</span>
                <span class="text-[11px] text-[var(--m-muted)] uppercase">.{{ (menu.item.outputFormat || 'wav').toLowerCase() }}</span>
              </button>
            }
          } @else {
            <button
              type="button"
              role="menuitem"
              (click)="downloadAudio(menu.item); closeExportMenu()"
              class="w-full px-3 py-2 text-left text-[13px] font-medium text-[var(--m-ink)] hover:bg-[var(--m-control)] flex items-center justify-between cursor-pointer"
            >
              <span>Download Audio</span>
              <span class="text-[11px] text-[var(--m-muted)] uppercase">.{{ (menu.item.outputFormat || 'mp3').toLowerCase() }}</span>
            </button>
            <button
              type="button"
              role="menuitem"
              (click)="exportTxt(menu.item); closeExportMenu()"
              class="w-full px-3 py-2 text-left text-[13px] font-medium text-[var(--m-ink)] hover:bg-[var(--m-control)] flex items-center justify-between cursor-pointer"
            >
              <span>Export Script</span>
              <span class="text-[11px] text-[var(--m-muted)]">.txt</span>
            </button>
            <button
              type="button"
              role="menuitem"
              (click)="copyToClipboard(menu.item.fullText || menu.item.textSnippet); closeExportMenu()"
              class="w-full px-3 py-2 text-left text-[13px] font-medium text-[var(--m-ink)] hover:bg-[var(--m-control)] flex items-center justify-between cursor-pointer"
            >
              <span>Copy Script</span>
            </button>
          }
        </div>
      }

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
    `,
  ],
})
export class ChatHistoryComponent implements OnInit, OnDestroy {
  private ttsService = inject(TtsService);
  private authService = inject(AuthService);
  private toast = inject(ToastService);
  protected readonly formatPlanName = formatPlanName;

  history = signal<TtsHistoryDto[]>([]);
  loading = signal(false);
  filterType = signal<'ALL' | 'TTS' | 'STT'>('ALL');
  usage = signal<TtsUsage | null>(null);
  analytics = signal<UsageAnalyticsDto | null>(null);
  playingId = signal<number | null>(null);
  loadingAudioId = signal<number | null>(null);
  exportMenu = signal<{ item: TtsHistoryDto; top: number; left: number } | null>(null);
  private activeAudio: HTMLAudioElement | null = null;
  private audioObjectUrls = new Map<number, string>();

  activePlan = computed(() => this.analytics()?.plan || this.usage()?.plan || this.authService.currentPlanType());
  charactersUsed = computed(() => this.analytics()?.charactersUsed ?? 0);
  monthlyLimit = computed(() => this.analytics()?.monthlyLimit ?? 3000);
  dailyCount = computed(() => this.usage()?.dailyCount ?? this.totalElements());
  usagePercentage = computed(() => Math.min(100, Math.max(0, this.analytics()?.usagePercentage ?? 0)));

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
    this.loadQuotaSummary();
  }

  ngOnDestroy(): void {
    this.stopAudio();
    for (const url of this.audioObjectUrls.values()) {
      URL.revokeObjectURL(url);
    }
    this.audioObjectUrls.clear();
  }

  @HostListener('document:click')
  onDocumentClick(): void {
    this.closeExportMenu();
  }

  @HostListener('document:keydown.escape')
  onEscapeKey(): void {
    this.closeExportMenu();
  }

  toggleExportMenu(event: MouseEvent, item: TtsHistoryDto): void {
    event.stopPropagation();
    const current = this.exportMenu();
    if (current?.item.id === item.id) {
      this.exportMenu.set(null);
      return;
    }
    const target = event.currentTarget as HTMLElement;
    const rect = target.getBoundingClientRect();
    const menuWidth = 184;
    const estimatedHeight = 132;
    const openUp = rect.bottom + estimatedHeight > window.innerHeight - 12;
    const top = openUp ? Math.max(8, rect.top - estimatedHeight) : rect.bottom + 6;
    const left = Math.max(8, Math.min(window.innerWidth - menuWidth - 8, rect.right - menuWidth));
    this.exportMenu.set({ item, top, left });
  }

  closeExportMenu(): void {
    if (this.exportMenu() !== null) {
      this.exportMenu.set(null);
    }
  }

  private loadQuotaSummary(): void {
    this.ttsService.getUsage().subscribe({
      next: (u) => this.usage.set(u),
      error: () => {},
    });
    this.ttsService.getUsageAnalytics().subscribe({
      next: (a) => this.analytics.set(a),
      error: () => {},
    });
  }

  isSttItem(item: TtsHistoryDto): boolean {
    return item.engineType === 'STT' || item.voiceType === 'STT';
  }

  getVoiceSubtitle(item: TtsHistoryDto): string {
    if (this.isSttItem(item)) return 'Speech to Text';
    switch (item.voiceType) {
      case 'INDIAN': return 'Indian AI';
      case 'NATURAL': return 'Natural AI';
      case 'NEURAL': return 'Neural AI';
      default: return 'Standard AI';
    }
  }

  togglePlay(item: TtsHistoryDto): void {
    if (this.playingId() === item.id) {
      this.stopAudio();
      return;
    }
    this.stopAudio();

    const cachedUrl = this.audioObjectUrls.get(item.id);
    if (cachedUrl) {
      this.playAudioSrc(item.id, cachedUrl);
      return;
    }

    this.loadingAudioId.set(item.id);
    this.ttsService.getHistoryAudio(item.id).subscribe({
      next: (blob) => {
        this.loadingAudioId.set(null);
        if (blob && blob.size > 0) {
          const objectUrl = URL.createObjectURL(blob);
          this.audioObjectUrls.set(item.id, objectUrl);
          this.playAudioSrc(item.id, objectUrl);
        } else if (item.audioUrl && item.audioUrl.startsWith('http')) {
          this.playAudioSrc(item.id, item.audioUrl);
        } else {
          this.toast.show('Audio clip is unavailable for this item.', 'error');
        }
      },
      error: () => {
        this.loadingAudioId.set(null);
        if (item.audioUrl && item.audioUrl.startsWith('http')) {
          this.playAudioSrc(item.id, item.audioUrl);
          return;
        }
        this.toast.show('Unable to play audio clip.', 'error');
      },
    });
  }

  private playAudioSrc(itemId: number, src: string): void {
    const audio = new Audio(src);
    this.activeAudio = audio;
    this.playingId.set(itemId);
    audio.onended = () => {
      if (this.activeAudio === audio) {
        this.playingId.set(null);
        this.activeAudio = null;
      }
    };
    audio.onerror = () => {
      if (this.activeAudio === audio) {
        this.playingId.set(null);
        this.activeAudio = null;
      }
      this.toast.show('Unable to play audio clip.', 'error');
    };
    audio.play().catch(() => {
      if (this.activeAudio === audio) {
        this.playingId.set(null);
        this.activeAudio = null;
      }
      this.toast.show('Unable to play audio clip.', 'error');
    });
  }

  downloadAudio(item: TtsHistoryDto): void {
    const ext = (item.outputFormat || (this.isSttItem(item) ? 'wav' : 'mp3')).toLowerCase();
    const filename = `speakit-${item.id}.${ext}`;
    const cachedUrl = this.audioObjectUrls.get(item.id);
    if (cachedUrl) {
      this.triggerDownload(cachedUrl, filename);
      return;
    }

    this.ttsService.getHistoryAudio(item.id).subscribe({
      next: (blob) => {
        if (blob && blob.size > 0) {
          const objectUrl = URL.createObjectURL(blob);
          this.audioObjectUrls.set(item.id, objectUrl);
          this.triggerDownload(objectUrl, filename);
          this.toast.show('Audio downloaded.', 'success');
        } else if (item.audioUrl) {
          this.triggerDownload(item.audioUrl, filename);
        } else {
          this.toast.show('Audio clip is unavailable for download.', 'error');
        }
      },
      error: () => {
        if (item.audioUrl) {
          this.triggerDownload(item.audioUrl, filename);
          return;
        }
        this.toast.show('Failed to download audio.', 'error');
      },
    });
  }

  exportTxt(item: TtsHistoryDto): void {
    const content = item.fullText || item.textSnippet || '';
    const blob = new Blob([content], { type: 'text/plain;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    this.triggerDownload(url, `speakit-${item.id}.txt`);
    setTimeout(() => URL.revokeObjectURL(url), 5000);
    this.toast.show('Text exported.', 'success');
  }

  private triggerDownload(url: string, filename: string): void {
    const a = document.createElement('a');
    a.href = url;
    a.download = filename;
    a.click();
  }

  private stopAudio(): void {
    if (this.activeAudio) {
      this.activeAudio.pause();
      this.activeAudio = null;
    }
    this.playingId.set(null);
  }

  exportSrt(item: TtsHistoryDto): void {
    const content = `1\n00:00:00,000 --> 00:00:10,000\n${item.fullText || item.textSnippet}\n`;
    const blob = new Blob([content], { type: 'text/plain;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `speakit-transcript-${item.id}.srt`;
    a.click();
    URL.revokeObjectURL(url);
    this.toast.show('SRT transcript exported.', 'success');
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
