import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext.jsx';
import MainLayout from '../../layouts/MainLayout.jsx';
import { accountsApi } from '../../api/accounts.js';
import { transactionsApi } from '../../api/transactions.js';
import LoadingSpinner from '../../components/ui/LoadingSpinner.jsx';
import Badge, { accountStatusBadge, transactionTypeBadge } from '../../components/ui/Badge.jsx';
import {
  TrendingUp, TrendingDown, CreditCard, ArrowLeftRight,
  BarChart3, Bot, Wallet, Clock
} from 'lucide-react';

import { formatCurrency } from '../../utils/currency.js';

function formatDate(ts) {
  if (!ts) return '—';
  const d = new Date(ts);
  return Number.isNaN(d.getTime())
    ? '—'
    : d.toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' });
}

function QuickAction({ to, icon: Icon, label, color = 'blue' }) {
  const colors = {
    blue: 'from-blue-600/20 to-blue-500/10 border-blue-500/30 text-blue-400 hover:bg-blue-500/20',
    emerald: 'from-emerald-600/20 to-emerald-500/10 border-emerald-500/30 text-emerald-400 hover:bg-emerald-500/20',
    violet: 'from-violet-600/20 to-violet-500/10 border-violet-500/30 text-violet-400 hover:bg-violet-500/20',
    cyan: 'from-cyan-600/20 to-cyan-500/10 border-cyan-500/30 text-cyan-400 hover:bg-cyan-500/20',
  };
  return (
    <Link
      to={to}
      className={`glass-card flex flex-col items-center gap-2 p-4 border bg-gradient-to-br transition-all duration-200 hover:scale-105 ${colors[color]}`}
    >
      <Icon className="w-6 h-6" />
      <span className="text-xs font-medium">{label}</span>
    </Link>
  );
}

export default function DashboardPage() {
  const { user } = useAuth();
  const [accounts, setAccounts] = useState([]);
  const [transactions, setTransactions] = useState([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    async function load() {
      setLoading(true);
      try {
        const [accs, txns] = await Promise.all([
          accountsApi.getMyAccounts(),
          transactionsApi.getMyHistory(0, 5),
        ]);
        setAccounts(accs || []);
        setTransactions(txns?.content || []);
      } catch {
        // silently handle
      } finally {
        setLoading(false);
      }
    }
    load();
  }, []);

  const totalBalance = accounts.reduce((sum, a) => sum + (parseFloat(a.balance) || 0), 0);

  return (
    <MainLayout>
      <div className="space-y-6 animate-fade-in">
        {/* Greeting */}
        <div>
          <h1 className="text-2xl font-bold text-white">
            Welcome back, <span className="gradient-text">{user?.fullName?.split(' ')[0] || 'there'}</span> 👋
          </h1>
          <p className="text-slate-400 mt-1 text-sm">Here&apos;s a snapshot of your finances.</p>
        </div>

        {/* Total balance hero */}
        <div className="relative rounded-2xl overflow-hidden bg-gradient-to-br from-blue-600 to-cyan-600 p-6 shadow-2xl shadow-blue-500/30">
          <div className="absolute top-0 right-0 w-64 h-64 bg-white/10 rounded-full -translate-y-1/2 translate-x-1/3 blur-2xl" />
          <div className="relative">
            <p className="text-blue-100 text-sm font-medium mb-1">Total Balance</p>
            {loading ? (
              <div className="h-10 w-40 bg-white/20 rounded-lg animate-pulse" />
            ) : (
              <p className="text-4xl font-bold text-white">{formatCurrency(totalBalance)}</p>
            )}
            <p className="text-blue-200 text-xs mt-2">{accounts.length} account{accounts.length !== 1 ? 's' : ''}</p>
          </div>
        </div>

        {/* Account cards */}
        {loading ? (
          <div className="flex items-center justify-center py-8">
            <LoadingSpinner size="lg" />
          </div>
        ) : accounts.length === 0 ? (
          <div className="glass-card p-6 text-center text-slate-400">
            <Wallet className="w-10 h-10 mx-auto mb-2 opacity-50" />
            <p className="text-sm">No accounts yet.</p>
            <Link to="/accounts" className="text-blue-400 hover:underline text-sm mt-1 inline-block">Open an account →</Link>
          </div>
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            {accounts.map((account) => (
              <div key={account.accountNumber} className="glass-card-hover p-5">
                <div className="flex items-start justify-between mb-3">
                  <div>
                    <p className="text-xs text-slate-400 uppercase tracking-wide">{account.accountType}</p>
                    <p className="text-slate-300 text-sm font-mono mt-0.5">{account.accountNumber}</p>
                  </div>
                  <Badge variant={accountStatusBadge(account.status)}>{account.status}</Badge>
                </div>
                <p className="text-2xl font-bold text-white">{formatCurrency(account.balance)}</p>
              </div>
            ))}
          </div>
        )}

        {/* Quick actions */}
        <div>
          <h2 className="text-sm font-semibold text-slate-400 uppercase tracking-wide mb-3">Quick Actions</h2>
          <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
            <QuickAction to="/transfers" icon={ArrowLeftRight} label="Transfer" color="blue" />
            <QuickAction to="/transactions" icon={Clock} label="History" color="emerald" />
            <QuickAction to="/analytics" icon={BarChart3} label="Analytics" color="violet" />
            <QuickAction to="/assistant" icon={Bot} label="AI Chat" color="cyan" />
          </div>
        </div>

        {/* Recent transactions */}
        <div>
          <div className="flex items-center justify-between mb-3">
            <h2 className="text-sm font-semibold text-slate-400 uppercase tracking-wide">Recent Transactions</h2>
            <Link to="/transactions" className="text-xs text-blue-400 hover:text-blue-300 transition-colors">
              View all →
            </Link>
          </div>
          <div className="glass-card overflow-hidden">
            {loading ? (
              <div className="flex items-center justify-center py-8">
                <LoadingSpinner />
              </div>
            ) : transactions.length === 0 ? (
              <div className="p-6 text-center text-slate-400 text-sm">No transactions yet.</div>
            ) : (
              <table className="data-table">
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
                    const isIncoming = tx.direction === 'INCOMING' || tx.transactionType === 'DEPOSIT' || tx.transactionType === 'TRANSFER_IN' || tx.transactionType === 'WELCOME_BONUS';
                    const badgeType = tx.transactionType === 'TRANSFER'
                      ? (isIncoming ? 'TRANSFER_IN' : 'TRANSFER_OUT')
                      : tx.transactionType;
                    return (
                      <tr key={tx.transactionId}>
                        <td><Badge variant={transactionTypeBadge(badgeType)}>{tx.transactionType?.replace('_', ' ')}</Badge></td>
                        <td className="max-w-[160px] truncate">{tx.description || '—'}</td>
                        <td className={`text-right font-mono font-semibold ${isIncoming ? 'text-emerald-400' : 'text-rose-400'}`}>
                          {isIncoming ? '+' : '-'}{formatCurrency(Math.abs(tx.amount))}
                        </td>
                        <td className="text-slate-400 text-xs">{formatDate(tx.createdAt ?? tx.transactionDate)}</td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            )}
          </div>
        </div>
      </div>
    </MainLayout>
  );
}
