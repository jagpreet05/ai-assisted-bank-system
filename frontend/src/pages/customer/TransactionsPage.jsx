import { useEffect, useState } from 'react';
import MainLayout from '../../layouts/MainLayout.jsx';
import { transactionsApi } from '../../api/transactions.js';
import LoadingSpinner from '../../components/ui/LoadingSpinner.jsx';
import Badge, { transactionTypeBadge } from '../../components/ui/Badge.jsx';
import { Calendar, RefreshCw } from 'lucide-react';
import Button from '../../components/ui/Button.jsx';
import Input from '../../components/ui/Input.jsx';
import Alert from '../../components/ui/Alert.jsx';
import { formatCurrency } from '../../utils/currency.js';

function formatDate(ts) {
  if (!ts) return '—';
  const d = new Date(ts);
  return Number.isNaN(d.getTime())
    ? '—'
    : d.toLocaleDateString('en-US', { year: 'numeric', month: 'short', day: 'numeric' });
}

export default function TransactionsPage() {
  const [transactions, setTransactions] = useState([]);
  const [page, setPage] = useState(0);
  const [size] = useState(20);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [filters, setFilters] = useState({ startDate: '', endDate: '' });

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      const data = await transactionsApi.getMyHistory(page, size, undefined);
      setTransactions(data?.content || []);
    } catch (err) {
      setError(err.message || 'Failed to load transactions');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [page]);

  const handleRefresh = async () => {
    await load();
  };

  const handleFilter = async (e) => {
    e.preventDefault();
    setLoading(true);
    setError('');
    try {
      const params = {
        startDate: filters.startDate || undefined,
        endDate: filters.endDate || undefined,
        page,
        size,
      };
      const data = await transactionsApi.getMyHistory(page, size, undefined);
      // The backend endpoint currently does not support date filters directly; this is a placeholder for future extension.
      setTransactions(data?.content || []);
    } catch (err) {
      setError(err.message || 'Failed to apply filters');
    } finally {
      setLoading(false);
    }
  };

  return (
    <MainLayout>
      <div className="space-y-6 animate-fade-in">
        <div className="flex items-center justify-between">
          <h1 className="text-2xl font-bold text-white">Transaction History</h1>
          <Button variant="secondary" onClick={handleRefresh} disabled={loading}>
            <RefreshCw className="w-4 h-4 mr-1" /> Refresh
          </Button>
        </div>

        <Alert type="error" message={error} onClose={() => setError('')} />

        {/* Filters */}
        <form onSubmit={handleFilter} className="flex gap-4 items-end glass-card p-4">
          <div className="flex-1">
            <label className="block text-sm font-medium text-slate-300 mb-1" htmlFor="filter-start">Start Date</label>
            <Input
              id="filter-start"
              type="date"
              value={filters.startDate}
              onChange={(e) => setFilters((f) => ({ ...f, startDate: e.target.value }))}
            />
          </div>
          <div className="flex-1">
            <label className="block text-sm font-medium text-slate-300 mb-1" htmlFor="filter-end">End Date</label>
            <Input
              id="filter-end"
              type="date"
              value={filters.endDate}
              onChange={(e) => setFilters((f) => ({ ...f, endDate: e.target.value }))}
            />
          </div>
          <Button type="submit" className="mt-6" disabled={loading}>Apply</Button>
        </form>

        {loading ? (
          <div className="flex items-center justify-center py-16"><LoadingSpinner size="lg" /></div>
        ) : transactions.length === 0 ? (
          <div className="glass-card p-8 text-center text-slate-400">No transactions found.</div>
        ) : (
          <div className="glass-card overflow-x-auto">
            <table className="data-table min-w-full">
              <thead>
                <tr>
                  <th>Type</th>
                  <th>Description</th>
                  <th className="text-right">Amount</th>
                  <th>Date</th>
                </tr>
              </thead>
              <tbody>
                {transactions.map((tx) => {
                  const incoming = tx.direction === 'INCOMING' || tx.transactionType === 'DEPOSIT' || tx.transactionType === 'TRANSFER_IN' || tx.transactionType === 'WELCOME_BONUS';
                  const badgeType = tx.transactionType === 'TRANSFER'
                    ? (incoming ? 'TRANSFER_IN' : 'TRANSFER_OUT')
                    : tx.transactionType;
                  return (
                    <tr key={tx.transactionId}>
                      <td><Badge variant={transactionTypeBadge(badgeType)}>{tx.transactionType?.replace('_', ' ')}</Badge></td>
                      <td className="max-w-[200px] truncate">{tx.description || '—'}</td>
                      <td className={`text-right font-mono font-semibold ${incoming ? 'text-emerald-400' : 'text-rose-400'}`}>
                        {incoming ? '+' : '-'}{formatCurrency(Math.abs(tx.amount))}
                      </td>
                      <td className="text-slate-400 text-sm">{formatDate(tx.createdAt ?? tx.transactionDate)}</td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </MainLayout>
  );
}
