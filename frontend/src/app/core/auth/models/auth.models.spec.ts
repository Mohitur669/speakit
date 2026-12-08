import { resolveEffectivePlanType } from './auth.models';

describe('resolveEffectivePlanType', () => {
  it('returns active paid plan when status is ACTIVE and expiry is in the future', () => {
    const future = new Date(Date.now() + 86_400_000).toISOString();
    expect(resolveEffectivePlanType('PRO_PLUS', 'ACTIVE', future)).toBe('PRO_PLUS');
  });

  it('falls back to FREE when planExpiry is in the past', () => {
    const past = new Date(Date.now() - 60_000).toISOString();
    expect(resolveEffectivePlanType('PRO_PLUS', 'ACTIVE', past)).toBe('FREE');
  });

  it('falls back to FREE when subscriptionStatus is EXPIRED, SUSPENDED, or CANCELLED', () => {
    const future = new Date(Date.now() + 86_400_000).toISOString();
    expect(resolveEffectivePlanType('PRO', 'EXPIRED', future)).toBe('FREE');
    expect(resolveEffectivePlanType('PRO', 'SUSPENDED', future)).toBe('FREE');
    expect(resolveEffectivePlanType('PRO_PLUS', 'CANCELLED', future)).toBe('FREE');
    expect(resolveEffectivePlanType('PRO', 'PAST_DUE', future)).toBe('FREE');
  });

  it('handles LocalDateTime array format from backend JSON serialization', () => {
    expect(resolveEffectivePlanType('PRO', 'ACTIVE', [2020, 1, 1, 0, 0, 0])).toBe('FREE');
    expect(resolveEffectivePlanType('PRO', 'ACTIVE', [2099, 1, 1, 0, 0, 0])).toBe('PRO');
  });
});
