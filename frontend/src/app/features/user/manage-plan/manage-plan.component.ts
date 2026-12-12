import { Component, OnInit, signal, computed, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink, Router, ActivatedRoute } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { AuthService } from '../../../core/auth/auth.service';
import { RazorpayService } from '../../../core/services/razorpay.service';
import { FeatureFlagService } from '../../../core/services/feature-flag.service';
import { ToastService } from '../../../core/services/toast.service';
import { NavbarComponent } from '../../../shared/components/navbar/navbar.component';
import { ConfirmModalComponent } from '../../../shared/components/confirm-modal/confirm-modal.component';

@Component({
  selector: 'app-manage-plan',
  standalone: true,
  imports: [CommonModule, RouterLink, NavbarComponent, ConfirmModalComponent],
  template: `
    <div class="min-h-screen bg-[var(--m-sheet)] text-[var(--m-ink)] flex flex-col font-sans antialiased">
      <app-navbar mode="studio"></app-navbar>

      <div class="max-w-[1440px] w-full mx-auto px-4 sm:px-8 lg:px-[72px] py-8 md:py-9 flex flex-col gap-6">
        <!-- Header -->
        <div class="flex flex-col gap-1.5">
          <h1 class="font-display text-[28px] sm:text-[32px] font-bold tracking-[-0.8px] text-[var(--m-ink)]">
            Billing &amp; Plans
          </h1>
          <p class="text-[15px] text-[var(--m-muted)]">
            Manage your subscription tier, upgrade with Razorpay, or inspect active quotas.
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
            class="pb-3 min-h-[42px] inline-flex items-center text-[14px] font-semibold border-b-2 border-[var(--m-cobalt)] text-[var(--m-ink)] -mb-px whitespace-nowrap"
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

        <!-- Current Active Plan Card -->
        <div class="bg-[var(--m-card)] rounded-[8px] border border-[var(--m-border)] p-6">
          <div class="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
            <div>
              <div class="flex items-center gap-2.5">
                <span class="text-xs font-medium text-[var(--m-muted)]">Current Plan</span>
                <span class="inline-flex items-center px-2 py-0.5 rounded-[4px] text-xs font-semibold bg-[var(--m-tint-cobalt)] text-[var(--m-cobalt-text)]">
                  {{ currentPlan() }}
                </span>
              </div>
              <h2 class="font-display text-2xl font-bold text-[var(--m-ink)] mt-1">
                {{ planDisplayName(currentPlan()) }} Plan
              </h2>
              <p class="text-sm text-[var(--m-muted)] mt-1">
                {{ planDescription(currentPlan()) }}
              </p>
            </div>

            @if (currentPlan() !== 'FREE') {
              <button
                (click)="showDowngradeModal.set(true)"
                class="self-start sm:self-center min-h-[40px] px-4 py-2 text-xs font-semibold text-[var(--m-danger-text)] bg-[var(--m-tint-danger)] hover:opacity-90 rounded-[6px] border border-[var(--m-border-danger)] transition-opacity"
              >
                Downgrade to Free Tier
              </button>
            }
          </div>
        </div>

        <!-- Plan Comparison & Upgrade Grid -->
        <div class="grid grid-cols-1 md:grid-cols-3 border border-[var(--m-border)] rounded-[8px] overflow-visible divide-y md:divide-y-0 md:divide-x divide-[var(--m-border)] bg-[var(--m-card)] my-2">
          <!-- Free Tier -->
          <div class="p-7 flex flex-col justify-between">
            <div>
              <h3 class="font-display text-lg font-bold text-[var(--m-ink)]">Free</h3>
              <div class="mt-3 flex items-baseline gap-1">
                <span class="font-display text-3xl font-bold text-[var(--m-ink)]">₹0</span>
                <span class="text-xs text-[var(--m-muted)]">/ forever</span>
              </div>
              <p class="text-xs text-[var(--m-muted)] mt-2">Essential AI speech synthesis for testing.</p>

              <ul class="mt-6 space-y-3 text-xs text-[var(--m-ink)]">
                <li class="flex items-center gap-2">
                  <svg class="w-4 h-4 text-[var(--m-emerald-text)] shrink-0" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5" d="M5 13l4 4L19 7"/></svg>
                  <span><strong>100</strong> chars per synthesis request</span>
                </li>
                <li class="flex items-center gap-2">
                  <svg class="w-4 h-4 text-[var(--m-emerald-text)] shrink-0" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5" d="M5 13l4 4L19 7"/></svg>
                  <span><strong>3,000</strong> monthly character quota</span>
                </li>
                <li class="flex items-center gap-2">
                  <svg class="w-4 h-4 text-[var(--m-emerald-text)] shrink-0" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5" d="M5 13l4 4L19 7"/></svg>
                  <span>5 daily syntheses • Standard Polly</span>
                </li>
              </ul>
            </div>

            <div class="mt-8">
              @if (currentPlan() === 'FREE') {
                <div class="w-full py-2.5 px-4 text-center rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] text-[var(--m-muted)] text-xs font-semibold">
                  Current Active Plan
                </div>
              } @else {
                <button
                  (click)="showDowngradeModal.set(true)"
                  class="w-full min-h-[42px] py-2.5 px-4 text-center rounded-[6px] border border-[var(--m-border)] bg-[var(--m-control)] hover:bg-[var(--m-sheet)] text-[var(--m-ink)] text-xs font-semibold transition-colors"
                >
                  Downgrade to Free
                </button>
              }
            </div>
          </div>

          <!-- Pro Tier -->
          <div class="p-7 flex flex-col justify-between">
            <div>
              <div class="flex items-center justify-between">
                <h3 class="font-display text-lg font-bold text-[var(--m-ink)]">Pro</h3>
                <span class="px-2 py-0.5 rounded-[4px] text-[10px] font-semibold bg-[var(--m-tint-cobalt)] text-[var(--m-cobalt-text)]">CREATOR</span>
              </div>
              <div class="mt-3 flex items-baseline gap-1">
                <span class="font-display text-3xl font-bold text-[var(--m-ink)] tabular-nums">₹{{ proPrice() }}</span>
                <span class="text-xs text-[var(--m-muted)]">/ month</span>
              </div>
              <p class="text-xs text-[var(--m-muted)] mt-2">Enhanced limits, Neural AI voices, and STT.</p>

              <ul class="mt-6 space-y-3 text-xs text-[var(--m-ink)]">
                <li class="flex items-center gap-2">
                  <svg class="w-4 h-4 text-[var(--m-emerald-text)] shrink-0" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5" d="M5 13l4 4L19 7"/></svg>
                  <span><strong>200</strong> chars per synthesis request</span>
                </li>
                <li class="flex items-center gap-2">
                  <svg class="w-4 h-4 text-[var(--m-emerald-text)] shrink-0" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5" d="M5 13l4 4L19 7"/></svg>
                  <span><strong>5,000</strong> monthly character quota</span>
                </li>
                <li class="flex items-center gap-2">
                  <svg class="w-4 h-4 text-[var(--m-emerald-text)] shrink-0" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5" d="M5 13l4 4L19 7"/></svg>
                  <span>Neural Polly AI Voices • File STT</span>
                </li>
              </ul>
            </div>

            <div class="mt-8">
              @if (currentPlan() === 'PRO') {
                <div class="w-full py-2.5 px-4 text-center rounded-[6px] bg-[var(--m-tint-cobalt)] text-[var(--m-cobalt-text)] text-xs font-semibold border border-[var(--m-border-cobalt)]">
                  Current Active Plan
                </div>
              } @else if (currentPlan() === 'PRO_PLUS') {
                <button
                  (click)="upgradeTo('PRO', proPrice())"
                  class="w-full min-h-[42px] py-2.5 px-4 text-center rounded-[6px] border border-[var(--m-border)] bg-[var(--m-control)] hover:bg-[var(--m-sheet)] text-[var(--m-ink)] text-xs font-semibold transition-colors"
                >
                  Downgrade to Pro
                </button>
              } @else {
                <button
                  (click)="upgradeTo('PRO', proPrice())"
                  class="w-full min-h-[42px] py-2.5 px-4 text-center rounded-[6px] bg-[var(--m-cobalt)] hover:bg-[var(--m-cobalt-hover)] text-white text-xs font-semibold transition-colors"
                >
                  Upgrade to Pro • ₹{{ proPrice() }}
                </button>
              }
            </div>
          </div>

          <!-- Pro Plus Tier (Protruding Connected Card) -->
          <div class="p-7 md:-my-2 md:py-9 bg-[var(--m-proplus)] border-2 border-[#0F52BA] rounded-[8px] shadow-[var(--shadow-surface)] z-10 flex flex-col justify-between">
            <div>
              <div class="flex items-center justify-between gap-2">
                <h3 class="font-display text-lg font-bold text-[var(--m-ink)]">Pro Plus</h3>
                <span class="px-2 py-0.5 rounded-[4px] text-[10px] font-semibold bg-[var(--m-cobalt)] text-white">
                  MOST POPULAR
                </span>
              </div>
              <div class="mt-3 flex items-baseline gap-1">
                <span class="font-display text-3xl font-bold text-[var(--m-ink)] tabular-nums">₹{{ proPlusPrice() }}</span>
                <span class="text-xs text-[var(--m-muted)]">/ month</span>
              </div>
              <p class="text-xs text-[var(--m-muted)] mt-2">ElevenLabs Indian AI voices &amp; Live Mic STT.</p>

              <ul class="mt-6 space-y-3 text-xs text-[var(--m-ink)]">
                <li class="flex items-center gap-2">
                  <svg class="w-4 h-4 text-[var(--m-emerald-text)] shrink-0" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5" d="M5 13l4 4L19 7"/></svg>
                  <span><strong>500</strong> chars per synthesis request</span>
                </li>
                <li class="flex items-center gap-2">
                  <svg class="w-4 h-4 text-[var(--m-emerald-text)] shrink-0" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5" d="M5 13l4 4L19 7"/></svg>
                  <span><strong>10,000</strong> monthly character quota</span>
                </li>
                <li class="flex items-center gap-2">
                  <svg class="w-4 h-4 text-[var(--m-emerald-text)] shrink-0" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5" d="M5 13l4 4L19 7"/></svg>
                  <span>ElevenLabs &amp; Indian Voices • Live Mic STT</span>
                </li>
              </ul>
            </div>

            <div class="mt-8">
              @if (currentPlan() === 'PRO_PLUS') {
                <div class="w-full py-2.5 px-4 text-center rounded-[6px] bg-[var(--m-tint-emerald)] text-[var(--m-emerald-text)] text-xs font-semibold border border-[var(--m-border)]">
                  Current Active Plan
                </div>
              } @else {
                <button
                  (click)="upgradeTo('PRO_PLUS', proPlusPrice())"
                  class="w-full min-h-[42px] py-2.5 px-4 text-center rounded-[6px] bg-[var(--m-cobalt)] hover:bg-[var(--m-cobalt-hover)] text-white text-xs font-semibold transition-colors"
                >
                  Upgrade to Pro Plus • ₹{{ proPlusPrice() }}
                </button>
              }
            </div>
          </div>
        </div>

        <!-- Trust & Security Banner -->
        <div class="p-4 bg-[var(--m-card)] rounded-[8px] border border-[var(--m-border)] flex flex-col sm:flex-row items-center justify-between gap-3 text-xs text-[var(--m-muted)]">
          <div class="flex items-center gap-2">
            <svg class="w-4 h-4 text-[var(--m-emerald-text)] shrink-0" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9 12l2 2 4-4m5.618-4.016A11.955 11.955 0 0112 2.944a11.955 11.955 0 01-8.618 3.04A12.02 12.02 0 003 9c0 5.591 3.824 10.29 9 11.622 5.176-1.332 9-6.03 9-11.622 0-1.042-.133-2.052-.382-3.016z"/></svg>
            <span>Secured by 256-Bit SSL Encryption via Razorpay Payment Gateway</span>
          </div>
          <div class="flex items-center gap-3 font-semibold text-[var(--m-ink)]">
            <span>UPI</span>
            <span>•</span>
            <span>Credit/Debit Cards</span>
            <span>•</span>
            <span>Net Banking</span>
          </div>
        </div>
      </div>

      <!-- Downgrade Confirmation Modal -->
      @if (showDowngradeModal()) {
        <app-confirm-modal
          title="Downgrade to Free Tier?"
          message="Are you sure you want to downgrade? You will lose access to neural voices and Indian regional voices at the end of the current billing cycle."
          confirmText="Yes, Downgrade"
          cancelText="Keep Plan"
          [isDanger]="true"
          (confirm)="executeDowngrade()"
          (cancelled)="showDowngradeModal.set(false)"
        ></app-confirm-modal>
      }
    </div>
  `
})
export class ManagePlanComponent implements OnInit {
  private authService = inject(AuthService);
  private razorpayService = inject(RazorpayService);
  private featureFlags = inject(FeatureFlagService);
  private toast = inject(ToastService);
  private router = inject(Router);
  private route = inject(ActivatedRoute);

  currentPlan = computed(() => this.authService.currentPlanType());
  proPrice = signal<number>(1);
  proPlusPrice = signal<number>(2);
  showDowngradeModal = signal<boolean>(false);
  isSubmitting = signal<boolean>(false);

  async ngOnInit(): Promise<void> {
    await this.loadPricing();
    // Auto-trigger payment if iOS redirected with ?plan= query param
    const planParam = this.route.snapshot.queryParams['plan'] || '';
    if (planParam) {
      await this.handlePlanFromQueryParam(planParam);
    }
  }

  /**
   * Handles the ?plan= query param passed from the iOS app's "Manage on Web" redirect.
   * Automatically initiates the correct upgrade or downgrade flow so the user
   * doesn't have to manually tap again after login.
   */
  private async handlePlanFromQueryParam(plan: string): Promise<void> {
    const normalized = plan.toUpperCase();
    if (normalized === 'PRO') {
      await this.upgradeTo('PRO', this.proPrice());
    } else if (normalized === 'PRO_PLUS') {
      await this.upgradeTo('PRO_PLUS', this.proPlusPrice());
    } else if (normalized === 'FREE') {
      // Show downgrade confirmation modal instead of immediately downgrading
      this.showDowngradeModal.set(true);
    }
  }

  private async loadPricing(): Promise<void> {
    try {
      const pro = await this.featureFlags.getLiveNumber('PRO_PLAN_PRICE_INR', 1);
      const proPlus = await this.featureFlags.getLiveNumber('PRO_PLUS_PLAN_PRICE_INR', 2);
      this.proPrice.set(pro);
      this.proPlusPrice.set(proPlus);
    } catch {
      this.proPrice.set(1);
      this.proPlusPrice.set(2);
    }
  }


  planDisplayName(plan: string): string {
    switch (plan) {
      case 'PRO': return 'Pro';
      case 'PRO_PLUS': return 'Pro Plus';
      case 'ENTERPRISE': return 'Enterprise';
      default: return 'Free';
    }
  }

  planDescription(plan: string): string {
    switch (plan) {
      case 'PRO': return 'Includes Neural Polly voices and 5,000 monthly character quota.';
      case 'PRO_PLUS': return 'Includes ElevenLabs & Sarvam Indian regional AI voices and 10,000 monthly quota.';
      case 'ENTERPRISE': return 'Custom limits, dedicated SLA, and priority API access.';
      default: return 'Standard voices with 3,000 characters per month quota.';
    }
  }

  async upgradeTo(plan: string, amount: number): Promise<void> {
    await this.razorpayService.initiatePayment(plan, amount);
  }

  async executeDowngrade(): Promise<void> {
    this.showDowngradeModal.set(false);
    this.isSubmitting.set(true);
    try {
      await firstValueFrom(this.razorpayService.downgradeToFree());
      await firstValueFrom(this.authService.refreshStatus());
      this.toast.show('Plan successfully downgraded to Free tier.', 'info');
    } catch {
      this.toast.show('Failed to downgrade plan. Please try again.', 'error');
    } finally {
      this.isSubmitting.set(false);
    }
  }
}
