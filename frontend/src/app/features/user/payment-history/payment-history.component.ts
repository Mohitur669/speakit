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
        class="max-w-[1440px] w-full mx-auto px-4 sm:px-8 lg:px-[72px] py-8 md:py-9 flex flex-col gap-[22px]"
      >
        <!-- Page Header -->
        <div class="flex flex-col gap-[6px]">
          <h1 class="font-display text-[28px] sm:text-[32px] font-bold tracking-[-0.8px] text-[var(--m-ink)]">
            Payment History
          </h1>
          <p class="text-[15px] text-[var(--m-muted)]">
            Audit Razorpay UPI/Card orders, Apple StoreKit in-app purchases, and subscription invoices.
          </p>
        </div>

        <!-- 4-Tab Account Subnav -->
        <nav aria-label="Account Navigation" class="flex overflow-x-auto overflow-y-hidden border-b border-[var(--m-border)] gap-[28px]">
          <a
            routerLink="/settings/history"
            class="pb-[12px] inline-flex items-center text-[14px] font-medium text-[var(--m-muted)] hover:text-[var(--m-ink)] border-b-2 border-transparent -mb-px whitespace-nowrap transition-colors"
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
            class="pb-[12px] inline-flex items-center text-[14px] font-semibold border-b-2 border-[var(--m-cobalt)] text-[var(--m-ink)] -mb-px whitespace-nowrap"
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

        <!-- Payments Ledger Table -->
        <div
          class="bg-[var(--m-card)] rounded-[6px] border border-[var(--m-border)] overflow-hidden motion-safe:animate-slide-up"
        >
          <div class="overflow-x-auto max-h-150 custom-scrollbar">
            <table class="w-full text-center border-separate border-spacing-0">
              <thead class="sticky top-0 z-10">
                <tr class="bg-[var(--m-sheet)]">
                  <th
                    class="px-[20px] py-[12px] text-[12px] font-semibold text-[var(--m-muted)] border-b border-[var(--m-border)] whitespace-nowrap"
                  >
                    Plan
                  </th>
                  <th
                    class="px-[20px] py-[12px] text-[12px] font-semibold text-[var(--m-muted)] border-b border-[var(--m-border)] whitespace-nowrap"
                  >
                    Amount
                  </th>
                  <th
                    class="px-[20px] py-[12px] text-[12px] font-semibold text-[var(--m-muted)] border-b border-[var(--m-border)] whitespace-nowrap"
                  >
                    Method
                  </th>
                  <th
                    class="px-[20px] py-[12px] text-[12px] font-semibold text-[var(--m-muted)] border-b border-[var(--m-border)] whitespace-nowrap"
                  >
                    Status
                  </th>
                  <th
                    class="px-[20px] py-[12px] text-[12px] font-semibold text-[var(--m-muted)] border-b border-[var(--m-border)] whitespace-nowrap"
                  >
                    Date and Time
                  </th>
                  <th
                    class="px-[20px] py-[12px] text-[12px] font-semibold text-[var(--m-muted)] border-b border-[var(--m-border)] whitespace-nowrap"
                  >
                    Payment Type
                  </th>
                  <th
                    class="px-[20px] py-[12px] text-[12px] font-semibold text-[var(--m-muted)] border-b border-[var(--m-border)] whitespace-nowrap"
                  >
                    Actions
                  </th>
                </tr>
              </thead>
              <tbody>
                @if (!loading()) {
                  @for (item of history(); track item.id) {
                    <tr class="hover:bg-[var(--m-control)] transition-colors group">
                      <td class="px-[20px] py-[16px] border-b border-[var(--m-border)] whitespace-nowrap">
                        <span class="text-[14px] font-semibold text-[var(--m-cobalt-text)]">
                          {{ formatPlanName(item.planName) }}
                        </span>
                      </td>
                      <td class="px-[20px] py-[16px] border-b border-[var(--m-border)] whitespace-nowrap">
                        <span class="text-[14px] font-semibold tabular-nums text-[var(--m-ink)]">
                          {{ item.amount | currency: item.currency : 'symbol' : '1.2-2' }} {{ item.currency }}
                        </span>
                      </td>
                      <td class="px-[20px] py-[16px] border-b border-[var(--m-border)] whitespace-nowrap">
                        <span class="text-[14px] text-[var(--m-muted)]">
                          {{ isApplePurchase(item) ? 'Apple StoreKit 2' : (item.paymentMethod || 'Razorpay Gateway') }}
                        </span>
                      </td>
                      <td class="px-[20px] py-[16px] border-b border-[var(--m-border)] whitespace-nowrap">
                        <span
                          class="text-[12px] font-semibold uppercase tracking-[0.2px]"
                          [ngClass]="{
                            'text-[var(--m-emerald-text)]':
                              item.status === 'SUCCESS' || item.status === 'CAPTURED' || item.status === 'VERIFIED',
                            'text-[var(--m-danger-text)]': item.status === 'FAILED',
                            'text-[var(--m-muted)]': item.status === 'DOWNGRADED',
                            'text-[var(--m-cobalt-text)]':
                              item.status === 'PENDING' ||
                              item.status === 'CREATED' ||
                              item.status === 'INITIATED',
                          }"
                        >
                          {{ item.status }}
                        </span>
                      </td>
                      <td class="px-[20px] py-[16px] border-b border-[var(--m-border)] whitespace-nowrap">
                        <span class="text-[13px] text-[var(--m-muted)] tabular-nums">
                          {{ item.createdAt | date: 'dd MMM yyyy, HH:mm' }}
                        </span>
                      </td>
                      <td class="px-[20px] py-[16px] border-b border-[var(--m-border)] whitespace-nowrap">
                        <span
                          class="text-[13px] font-semibold"
                          [ngClass]="getPaymentType(item) === 'Upgrade' ? 'text-[var(--m-cobalt-text)]' : (getPaymentType(item) === 'Downgrade' ? 'text-[var(--m-muted)]' : 'text-[var(--m-ink)]')"
                        >
                          {{ getPaymentType(item) }}
                        </span>
                      </td>
                      <td class="px-[20px] py-[16px] border-b border-[var(--m-border)] whitespace-nowrap">
                        <div class="inline-flex items-center justify-center gap-[14px] h-[24px]">
                          <button
                            type="button"
                            (click)="onDownloadInvoice(item, false)"
                            [disabled]="downloadingReceiptId() === item.id"
                            aria-label="Download PDF receipt"
                            title="Download PDF receipt"
                            class="text-[var(--m-muted)] hover:text-[var(--m-ink)] disabled:opacity-40 transition-colors cursor-pointer"
                          >
                            <svg class="w-[16px] h-[16px]" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                              <path stroke-linecap="round" stroke-linejoin="round" stroke-width="1.8" d="M4 16v2a2 2 0 002 2h12a2 2 0 002-2v-2M7 10l5 5 5-5M12 15V3" />
                            </svg>
                          </button>
                          <button
                            type="button"
                            (click)="onEmailReceipt(item)"
                            [disabled]="sendingReceiptId() === item.id"
                            aria-label="Email receipt to registered address"
                            title="Email receipt"
                            class="text-[var(--m-muted)] hover:text-[var(--m-ink)] disabled:opacity-40 transition-colors cursor-pointer"
                          >
                            <svg class="w-[16px] h-[16px]" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                              <path stroke-linecap="round" stroke-linejoin="round" stroke-width="1.8" d="M3 8l7.89 5.26a2 2 0 002.22 0L21 8M5 19h14a2 2 0 002-2V7a2 2 0 00-2-2H5a2 2 0 00-2 2v10a2 2 0 002 2z" />
                            </svg>
                          </button>
                          <button
                            type="button"
                            (click)="onDownloadInvoice(item, true)"
                            [disabled]="downloadingReceiptId() === item.id"
                            aria-label="View PDF receipt"
                            title="View PDF receipt"
                            class="text-[var(--m-cobalt-text)] hover:opacity-80 disabled:opacity-40 transition-opacity cursor-pointer"
                          >
                            <svg class="w-[16px] h-[16px]" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                              <path stroke-linecap="round" stroke-linejoin="round" stroke-width="1.8" d="M15 12a3 3 0 11-6 0 3 3 0 016 0z" />
                              <path stroke-linecap="round" stroke-linejoin="round" stroke-width="1.8" d="M2.458 12C3.732 7.943 7.523 5 12 5c4.478 0 8.268 2.943 9.542 7-1.274 4.057-5.064 7-9.542 7-4.477 0-8.268-2.943-9.542-7z" />
                            </svg>
                          </button>
                        </div>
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
                  @for (i of [1, 2, 3, 4]; track i) {
                    <tr class="motion-safe:animate-pulse">
                      <td class="px-[20px] py-4 border-b border-[var(--m-border)]">
                        <div class="w-16 h-4 bg-[var(--m-control)] rounded mx-auto"></div>
                      </td>
                      <td class="px-[20px] py-4 border-b border-[var(--m-border)]">
                        <div class="w-20 h-4 bg-[var(--m-control)] rounded mx-auto"></div>
                      </td>
                      <td class="px-[20px] py-4 border-b border-[var(--m-border)]">
                        <div class="w-24 h-4 bg-[var(--m-control)] rounded mx-auto"></div>
                      </td>
                      <td class="px-[20px] py-4 border-b border-[var(--m-border)]">
                        <div class="w-16 h-4 bg-[var(--m-control)] rounded mx-auto"></div>
                      </td>
                      <td class="px-[20px] py-4 border-b border-[var(--m-border)]">
                        <div class="w-28 h-4 bg-[var(--m-control)] rounded mx-auto"></div>
                      </td>
                      <td class="px-[20px] py-4 border-b border-[var(--m-border)]">
                        <div class="w-16 h-4 bg-[var(--m-control)] rounded mx-auto"></div>
                      </td>
                      <td class="px-[20px] py-4 border-b border-[var(--m-border)]">
                        <div class="w-20 h-4 bg-[var(--m-control)] rounded mx-auto"></div>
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
  sendingReceiptId = signal<number | null>(null);
  downloadingReceiptId = signal<number | null>(null);

  currentPage = signal(0);
  totalPages = signal(0);
  totalElements = signal(0);
  pageSize = 5;

  ngOnInit(): void {
    this.loadHistory();
  }

  isApplePurchase(item: PaymentHistoryDto): boolean {
    return item.paymentProvider === 'APPLE_STOREKIT' || item.razorpayOrderId.startsWith('apple_');
  }

  getPaymentType(item: PaymentHistoryDto): string {
    if (item.status === 'DOWNGRADED' || item.amount === 0) return 'Downgrade';
    if (item.invoiceNote?.toLowerCase().includes('renewal')) return 'Renewal';
    return 'Upgrade';
  }

  onEmailReceipt(item: PaymentHistoryDto): void {
    if (this.sendingReceiptId() !== null) return;
    this.sendingReceiptId.set(item.id);
    this.razorpayService.emailPaymentReceipt(item.id).subscribe({
      next: (res) => {
        this.sendingReceiptId.set(null);
        this.toast.show(res?.message || 'Receipt sent to your registered email.', 'success');
      },
      error: (err) => {
        this.sendingReceiptId.set(null);
        this.toast.show(err?.error?.message || 'Failed to send receipt email.', 'error');
      },
    });
  }

  onDownloadInvoice(item: PaymentHistoryDto, viewOnly = false): void {
    if (this.downloadingReceiptId() !== null) return;
    this.downloadingReceiptId.set(item.id);
    const txRef = (item.transactionId || item.razorpayOrderId || String(item.id)).replace(/[^a-zA-Z0-9._-]/g, '_');

    this.razorpayService.downloadPaymentReceiptPdf(item.id, viewOnly).subscribe({
      next: (blob) => {
        this.downloadingReceiptId.set(null);
        const url = URL.createObjectURL(blob);
        if (viewOnly) {
          const win = window.open(url, '_blank');
          if (!win) {
            const a = document.createElement('a');
            a.href = url;
            a.download = `speakit-receipt-${txRef}.pdf`;
            a.click();
          }
          setTimeout(() => URL.revokeObjectURL(url), 60000);
          return;
        }
        const a = document.createElement('a');
        a.href = url;
        a.download = `speakit-receipt-${txRef}.pdf`;
        a.click();
        setTimeout(() => URL.revokeObjectURL(url), 10000);
        this.toast.success('PDF payment receipt downloaded.');
      },
      error: () => {
        this.downloadingReceiptId.set(null);
        this.toast.show('Failed to generate PDF receipt.', 'error');
      },
    });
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
