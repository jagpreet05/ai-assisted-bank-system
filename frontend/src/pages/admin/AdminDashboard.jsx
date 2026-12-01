import MainLayout from '../../layouts/MainLayout.jsx';
import { customersApi } from '../../api/customers.js';
import { accountsApi } from '../../api/accounts.js';
import { transfersApi } from '../../api/transfers.js';
import LoadingSpinner from '../../components/ui/LoadingSpinner.jsx';
import Badge, { onboardingBadge, accountStatusBadge } from '../../components/ui/Badge.jsx';
import Button from '../../components/ui/Button.jsx';
import Alert from '../../components/ui/Alert.jsx';
import { RefreshCw, Users, CreditCard, ArrowLeftRight } from 'lucide-react';
import { useEffect, useState } from 'react';

export default function AdminDashboard() {
  const [stats, setStats] = useState({ customers: 0, pending: 0, accounts: 0, transfersToday: 0 });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      const customers = await customersApi.list();
      const accounts = await accountsApi.getMyAccounts(); // admin can view all accounts via separate endpoint maybe not; using same for demo
      // Simple approximation: count transfers today via transfersApi? Not available, placeholder zero.
      const pending = customers.filter(c => c.onboardingStatus === 'PENDING').length;
      setStats({
        customers: customers.length,
        pending,
        accounts: accounts?.length || 0,
        transfersToday: 0,
      });
    } catch (err) {
      setError(err.message || 'Failed to load admin data');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => { load(); }, []);

  return (
    <MainLayout>
      <div className="space-y-6 animate-fade-in">
        <div className="flex items-center justify-between">
          <h1 className="text-2xl font-bold text-white">Admin Dashboard</h1>
          <Button variant="secondary" onClick={load} loading={loading}>
            <RefreshCw className="w-4 h-4 mr-1" />Refresh
          </Button>
        </div>

        <Alert type="error" message={error} onClose={() => setError('')} />

        {loading ? (
          <div className="flex items-center justify-center py-16"><LoadingSpinner size="lg" /></div>
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            <div className="glass-card p-5">
              <div className="flex items-center gap-3 mb-2">
                <Users className="w-5 h-5 text-blue-400" />
                <h2 className="text-lg font-medium text-white">Customers</h2>
              </div>
              <p className="text-3xl font-bold text-white">{stats.customers}</p>
              <Badge variant="yellow" className="mt-2">Pending: {stats.pending}</Badge>
            </div>
            <div className="glass-card p-5">
              <div className="flex items-center gap-3 mb-2">
                <CreditCard className="w-5 h-5 text-emerald-400" />
                <h2 className="text-lg font-medium text-white">Accounts</h2>
              </div>
              <p className="text-3xl font-bold text-white">{stats.accounts}</p>
            </div>
            <div className="glass-card p-5">
              <div className="flex items-center gap-3 mb-2">
                <ArrowLeftRight className="w-5 h-5 text-rose-400" />
                <h2 className="text-lg font-medium text-white">Transfers Today</h2>
              </div>
              <p className="text-3xl font-bold text-white">{stats.transfersToday}</p>
            </div>
          </div>
        )}
      </div>
    </MainLayout>
  );
}
