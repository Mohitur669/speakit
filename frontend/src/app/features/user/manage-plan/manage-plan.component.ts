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

      <div class="max-w-[1440px] w-full mx-auto px-4 sm:px-8 lg:px-[72px] py-8 md:py-9 flex flex-col gap-[22px]">
        <!-- Header -->
        <div class="flex flex-col gap-[6px]">
          <h1 class="font-display text-[28px] sm:text-[32px] font-bold tracking-[-0.8px] text-[var(--m-ink)]">
            Billing and Plans
          </h1>
          <p class="text-[15px] text-[var(--m-muted)]">
            Manage your subscription tier, calculate proration quotes, or adjust billing preferences.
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
            class="pb-[12px] inline-flex items-center text-[14px] font-semibold border-b-2 border-[var(--m-cobalt)] text-[var(--m-ink)] -mb-px whitespace-nowrap"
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

        <!-- Current Active Plan Banner -->
        <div class="bg-[var(--m-card)] rounded-[6px] border border-[var(--m-border)] px-[24px] py-[20px]">
          <div class="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
            <div class="flex flex-col gap-[4px]">
              <span class="text-[12px] font-semibold text-[var(--m-cobalt-text)]">
                Current Active Plan
              </span>
              <h2 class="font-display text-[22px] font-bold text-[var(--m-ink)]">
                {{ planDisplayName(currentPlan()) }} ({{ currentPlanPriceLabel() }})
              </h2>
              <p class="text-[13px] text-[var(--m-muted)]">
                {{ planDescription(currentPlan()) }}
              </p>
            </div>

            @if (currentPlan() !== 'FREE') {
              <div class="flex flex-wrap items-center gap-[10px] shrink-0">
                <button
                  type="button"
                  (click)="showDowngradeModal.set(true)"
                  class="h-[38px] px-[18px] rounded-[6px] bg-[var(--m-card)] hover:bg-[var(--m-control)] border border-[var(--m-border)] text-[13px] font-medium text-[var(--m-ink)] transition-colors cursor-pointer"
                >
                  Downgrade to Free
                </button>
                <button
                  type="button"
                  (click)="showCancelModal.set(true)"
                  class="h-[38px] px-[14px] rounded-[6px] bg-[var(--m-tint-danger)] border border-[var(--m-border-danger)] text-[13px] font-semibold text-[var(--m-danger-text)] hover:opacity-90 transition-opacity cursor-pointer"
                >
                  Cancel Subscription
                </button>
              </div>
            }
          </div>
        </div>

        <!-- 4-Column Billing Pricing Ledger -->
        <div class="bg-[var(--m-card)] border border-[var(--m-border)] rounded-[6px] grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 items-stretch">
          <!-- Basic (Free) Tier -->
          <div class="p-[24px] flex flex-col justify-between min-h-[304px] border-b lg:border-b-0 md:border-r border-[var(--m-border)]">
            <div class="flex flex-col gap-[8px]">
              <h3 class="text-[14px] font-semibold text-[var(--m-muted)]">Basic</h3>
              <div class="font-display text-[32px] font-bold text-[var(--m-ink)] leading-tight">
                Free
              </div>
              <ul class="pt-[6px] flex flex-col gap-[8px] text-[13px] text-[var(--m-muted)] leading-[18px]">
                <li class="flex items-center gap-[8px]">
                  <span class="w-[5px] h-[5px] rounded-full bg-[var(--m-muted)] shrink-0"></span>
                  <span>300 characters per request</span>
                </li>
                <li class="flex items-center gap-[8px]">
                  <span class="w-[5px] h-[5px] rounded-full bg-[var(--m-muted)] shrink-0"></span>
                  <span>3 daily studio syntheses</span>
                </li>
                <li class="flex items-center gap-[8px]">
                  <span class="w-[5px] h-[5px] rounded-full bg-[var(--m-muted)] shrink-0"></span>
                  <span>Standard neural voices</span>
                </li>
                <li class="flex items-center gap-[8px]">
                  <span class="w-[5px] h-[5px] rounded-full bg-[var(--m-muted)] shrink-0"></span>
                  <span>MP3 browser playback</span>
                </li>
              </ul>
            </div>

            <div class="mt-6">
              @if (currentPlan() === 'FREE') {
                <div class="w-full h-[38px] flex items-center justify-center rounded-[6px] bg-[var(--m-card)] border border-[var(--m-border)] text-[var(--m-muted)] text-[13px] font-semibold">
                  Current Active Plan
                </div>
              } @else {
                <button
                  type="button"
                  (click)="showDowngradeModal.set(true)"
                  class="w-full h-[38px] flex items-center justify-center rounded-[6px] bg-[var(--m-card)] hover:bg-[var(--m-control)] border border-[var(--m-border)] text-[var(--m-ink)] text-[13px] font-semibold transition-colors cursor-pointer"
                >
                  Start Free
                </button>
              }
            </div>
          </div>

          <!-- Pro Tier -->
          <div class="p-[24px] flex flex-col justify-between min-h-[304px] border-b lg:border-b-0 lg:border-r border-[var(--m-border)]">
            <div class="flex flex-col gap-[8px]">
              <h3 class="text-[14px] font-semibold text-[var(--m-muted)]">Pro</h3>
              <div class="font-display text-[32px] font-bold text-[var(--m-ink)] leading-tight tabular-nums">
                ₹{{ proPrice() }} / mo
              </div>
              <ul class="pt-[6px] flex flex-col gap-[8px] text-[13px] text-[var(--m-muted)] leading-[18px]">
                <li class="flex items-center gap-[8px]">
                  <span class="w-[5px] h-[5px] rounded-full bg-[var(--m-cobalt)] shrink-0"></span>
                  <span>5,000 characters per request</span>
                </li>
                <li class="flex items-center gap-[8px]">
                  <span class="w-[5px] h-[5px] rounded-full bg-[var(--m-cobalt)] shrink-0"></span>
                  <span>Indian Regional Voice engine</span>
                </li>
                <li class="flex items-center gap-[8px]">
                  <span class="w-[5px] h-[5px] rounded-full bg-[var(--m-cobalt)] shrink-0"></span>
                  <span>Audio Noise Isolation tool</span>
                </li>
                <li class="flex items-center gap-[8px]">
                  <span class="w-[5px] h-[5px] rounded-full bg-[var(--m-cobalt)] shrink-0"></span>
                  <span>File upload STT transcription</span>
                </li>
              </ul>
            </div>

            <div class="mt-6">
              @if (currentPlan() === 'PRO') {
                <div class="w-full h-[38px] flex items-center justify-center rounded-[6px] bg-[var(--m-tint-cobalt)] border border-[var(--m-border-cobalt)] text-[var(--m-cobalt-text)] text-[13px] font-semibold">
                  Current Active Plan
                </div>
              } @else if (currentPlan() === 'PRO_PLUS') {
                <button
                  type="button"
                  (click)="upgradeTo('PRO', proPrice())"
                  class="w-full h-[38px] flex items-center justify-center rounded-[6px] bg-[var(--m-card)] hover:bg-[var(--m-control)] border border-[var(--m-border)] text-[var(--m-ink)] text-[13px] font-semibold transition-colors cursor-pointer"
                >
                  Downgrade to Pro
                </button>
              } @else {
                <button
                  type="button"
                  (click)="upgradeTo('PRO', proPrice())"
                  class="w-full h-[38px] flex items-center justify-center rounded-[6px] bg-[var(--m-card)] hover:bg-[var(--m-control)] border border-[var(--m-border)] text-[var(--m-ink)] text-[13px] font-semibold transition-colors cursor-pointer"
                >
                  Select Pro
                </button>
              }
            </div>
          </div>

          <!-- Pro Plus Tier (Recommended) -->
          <div class="px-[23px] py-[24px] flex flex-col justify-between min-h-[304px] bg-[var(--m-proplus)] border-[1.5px] border-t-[3px] border-[var(--m-border-cobalt)] rounded-[6px] shadow-[0px_2px_8px_0px_rgba(11,14,20,0.07),0px_12px_28px_0px_rgba(21,94,239,0.14)] z-10">
            <div class="flex flex-col gap-[8px]">
              <div class="flex items-center justify-between gap-2">
                <h3 class="text-[14px] font-semibold text-[var(--m-cobalt-text)]">Pro Plus</h3>
                <span class="px-[8px] py-[3px] rounded-[4px] text-[11px] font-semibold bg-[var(--m-cobalt)] text-white">
                  Recommended
                </span>
              </div>
              <div class="font-display text-[32px] font-bold text-[var(--m-ink)] leading-tight tabular-nums">
                ₹{{ proPlusPrice() }} / mo
              </div>
              <ul class="pt-[6px] flex flex-col gap-[8px] text-[13px] font-medium text-[var(--m-ink)] leading-[18px]">
                <li class="flex items-center gap-[8px]">
                  <span class="w-[5px] h-[5px] rounded-full bg-[var(--m-cobalt)] shrink-0"></span>
                  <span>20,000 characters per request</span>
                </li>
                <li class="flex items-center gap-[8px]">
                  <span class="w-[5px] h-[5px] rounded-full bg-[var(--m-cobalt)] shrink-0"></span>
                  <span>International Neural + Regional</span>
                </li>
                <li class="flex items-center gap-[8px]">
                  <span class="w-[5px] h-[5px] rounded-full bg-[var(--m-cobalt)] shrink-0"></span>
                  <span>Live STT + Voice Changer + SFX</span>
                </li>
                <li class="flex items-center gap-[8px]">
                  <span class="w-[5px] h-[5px] rounded-full bg-[var(--m-cobalt)] shrink-0"></span>
                  <span>Long-form PDF Audiobooks</span>
                </li>
              </ul>
            </div>

            <div class="mt-6">
              @if (currentPlan() === 'PRO_PLUS') {
                <div class="w-full h-[38px] flex items-center justify-center rounded-[6px] bg-[var(--m-tint-emerald)] border border-[var(--m-border)] text-[var(--m-emerald-text)] text-[13px] font-semibold">
                  Current Active Plan
                </div>
              } @else {
                <button
                  type="button"
                  (click)="upgradeTo('PRO_PLUS', proPlusPrice())"
                  class="w-full h-[38px] flex items-center justify-center rounded-[6px] bg-[var(--m-cobalt)] hover:bg-[var(--m-cobalt-hover)] text-white text-[13px] font-semibold transition-colors cursor-pointer"
                >
                  Upgrade to Pro Plus
                </button>
              }
            </div>
          </div>

          <!-- Enterprise Tier -->
          <div class="p-[24px] flex flex-col justify-between min-h-[304px] border-t md:border-t-0 md:border-l lg:border-l-0 border-[var(--m-border)]">
            <div class="flex flex-col gap-[8px]">
              <h3 class="text-[14px] font-semibold text-[var(--m-muted)]">Enterprise</h3>
              <div class="font-display text-[32px] font-bold text-[var(--m-ink)] leading-tight">
                Custom
              </div>
              <ul class="pt-[6px] flex flex-col gap-[8px] text-[13px] text-[var(--m-muted)] leading-[18px]">
                <li class="flex items-center gap-[8px]">
                  <span class="w-[5px] h-[5px] rounded-full bg-[var(--m-muted)] shrink-0"></span>
                  <span>Custom monthly character quotas</span>
                </li>
                <li class="flex items-center gap-[8px]">
                  <span class="w-[5px] h-[5px] rounded-full bg-[var(--m-muted)] shrink-0"></span>
                  <span>Dedicated account and SLA</span>
                </li>
                <li class="flex items-center gap-[8px]">
                  <span class="w-[5px] h-[5px] rounded-full bg-[var(--m-muted)] shrink-0"></span>
                  <span>Multi-seat team governance</span>
                </li>
                <li class="flex items-center gap-[8px]">
                  <span class="w-[5px] h-[5px] rounded-full bg-[var(--m-muted)] shrink-0"></span>
                  <span>Direct API integration</span>
                </li>
              </ul>
            </div>

            <div class="mt-6">
              <a
                routerLink="/contact"
                class="w-full h-[38px] flex items-center justify-center rounded-[6px] bg-[var(--m-card)] hover:bg-[var(--m-control)] border border-[var(--m-border)] text-[var(--m-ink)] text-[13px] font-semibold transition-colors"
              >
                Contact Sales
              </a>
            </div>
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

      <!-- Cancel Subscription Confirmation Modal -->
      @if (showCancelModal()) {
        <app-confirm-modal
          title="Cancel Subscription?"
          message="Are you sure you want to cancel your active subscription? Your plan will remain active until the end of the current billing period."
          confirmText="Yes, Cancel Subscription"
          cancelText="Keep Subscription"
          [isDanger]="true"
          (confirm)="executeCancelSubscription()"
          (cancelled)="showCancelModal.set(false)"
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
  showCancelModal = signal<boolean>(false);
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

  currentPlanPriceLabel(): string {
    switch (this.currentPlan()) {
      case 'PRO': return `₹${this.proPrice()} / month`;
      case 'PRO_PLUS': return `₹${this.proPlusPrice()} / month`;
      case 'ENTERPRISE': return 'Custom';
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

  async executeCancelSubscription(): Promise<void> {
    this.showCancelModal.set(false);
    this.isSubmitting.set(true);
    try {
      await firstValueFrom(this.razorpayService.cancelSubscription());
      await firstValueFrom(this.authService.refreshStatus());
      this.toast.show('Subscription cancelled successfully.', 'info');
    } catch {
      this.toast.show('Failed to cancel subscription. Please try again.', 'error');
    } finally {
      this.isSubmitting.set(false);
    }
  }
}
