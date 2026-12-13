import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import MainLayout from '../../layouts/MainLayout.jsx';
import { customersApi } from '../../api/customers.js';
import { accountsApi } from '../../api/accounts.js';
import LoadingSpinner from '../../components/ui/LoadingSpinner.jsx';
import Badge from '../../components/ui/Badge.jsx';
import Button from '../../components/ui/Button.jsx';
import Input from '../../components/ui/Input.jsx';
import Alert from '../../components/ui/Alert.jsx';
import { formatCurrency } from '../../utils/currency.js';
import { RefreshCw, Users, Clock, CheckCircle2, XCircle, Wallet, ArrowRight } from 'lucide-react';

export default function AdminDashboard() {
  const [stats, setStats] = useState({ total: 0, pending: 0, approved: 0, rejected: 0 });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [depositForm, setDepositForm] = useState({ accountNumber: '', amount: '', description: '' });
  const [depositing, setDepositing] = useState(false);
  const [depositError, setDepositError] = useState('');
  const [depositSuccess, setDepositSuccess] = useState('');

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      const customers = (await customersApi.list()) || [];
      setStats({
        total: customers.length,
        pending: customers.filter((c) => c.onboardingStatus === 'PENDING').length,
        approved: customers.filter((c) => c.onboardingStatus === 'APPROVED').length,
        rejected: customers.filter((c) => c.onboardingStatus === 'REJECTED').length,
      });
    } catch (err) {
      setError(err.message || 'Failed to load admin data');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => { load(); }, []);

  const handleDeposit = async (e) => {
    e.preventDefault();
    setDepositError('');
    setDepositSuccess('');
    const amt = parseFloat(depositForm.amount);
    if (!depositForm.accountNumber.trim() || isNaN(amt) || amt <= 0) {
      setDepositError('Please enter a valid account number and positive deposit amount.');
      return;
    }
    setDepositing(true);
    try {
      const res = await accountsApi.deposit(
        depositForm.accountNumber.trim(),
        amt,
        depositForm.description.trim() || undefined
      );
      setDepositSuccess(
        `Deposited ${formatCurrency(res.amount)} to ${res.accountNumber}. New balance: ${formatCurrency(res.newBalance)} (Ref: ${res.transactionReference})`
      );
      setDepositForm({ accountNumber: '', amount: '', description: '' });
    } catch (err) {
      setDepositError(err.message || 'Deposit failed.');
    } finally {
      setDepositing(false);
    }
  };

  return (
    <MainLayout>
      <div className="space-y-6 animate-fade-in">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h1 className="text-2xl font-bold text-white">Admin Dashboard</h1>
            <p className="text-slate-400 text-sm mt-1">Manage customer onboarding and account deposits</p>
          </div>
          <div className="flex items-center gap-2">
            <Link to="/admin/customers">
              <Button>
                Review Customers
                <ArrowRight className="w-4 h-4" />
              </Button>
            </Link>
            <Button variant="secondary" onClick={load} loading={loading}>
              <RefreshCw className="w-4 h-4 mr-1" />Refresh
            </Button>
          </div>
        </div>

        <Alert type="error" message={error} onClose={() => setError('')} />

        {loading ? (
          <div className="flex items-center justify-center py-16"><LoadingSpinner size="lg" /></div>
        ) : (
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
            <div className="glass-card p-5">
              <div className="flex items-center gap-3 mb-2">
                <Users className="w-5 h-5 text-blue-400" />
                <h2 className="text-sm font-medium text-slate-300">Total Customers</h2>
              </div>
              <p className="text-3xl font-bold text-white">{stats.total}</p>
            </div>

            <Link to="/admin/customers" className="glass-card-hover p-5 block">
              <div className="flex items-center gap-3 mb-2">
                <Clock className="w-5 h-5 text-amber-400" />
                <h2 className="text-sm font-medium text-slate-300">Pending Approvals</h2>
              </div>
              <p className="text-3xl font-bold text-white">{stats.pending}</p>
              <Badge variant={stats.pending > 0 ? 'yellow' : 'gray'} className="mt-2">
                {stats.pending > 0 ? 'Action needed' : 'All caught up'}
              </Badge>
            </Link>

            <div className="glass-card p-5">
              <div className="flex items-center gap-3 mb-2">
                <CheckCircle2 className="w-5 h-5 text-emerald-400" />
                <h2 className="text-sm font-medium text-slate-300">Approved</h2>
              </div>
              <p className="text-3xl font-bold text-emerald-300">{stats.approved}</p>
            </div>

            <div className="glass-card p-5">
              <div className="flex items-center gap-3 mb-2">
                <XCircle className="w-5 h-5 text-rose-400" />
                <h2 className="text-sm font-medium text-slate-300">Rejected</h2>
              </div>
              <p className="text-3xl font-bold text-rose-300">{stats.rejected}</p>
            </div>
          </div>
        )}

        {/* Admin Deposit Form */}
        <div className="glass-card p-6 max-w-2xl">
          <div className="flex items-center gap-2.5 mb-4">
            <Wallet className="w-5 h-5 text-emerald-400" />
            <h2 className="text-lg font-semibold text-white">Administrative Deposit</h2>
          </div>

          <form onSubmit={handleDeposit} className="space-y-4" noValidate>
            <Alert type="error" message={depositError} onClose={() => setDepositError('')} />
            <Alert type="success" message={depositSuccess} onClose={() => setDepositSuccess('')} />

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
              <Input
                id="deposit-account"
                label="Account Number"
                placeholder="e.g. 109089141190"
                value={depositForm.accountNumber}
                onChange={(e) => setDepositForm((f) => ({ ...f, accountNumber: e.target.value }))}
                required
              />
              <Input
                id="deposit-amount"
                label="Amount (INR)"
                type="number"
                step="0.01"
                min="0.01"
                placeholder="1000.00"
                value={depositForm.amount}
                onChange={(e) => setDepositForm((f) => ({ ...f, amount: e.target.value }))}
                required
              />
            </div>

            <Input
              id="deposit-description"
              label="Description (optional)"
              placeholder="e.g. Branch cash deposit"
              value={depositForm.description}
              onChange={(e) => setDepositForm((f) => ({ ...f, description: e.target.value }))}
            />

            <Button type="submit" loading={depositing}>
              Execute Deposit
            </Button>
          </form>
        </div>
      </div>
    </MainLayout>
  );
}
