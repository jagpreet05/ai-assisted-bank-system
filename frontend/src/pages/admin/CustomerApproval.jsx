import { useEffect, useState } from 'react';
import MainLayout from '../../layouts/MainLayout.jsx';
import { customersApi } from '../../api/customers.js';
import LoadingSpinner from '../../components/ui/LoadingSpinner.jsx';
import Button from '../../components/ui/Button.jsx';
import Alert from '../../components/ui/Alert.jsx';
import Badge, { onboardingBadge } from '../../components/ui/Badge.jsx';
import Modal from '../../components/ui/Modal.jsx';
import { CheckCircle2, X, RefreshCw } from 'lucide-react';

export default function CustomerApprovalPage() {
  const [customers, setCustomers] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const [showModal, setShowModal] = useState(false);
  const [selected, setSelected] = useState(null);
  const [action, setAction] = useState('APPROVED'); // APPROVED or REJECTED

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      const data = await customersApi.list(); // admin can fetch all
      setCustomers(data || []);
    } catch (err) {
      setError(err.message || 'Failed to load customers');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  const openModal = (customer, act) => {
    setSelected(customer);
    // Map UI action to backend enum value
    const mapped = act === 'APPROVE' ? 'APPROVED' : 'REJECTED';
    setAction(mapped);
    setShowModal(true);
  };

  const handleConfirm = async () => {
    if (!selected) return;
    setLoading(true);
    try {
      await customersApi.updateStatus(selected.id, action);
      setSuccess(`Customer ${selected.fullName} ${action === 'APPROVED' ? 'approved' : 'rejected'} successfully.`);
      await load();
    } catch (err) {
      setError(err.message || 'Operation failed');
    } finally {
      setLoading(false);
      setShowModal(false);
    }
  };

  const refresh = async () => {
    await load();
  };

  return (
    <MainLayout>
      <div className="space-y-6 animate-fade-in">
        <div className="flex items-center justify-between">
          <h1 className="text-2xl font-bold text-white">Customer Onboarding</h1>
          <Button variant="secondary" onClick={refresh} loading={loading}>
            <RefreshCw className="w-4 h-4 mr-1" />Refresh
          </Button>
        </div>

        <Alert type="error" message={error} onClose={() => setError('')} />
        <Alert type="success" message={success} onClose={() => setSuccess('')} />

        {loading ? (
          <div className="flex items-center justify-center py-16"><LoadingSpinner size="lg" /></div>
        ) : customers.length === 0 ? (
          <div className="glass-card p-8 text-center text-slate-400">No customer records found.</div>
        ) : (
          <div className="glass-card overflow-x-auto">
            <table className="data-table min-w-full">
              <thead>
                <tr>
                  <th>Name</th>
                  <th>Email</th>
                  <th>Status</th>
                  <th>Created</th>
                  <th className="text-center">Actions</th>
                </tr>
              </thead>
              <tbody>
                {customers.map((c) => (
                  <tr key={c.id}>
                    <td className="font-medium text-slate-200">{c.fullName}</td>
                    <td className="text-slate-400">{c.email}</td>
                    <td><Badge variant={onboardingBadge(c.onboardingStatus)}>{c.onboardingStatus}</Badge></td>
                    <td className="text-slate-500 text-sm">{new Date(c.createdAt).toLocaleDateString()}</td>
                    <td className="text-center space-x-2">
                      {c.onboardingStatus === 'PENDING' && (
                        <>
                          <Button variant="secondary" size="sm" onClick={() => openModal(c, 'APPROVE')}>Approve</Button>
                          <Button variant="danger" size="sm" onClick={() => openModal(c, 'REJECT')}>Reject</Button>
                        </>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        {/* Confirmation modal */}
        <Modal open={showModal} onClose={() => setShowModal(false)} title={action === 'APPROVE' ? 'Approve Customer' : 'Reject Customer'}>
          <div className="space-y-4">
            <p>Are you sure you want to {action === 'APPROVE' ? 'approve' : 'reject'} <strong>{selected?.fullName}</strong>?</p>
            <Alert type="warning" message="This action cannot be undone." />
            <div className="flex gap-3 justify-end">
              <Button variant="secondary" onClick={() => setShowModal(false)}>Cancel</Button>
              <Button variant="danger" onClick={handleConfirm} loading={loading}>Confirm</Button>
            </div>
          </div>
        </Modal>
      </div>
    </MainLayout>
  );
}
