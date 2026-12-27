export interface AuthResponse {
  token: string;
  username: string;
  email: string;
  phoneNumber: string;
  planType: string;
  subscriptionStatus?: string;
  planExpiry?: string | number[] | null;
  sessionVersion: number;
  sessionDurationMs: number;
  idleTimeoutMs: number;
  pendingEmail?: string;
  emailVerified: boolean;
  fullName?: string | null;
  avatarUrl?: string | null;
  avatarDailyLimit?: number | null;
  avatarChangeCount?: number | null;
}

export interface AvatarResponse {
  avatarUrl: string | null;
  storageKey?: string | null;
  action?: string | null;
  dailyLimit: number;
  remainingChangesToday: number;
  updatedAt?: string | null;
}

/**
 * Resolves the effective subscription plan, falling back to 'FREE' whenever a paid
 * plan is inactive/expired based on subscriptionStatus or planExpiry.
 */
export function resolveEffectivePlanType(
  planType: string | null | undefined,
  subscriptionStatus?: string | null,
  planExpiry?: string | number[] | null
): string {
  const normalizedPlan = (planType || 'FREE').trim().toUpperCase();
  if (!normalizedPlan || normalizedPlan === 'FREE') {
    return 'FREE';
  }

  if (subscriptionStatus != null && subscriptionStatus.trim() !== '') {
    const normalizedStatus = subscriptionStatus.trim().toUpperCase();
    if (normalizedStatus !== 'ACTIVE' && normalizedStatus !== 'TRIAL') {
      return 'FREE';
    }
  }

  if (planExpiry != null) {
    let expiryMs = Number.NaN;
    if (Array.isArray(planExpiry) && planExpiry.length >= 3) {
      const [y, m, d, hh = 0, mm = 0, ss = 0] = planExpiry;
      expiryMs = new Date(y, m - 1, d, hh, mm, ss).getTime();
    } else if (typeof planExpiry === 'string' && planExpiry.trim() !== '') {
      expiryMs = Date.parse(planExpiry.trim());
    }
    if (!Number.isNaN(expiryMs) && expiryMs <= Date.now()) {
      return 'FREE';
    }
  }

  return normalizedPlan;
}

export interface LoginCredentials {
  username: string;
  password: string;
}

export interface RegisterCredentials {
  username: string;
  email: string;
  phoneNumber: string;
  password: string;
}

export interface ResetPasswordCredentials {
  email: string;
  otp: string;
  newPassword?: string;
}


