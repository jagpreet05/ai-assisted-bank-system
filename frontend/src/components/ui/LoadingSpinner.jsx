/**
 * LoadingSpinner – animated circular spinner.
 * size: 'sm' | 'md' | 'lg'
 */
export default function LoadingSpinner({ size = 'md', className = '' }) {
  const sizes = {
    sm: 'w-4 h-4',
    md: 'w-8 h-8',
    lg: 'w-12 h-12',
  };
  return (
    <div
      className={`spinner ${sizes[size]} text-blue-400 ${className}`}
      role="status"
      aria-label="Loading"
    />
  );
}
