/**
 * Badge – coloured pill for status labels.
 */
export default function Badge({ children, variant = 'gray' }) {
  const variants = {
    green:  'badge-green',
    yellow: 'badge-yellow',
    red:    'badge-red',
    blue:   'badge-blue',
    gray:   'badge-gray',
  };
  return <span className={variants[variant] || 'badge-gray'}>{children}</span>;
}

/**
 * Returns appropriate Badge variant for onboarding status values.
 */
export function onboardingBadge(status) {
  const map = { PENDING: 'yellow', APPROVED: 'green', REJECTED: 'red' };
  return map[status] || 'gray';
}

/**
 * Returns appropriate Badge variant for account status.
 */
export function accountStatusBadge(status) {
  const map = { ACTIVE: 'green', INACTIVE: 'gray', SUSPENDED: 'red' };
  return map[status] || 'gray';
}

/**
 * Returns appropriate Badge variant for transaction type.
 */
export function transactionTypeBadge(type) {
  const map = {
    DEPOSIT: 'green',
    TRANSFER_IN: 'blue',
    TRANSFER_OUT: 'red',
    WELCOME_BONUS: 'green',
  };
  return map[type] || 'gray';
}
