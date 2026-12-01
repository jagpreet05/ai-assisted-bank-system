import { useEffect, useState } from 'react';
import MainLayout from '../../layouts/MainLayout.jsx';
import { accountsApi } from '../../api/accounts.js';
import Modal from '../../components/ui/Modal.jsx';
import Button from '../../components/ui/Button.jsx';
import Alert from '../../components/ui/Alert.jsx';
import Badge, { accountStatusBadge } from '../../components/ui/Badge.jsx';
import LoadingSpinner from '../../components/ui/LoadingSpinner.jsx';
import { Plus, CreditCard, Wallet, Gift } from 'lucide-react';

function formatCurrency(amount) {
  return new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' }).format(amount ?? 0);
}

export default function AccountsPage() {
  const [accounts, setAccounts] = useState([]);
  const [loading, setLoading] = useState(true);
  const [creating, setCreating] = useState(false);
  const [showModal, setShowModal] = useState(false);
  const [accountType, setAccountType] = useState('SAVINGS');
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  const load = async () => {
    setLoading(true);
    try {
      const data = await accountsApi.getMyAccounts();
      setAccounts(data || []);
    } catch {
      setError('Failed to load accounts.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => { load(); }, []);

  const handleCreate = async () => {
    setCreating(true);
    setError('');
    setSuccess('');
    try {
      const newAcc = await accountsApi.create(accountType);
      setAccounts((prev) => [...prev, newAcc]);
      setSuccess(`${newAcc.accountType} account created! Account number: ${newAcc.accountNumber}`);
      setShowModal(false);
    } catch (err) {
      setError(err.message || 'Failed to create account.');
    } finally {
      setCreating(false);
    }
  };

  return (
    <MainLayout>
      <div className="space-y-6 animate-fade-in">
        <div className="flex items-center justify-between">
          <div>
            <h1 className="text-2xl font-bold text-white">My Accounts</h1>
            <p className="text-slate-400 text-sm mt-1">Manage your bank accounts</p>
          </div>
          <Button id="open-account-btn" onClick={() => { setShowModal(true); setError(''); setSuccess(''); }}>
            <Plus className="w-4 h-4" />
            Open Account
          </Button>
        </div>

        <Alert type="error" message={error} onClose={() => setError('')} />
        <Alert type="success" message={success} onClose={() => setSuccess('')} />

        {loading ? (
          <div className="flex items-center justify-center py-16">
            <LoadingSpinner size="lg" />
          </div>
        ) : accounts.length === 0 ? (
          <div className="glass-card p-10 text-center">
            <Wallet className="w-12 h-12 text-slate-600 mx-auto mb-3" />
            <h3 className="text-slate-300 font-medium">No accounts yet</h3>
            <p className="text-slate-500 text-sm mt-1">Open your first bank account to get started.</p>
          </div>
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 gap-5">
            {accounts.map((account) => (
              <div key={account.accountNumber} className="glass-card-hover p-6 space-y-4">
                <div className="flex items-start justify-between">
                  <div className="flex items-center gap-3">
                    <div className="w-10 h-10 rounded-xl bg-gradient-to-br from-blue-500 to-cyan-500 flex items-center justify-center">
                      <CreditCard className="w-5 h-5 text-white" />
                    </div>
                    <div>
                      <p className="text-xs text-slate-400 uppercase">{account.accountType}</p>
                      <p className="font-mono text-sm text-slate-300">{account.accountNumber}</p>
                    </div>
                  </div>
                  <Badge variant={accountStatusBadge(account.status)}>{account.status}</Badge>
                </div>

                <div>
                  <p className="text-xs text-slate-500 mb-1">Available Balance</p>
                  <p className="text-3xl font-bold text-white">{formatCurrency(account.balance)}</p>
                </div>

                {account.welcomeBonusApplied && (
                  <div className="flex items-center gap-2 text-xs text-emerald-400 bg-emerald-500/10 border border-emerald-500/20 rounded-lg px-3 py-2">
                    <Gift className="w-3.5 h-3.5" />
                    Welcome bonus applied
                  </div>
                )}
              </div>
            ))}
          </div>
        )}

        {/* Create account modal */}
        <Modal open={showModal} onClose={() => setShowModal(false)} title="Open New Account">
          <div className="space-y-5">
            <p className="text-sm text-slate-400">Choose the type of account to open.</p>

            <div className="grid grid-cols-2 gap-3">
              {['SAVINGS', 'CURRENT'].map((type) => (
                <button
                  key={type}
                  id={`account-type-${type.toLowerCase()}`}
                  onClick={() => setAccountType(type)}
                  className={`p-4 rounded-xl border text-sm font-medium transition-all duration-200 ${
                    accountType === type
                      ? 'border-blue-500 bg-blue-500/20 text-blue-300'
                      : 'border-white/20 bg-white/5 text-slate-400 hover:border-white/30 hover:text-white'
                  }`}
                >
                  {type}
                </button>
              ))}
            </div>

            <Alert type="info" message="New accounts start with a $0.00 balance. An admin can simulate a deposit to fund your account." />

            <div className="flex gap-3 justify-end">
              <Button variant="secondary" onClick={() => setShowModal(false)}>Cancel</Button>
              <Button id="confirm-create-account" onClick={handleCreate} loading={creating}>Create Account</Button>
            </div>
          </div>
        </Modal>
      </div>
    </MainLayout>
  );
}
