import { useEffect, useState, useRef } from 'react';
import MainLayout from '../../layouts/MainLayout.jsx';
import { accountsApi } from '../../api/accounts.js';
import { transfersApi } from '../../api/transfers.js';
import Modal from '../../components/ui/Modal.jsx';
import Button from '../../components/ui/Button.jsx';
import Input from '../../components/ui/Input.jsx';
import Alert from '../../components/ui/Alert.jsx';
import LoadingSpinner from '../../components/ui/LoadingSpinner.jsx';
import { ArrowLeftRight, CheckCircle2 } from 'lucide-react';

function formatCurrency(amount) {
  return new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' }).format(amount ?? 0);
}

export default function TransfersPage() {
  const [accounts, setAccounts] = useState([]);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [showConfirm, setShowConfirm] = useState(false);
  const [success, setSuccess] = useState(null);
  const [error, setError] = useState('');

  const [form, setForm] = useState({
    sourceAccountNumber: '',
    recipientAccountNumber: '',
    amount: '',
    description: '',
  });

  const submittedRef = useRef(false); // prevent double submit

  useEffect(() => {
    accountsApi.getMyAccounts()
      .then((data) => {
        const active = (data || []).filter((a) => a.status === 'ACTIVE');
        setAccounts(active);
        if (active.length === 1) setForm((f) => ({ ...f, sourceAccountNumber: active[0].accountNumber }));
      })
      .finally(() => setLoading(false));
  }, []);

  const handleChange = (field) => (e) => {
    setForm((f) => ({ ...f, [field]: e.target.value }));
    setError('');
  };

  const handlePreSubmit = (e) => {
    e.preventDefault();
    if (!form.recipientAccountNumber || !form.amount) { setError('Please fill all required fields.'); return; }
    const amt = parseFloat(form.amount);
    if (isNaN(amt) || amt <= 0) { setError('Amount must be a positive number.'); return; }
    setShowConfirm(true);
  };

  const handleConfirm = async () => {
    if (submittedRef.current) return;
    submittedRef.current = true;
    setSubmitting(true);
    setError('');
    try {
      const data = await transfersApi.execute({
        sourceAccountNumber: form.sourceAccountNumber || undefined,
        recipientAccountNumber: form.recipientAccountNumber,
        amount: parseFloat(form.amount),
        description: form.description || undefined,
      });
      setSuccess(data);
      setShowConfirm(false);
      setForm({ sourceAccountNumber: form.sourceAccountNumber, recipientAccountNumber: '', amount: '', description: '' });
    } catch (err) {
      setError(err.message || 'Transfer failed. Please try again.');
      setShowConfirm(false);
    } finally {
      setSubmitting(false);
      submittedRef.current = false;
    }
  };

  return (
    <MainLayout>
      <div className="max-w-xl mx-auto animate-fade-in">
        <div className="mb-6">
          <h1 className="text-2xl font-bold text-white">Send Money</h1>
          <p className="text-slate-400 text-sm mt-1">Transfer funds instantly between accounts</p>
        </div>

        {success && (
          <div className="glass-card p-6 text-center mb-6 border-emerald-500/30 bg-emerald-500/10">
            <CheckCircle2 className="w-10 h-10 text-emerald-400 mx-auto mb-3" />
            <h3 className="text-white font-semibold">Transfer Successful!</h3>
            <p className="text-sm text-slate-400 mt-1">Reference: <span className="font-mono text-xs">{success.transactionReference}</span></p>
            <p className="text-sm text-slate-400">New balance: <strong className="text-white">{formatCurrency(success.sourceNewBalance)}</strong></p>
            <Button variant="secondary" className="mt-4" onClick={() => setSuccess(null)}>Make Another Transfer</Button>
          </div>
        )}

        {!success && (
          <div className="glass-card p-6">
            {loading ? (
              <div className="flex justify-center py-8"><LoadingSpinner size="lg" /></div>
            ) : accounts.length === 0 ? (
              <Alert type="warning" message="You have no active accounts to transfer from." />
            ) : (
              <form onSubmit={handlePreSubmit} className="space-y-5" noValidate>
                <Alert type="error" message={error} onClose={() => setError('')} />

                {/* Source account */}
                <div>
                  <label className="text-sm font-medium text-slate-300 block mb-1.5">From Account</label>
                  <select
                    id="source-account"
                    value={form.sourceAccountNumber}
                    onChange={(e) => setForm((f) => ({ ...f, sourceAccountNumber: e.target.value }))}
                    className="input-field"
                  >
                    {accounts.length > 1 && <option value="">— Select account —</option>}
                    {accounts.map((a) => (
                      <option key={a.accountNumber} value={a.accountNumber}>
                        {a.accountType} • {a.accountNumber} • {formatCurrency(a.balance)}
                      </option>
                    ))}
                  </select>
                </div>

                <Input
                  id="recipient-account"
                  label="Recipient Account Number"
                  placeholder="e.g. 109089141190"
                  value={form.recipientAccountNumber}
                  onChange={handleChange('recipientAccountNumber')}
                  required
                />

                <Input
                  id="transfer-amount"
                  label="Amount (USD)"
                  type="number"
                  step="0.01"
                  min="0.01"
                  placeholder="0.00"
                  value={form.amount}
                  onChange={handleChange('amount')}
                  required
                />

                <Input
                  id="transfer-description"
                  label="Description (optional)"
                  placeholder="e.g. Rent payment"
                  value={form.description}
                  onChange={handleChange('description')}
                />

                <Button id="transfer-submit" type="submit" className="w-full" loading={submitting}>
                  <ArrowLeftRight className="w-4 h-4" />
                  Review Transfer
                </Button>
              </form>
            )}
          </div>
        )}

        {/* Confirmation modal */}
        <Modal open={showConfirm} onClose={() => setShowConfirm(false)} title="Confirm Transfer">
          <div className="space-y-4">
            <div className="bg-white/5 rounded-xl p-4 space-y-2 text-sm">
              <div className="flex justify-between">
                <span className="text-slate-400">From</span>
                <span className="font-mono text-slate-200">{form.sourceAccountNumber || 'Auto-select'}</span>
              </div>
              <div className="flex justify-between">
                <span className="text-slate-400">To</span>
                <span className="font-mono text-slate-200">{form.recipientAccountNumber}</span>
              </div>
              <div className="flex justify-between border-t border-white/10 pt-2 mt-2">
                <span className="text-slate-400">Amount</span>
                <span className="font-bold text-white text-base">{formatCurrency(form.amount)}</span>
              </div>
              {form.description && (
                <div className="flex justify-between">
                  <span className="text-slate-400">Note</span>
                  <span className="text-slate-300 text-right max-w-[200px] truncate">{form.description}</span>
                </div>
              )}
            </div>
            <Alert type="warning" message="This action cannot be undone. Please verify recipient details." />
            <div className="flex gap-3 justify-end">
              <Button variant="secondary" onClick={() => setShowConfirm(false)}>Cancel</Button>
              <Button id="confirm-transfer" onClick={handleConfirm} loading={submitting}>Confirm Transfer</Button>
            </div>
          </div>
        </Modal>
      </div>
    </MainLayout>
  );
}
