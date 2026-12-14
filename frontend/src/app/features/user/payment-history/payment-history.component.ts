import { Component, OnInit, signal, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { RazorpayService, PaymentHistoryDto } from '../../../core/services/razorpay.service';
import { AuthService } from '../../../core/auth/auth.service';
import { ToastService } from '../../../core/services/toast.service';
import { NavbarComponent } from '../../../shared/components/navbar/navbar.component';
import { loadPagedHistory } from '../../../shared';
import { formatPlanName } from '../../../shared/utils/plan.utils';

@Component({
  selector: 'app-payment-history',
  standalone: true,
  imports: [CommonModule, RouterLink, NavbarComponent],
  template: `
    <div class="min-h-screen bg-[var(--m-sheet)] text-[var(--m-ink)] flex flex-col font-sans antialiased">
      <app-navbar mode="studio"></app-navbar>

      <div
        class="max-w-[1440px] w-full mx-auto px-4 sm:px-8 lg:px-[72px] py-8 md:py-9 flex flex-col gap-6"
      >
        <!-- Page Header -->
        <div class="flex flex-col gap-1.5">
          <h1 class="font-display text-[28px] sm:text-[32px] font-bold tracking-[-0.8px] text-[var(--m-ink)]">
            Payment History
          </h1>
          <p class="text-[15px] text-[var(--m-muted)]">
            Audit Razorpay UPI/Card orders, Apple StoreKit in-app purchases, and subscription invoices.
          </p>
        </div>

        <!-- 4-Tab Account Subnav -->
        <nav aria-label="Account Navigation" class="flex overflow-x-auto border-b border-[var(--m-border)] gap-7">
          <a
            routerLink="/settings/history"
            class="pb-3 min-h-[42px] inline-flex items-center text-[14px] font-medium text-[var(--m-muted)] hover:text-[var(--m-ink)] border-b-2 border-transparent -mb-px whitespace-nowrap transition-colors"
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
            class="pb-3 min-h-[42px] inline-flex items-center text-[14px] font-semibold border-b-2 border-[var(--m-cobalt)] text-[var(--m-ink)] -mb-px whitespace-nowrap"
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
                    class="px-4 py-3.5 font-display text-xs font-semibold text-[var(--m-muted)] border-b border-r border-[var(--m-border)] whitespace-nowrap"
                  >
                    Plan
                  </th>
                  <th
                    class="px-4 py-3.5 font-display text-xs font-semibold text-[var(--m-muted)] border-b border-r border-[var(--m-border)] whitespace-nowrap"
                  >
                    Amount
                  </th>
                  <th
                    class="px-4 py-3.5 font-display text-xs font-semibold text-[var(--m-muted)] border-b border-r border-[var(--m-border)] whitespace-nowrap"
                  >
                    Method
                  </th>
                  <th
                    class="px-4 py-3.5 font-display text-xs font-semibold text-[var(--m-muted)] border-b border-r border-[var(--m-border)] whitespace-nowrap"
                  >
                    Status
                  </th>
                  <th
                    class="px-4 py-3.5 font-display text-xs font-semibold text-[var(--m-muted)] border-b border-r border-[var(--m-border)] whitespace-nowrap"
                  >
                    Date &amp; Time
                  </th>
                  <th
                    class="px-4 py-3.5 font-display text-xs font-semibold text-[var(--m-muted)] border-b border-[var(--m-border)] whitespace-nowrap"
                  >
                    Invoice / Receipt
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
                        class="px-4 py-3.5 border-b border-r border-[var(--m-border)] whitespace-nowrap"
                      >
                        <span class="text-xs sm:text-sm font-semibold text-[var(--m-cobalt-text)]">{{
                          formatPlanName(item.planName)
                        }}</span>
                      </td>
                      <td
                        class="px-4 py-3.5 border-b border-r border-[var(--m-border)] whitespace-nowrap"
                      >
                        <span
                          class="text-xs sm:text-sm font-semibold tabular-nums text-[var(--m-ink)]"
                          >{{ item.amount | currency: item.currency : 'symbol' : '1.2-2' }}</span
                        >
                      </td>
                      <td
                        class="px-4 py-3.5 border-b border-r border-[var(--m-border)] whitespace-nowrap"
                      >
                        @if (item.paymentProvider === 'APPLE_STOREKIT' || item.razorpayOrderId.startsWith('apple_')) {
                          <div class="flex items-center gap-1.5" title="Purchased via Apple App Store In-App Purchase">
                            <span class="px-2 py-0.5 rounded-[4px] text-[11px] font-semibold bg-[var(--m-control)] border border-[var(--m-border)] text-[var(--m-ink)]">
                              Apple StoreKit
                            </span>
                          </div>
                        } @else {
                          <div class="flex items-center gap-1.5">
                            <span class="text-xs text-[var(--m-muted)]">
                              {{ item.paymentMethod || 'Razorpay Gateway' }}
                            </span>
                          </div>
                        }
                      </td>
                      <td
                        class="px-4 py-3.5 border-b border-r border-[var(--m-border)] whitespace-nowrap"
                      >
                        <span
                          class="px-2 py-0.5 rounded-[4px] text-[10px] sm:text-xs font-semibold capitalize"
                          [ngClass]="{
                            'bg-[var(--m-tint-emerald)] text-[var(--m-emerald-text)]':
                              item.status === 'SUCCESS' || item.status === 'CAPTURED',
                            'bg-[var(--m-tint-danger)] text-[var(--m-danger-text)]': item.status === 'FAILED',
                            'bg-[var(--m-tint-cobalt)] text-[var(--m-cobalt-text)]':
                              item.status === 'PENDING' ||
                              item.status === 'CREATED' ||
                              item.status === 'INITIATED',
                          }"
                        >
                          {{ item.status.toLowerCase() }}
                        </span>
                      </td>
                      <td
                        class="px-4 py-3.5 border-b border-r border-[var(--m-border)] whitespace-nowrap"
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
                      <td
                        class="px-4 py-3.5 border-b border-[var(--m-border)] whitespace-nowrap"
                      >
                        @if (item.paymentProvider === 'APPLE_STOREKIT' || item.razorpayOrderId.startsWith('apple_')) {
                          <div class="group/tip relative inline-flex items-center gap-1 text-[11px] font-medium text-[var(--m-ink)] bg-[var(--m-control)] border border-[var(--m-border)] px-2 py-1 rounded-[4px] cursor-help">
                            <svg class="w-3.5 h-3.5 text-[var(--m-muted)] shrink-0" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                              <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M13 16h-1v-4h-1m1-4h.01M21 12a9 9 0 11-18 0 9 9 0 0118 0z"></path>
                            </svg>
                            <span>Apple ID Receipt</span>
                            <div class="hidden group-hover/tip:block absolute right-0 top-full mt-1.5 w-64 p-2.5 bg-[var(--m-dark-surface)] border border-[var(--m-border)] text-[#F3F5F9] text-[11px] leading-relaxed rounded-[6px] shadow-[var(--shadow-elevated)] z-20 pointer-events-none">
                              {{ item.invoiceNote || 'Invoices for App Store purchases are sent to your Apple ID email. You can view your purchase history in your Apple account settings.' }}
                            </div>
                          </div>
                        } @else {
                          <div class="flex items-center gap-2.5">
                            <span class="text-[11px] font-mono text-[var(--m-muted)]" [title]="item.razorpayOrderId">
                              {{ item.transactionId || item.razorpayOrderId }}
                            </span>
                            <button
                              type="button"
                              (click)="onDownloadInvoice(item)"
                              class="inline-flex items-center gap-1 h-[28px] px-2.5 rounded-[5px] bg-[var(--m-control)] hover:bg-[var(--m-sheet)] border border-[var(--m-border)] text-[11px] font-semibold text-[var(--m-ink)] transition-colors cursor-pointer"
                            >
                              Download
                            </button>
                          </div>
                        }
                      </td>
                    </tr>
                  }
                  <!-- Empty State -->
                  @if (history().length === 0) {
                    <tr>
                      <td colspan="6" class="p-16 text-center">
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
                                d="M9 12h6m-6 4h6m2 5H7a2 2 0 01-2-2V5a2 2 0 012-2h5.586a1 1 0 01.707.293l5.414 5.414a1 1 0 01.293.707V19a2 2 0 01-2 2z"
                              ></path>
                            </svg>
                          </div>
                          <div>
                            <h3 class="font-display text-base font-bold text-[var(--m-ink)]">
                              No payments yet
                            </h3>
                            <p class="text-sm text-[var(--m-muted)] mt-1">
                              Your subscription payments will appear here.
                            </p>
                          </div>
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
                        <div class="w-20 h-4 bg-[var(--m-control)] rounded"></div>
                      </td>
                      <td
                        class="px-4 py-4 border-b border-r border-[var(--m-border)]"
                      >
                        <div class="w-16 h-4 bg-[var(--m-control)] rounded"></div>
                      </td>
                      <td
                        class="px-4 py-4 border-b border-r border-[var(--m-border)]"
                      >
                        <div class="w-16 h-4 bg-[var(--m-control)] rounded"></div>
                      </td>
                      <td
                        class="px-4 py-4 border-b border-r border-[var(--m-border)]"
                      >
                        <div class="w-12 h-4 bg-[var(--m-control)] rounded"></div>
                      </td>
                      <td class="px-4 py-4 border-b border-r border-[var(--m-border)]">
                        <div class="w-32 h-4 bg-[var(--m-control)] rounded"></div>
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
export class PaymentHistoryComponent implements OnInit {
  private razorpayService = inject(RazorpayService);
  private authService = inject(AuthService);
  private toast = inject(ToastService);
  protected readonly formatPlanName = formatPlanName;

  history = signal<PaymentHistoryDto[]>([]);
  loading = signal(false);

  currentPage = signal(0);
  totalPages = signal(0);
  totalElements = signal(0);
  pageSize = 5;

  ngOnInit(): void {
    this.loadHistory();
  }

  onDownloadInvoice(item: PaymentHistoryDto): void {
    const esc = (v: unknown): string =>
      String(v ?? '')
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;');

    const txRef = item.transactionId || item.razorpayOrderId || 'N/A';
    const planLabel = formatPlanName(item.planName);
    const issuedDate = item.createdAt ? new Date(item.createdAt).toLocaleString() : new Date().toLocaleString();
    const customer = this.authService.currentUserEmail() || this.authService.currentUser() || 'SpeakIT Customer';
    const html = `<!doctype html><html><head><meta charset="utf-8"><title>SpeakIT Receipt ${esc(txRef)}</title>
<style>body{font-family:system-ui,-apple-system,sans-serif;max-width:680px;margin:40px auto;padding:24px;color:#111318}
.hdr{display:flex;justify-content:space-between;align-items:flex-start;border-bottom:2px solid #0F52BA;padding-bottom:16px;margin-bottom:24px}
.brand{font-size:20px;font-weight:700}.meta{font-size:12px;color:#555B66;text-align:right}
table{width:100%;border-collapse:collapse;margin-top:16px}td{padding:10px 8px;border-bottom:1px solid #DCE0E6;font-size:14px}
td:first-child{color:#555B66;width:42%}td:last-child{font-weight:600;text-align:right}
.foot{margin-top:28px;font-size:12px;color:#555B66}</style></head><body>
<div class="hdr"><div><div class="brand">SpeakIT Payment Receipt</div><div style="font-size:13px;color:#555B66;margin-top:4px">Billed to: ${esc(customer)}</div></div>
<div class="meta">Issued: ${esc(issuedDate)}<br>Ref: ${esc(txRef)}</div></div>
<table>
<tr><td>Subscription Plan</td><td>${esc(planLabel)}</td></tr>
<tr><td>Amount Paid</td><td>${esc(item.currency)} ${esc(item.amount)}</td></tr>
<tr><td>Payment Method</td><td>${esc(item.paymentMethod || 'Razorpay Gateway')}</td></tr>
<tr><td>Order ID</td><td>${esc(item.razorpayOrderId)}</td></tr>
<tr><td>Status</td><td>${esc(item.status)}</td></tr>
</table>
<p class="foot">Computer-generated payment receipt from SpeakIT (speakit.mohitur.com).</p>
</body></html>`;

    const win = window.open('', '_blank', 'width=760,height=720');
    if (win) {
      win.document.write(html);
      win.document.close();
      win.focus();
      win.print();
      return;
    }

    const blob = new Blob([html], { type: 'text/html;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `speakit-receipt-${txRef}.html`;
    a.click();
    URL.revokeObjectURL(url);
    this.toast.success('Payment receipt downloaded.');
  }

  loadHistory(): void {
    loadPagedHistory(
      this.razorpayService.getPaymentHistory(this.currentPage(), this.pageSize),
      {
        items: this.history,
        totalPages: this.totalPages,
        totalElements: this.totalElements,
        loading: this.loading,
      },
      () => this.toast.show('Failed to load payment history', 'error')
    );
  }

  changePage(page: number): void {
    this.currentPage.set(page);
    this.loadHistory();
  }
}
