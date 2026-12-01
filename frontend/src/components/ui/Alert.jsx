/**
 * Alert – coloured message box for feedback (error, success, info, warning).
 */
import { AlertCircle, CheckCircle2, Info, AlertTriangle, X } from 'lucide-react';

const CONFIG = {
  error:   { icon: AlertCircle,    classes: 'bg-rose-500/15 border-rose-500/30 text-rose-400' },
  success: { icon: CheckCircle2,   classes: 'bg-emerald-500/15 border-emerald-500/30 text-emerald-400' },
  info:    { icon: Info,           classes: 'bg-blue-500/15 border-blue-500/30 text-blue-400' },
  warning: { icon: AlertTriangle,  classes: 'bg-amber-500/15 border-amber-500/30 text-amber-400' },
};

export default function Alert({ type = 'info', message, onClose, className = '' }) {
  if (!message) return null;
  const { icon: Icon, classes } = CONFIG[type] || CONFIG.info;

  return (
    <div className={`flex items-start gap-3 rounded-xl border p-4 text-sm ${classes} ${className}`}
         role="alert">
      <Icon className="w-4 h-4 mt-0.5 shrink-0" />
      <span className="flex-1">{message}</span>
      {onClose && (
        <button onClick={onClose} className="shrink-0 opacity-70 hover:opacity-100">
          <X className="w-4 h-4" />
        </button>
      )}
    </div>
  );
}
