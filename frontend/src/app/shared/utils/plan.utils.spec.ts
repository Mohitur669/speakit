import { formatPlanName } from './plan.utils';

describe('formatPlanName', () => {
  it('formats backend plan enums into human-readable UI labels', () => {
    expect(formatPlanName('FREE')).toBe('Basic');
    expect(formatPlanName('PRO')).toBe('Pro');
    expect(formatPlanName('PRO_PLUS')).toBe('Pro Plus');
    expect(formatPlanName('ENTERPRISE')).toBe('Enterprise');
    expect(formatPlanName(null)).toBe('Basic');
  });
});
