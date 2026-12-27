/**
 * Converts backend plan enum values (e.g. PRO_PLUS, FREE) to human-readable UI labels.
 */
export function formatPlanName(plan: string | null | undefined): string {
  switch ((plan || 'FREE').toUpperCase()) {
    case 'FREE':
      return 'Basic';
    case 'PRO':
      return 'Pro';
    case 'PRO_PLUS':
      return 'Pro Plus';
    case 'ENTERPRISE':
      return 'Enterprise';
    default:
      return (plan || 'Basic')
        .toLowerCase()
        .replace(/_/g, ' ')
        .replace(/\b\w/g, (c) => c.toUpperCase());
  }
}
