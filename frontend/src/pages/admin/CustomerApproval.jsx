import { useEffect, useState } from 'react';
import MainLayout from '../../layouts/MainLayout.jsx';
import { customersApi } from '../../api/customers.js';
import LoadingSpinner from '../../components/ui/LoadingSpinner.jsx';
import Button from '../../components/ui/Button.jsx';
import Alert from '../../components/ui/Alert.jsx';
import Badge, { onboardingBadge } from '../../components/ui/Badge.jsx';
import Modal from '../../components/ui/Modal.jsx';
import Input from '../../components/ui/Input.jsx';
import { CheckCircle2, XCircle, RefreshCw, Search } from 'lucide-react';

const STATUS_FILTERS = ['ALL', 'PENDING', 'APPROVED', 'REJECTED'];

export default function CustomerApprovalPage() {
  const [customers, setCustomers] = useState([]);
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [search, setSearch] = useState('');
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const [showModal, setShowModal] = useState(false);
  const [selected, setSelected] = useState(null);
  const [action, setAction] = useState('APPROVED'); // APPROVED or REJECTED

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      const data = await customersApi.list(); // admin fetches all customers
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
    const mapped = act === 'APPROVE' ? 'APPROVED' : 'REJECTED';
    setAction(mapped);
    setShowModal(true);
  };

  const handleConfirm = async () => {
    if (!selected) return;
    const targetId = selected.customerId ?? selected.id;
    setSubmitting(true);
    setError('');
    setSuccess('');
    try {
      await customersApi.updateStatus(targetId, action);
      setSuccess(`Customer ${selected.fullName} ${action === 'APPROVED' ? 'approved' : 'rejected'} successfully.`);
      setShowModal(false);
      await load();
    } catch (err) {
      setError(err.message || 'Operation failed');
      setShowModal(false);
    } finally {
      setSubmitting(false);
    }
  };

  const counts = {
    ALL: customers.length,
    PENDING: customers.filter((c) => c.onboardingStatus === 'PENDING').length,
    APPROVED: customers.filter((c) => c.onboardingStatus === 'APPROVED').length,
    REJECTED: customers.filter((c) => c.onboardingStatus === 'REJECTED').length,
  };

  const normalizedSearch = search.trim().toLowerCase();
  const filteredCustomers = customers.filter((c) => {
    const matchesStatus = statusFilter === 'ALL' || c.onboardingStatus === statusFilter;
    const matchesQuery = !normalizedSearch
      || c.fullName?.toLowerCase().includes(normalizedSearch)
      || c.email?.toLowerCase().includes(normalizedSearch);
    return matchesStatus && matchesQuery;
  });

  const isApproveAction = action === 'APPROVED';

  return (
    <MainLayout>
      <div className="space-y-6 animate-fade-in">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h1 className="text-2xl font-bold text-white">Customer Onboarding</h1>
            <p className="text-slate-400 text-sm mt-1">Approve or reject registered customers</p>
          </div>
          <Button variant="secondary" onClick={load} loading={loading}>
            <RefreshCw className="w-4 h-4 mr-1" />Refresh
          </Button>
        </div>

        <Alert type="error" message={error} onClose={() => setError('')} />
        <Alert type="success" message={success} onClose={() => setSuccess('')} />

        {/* Filter pills & search */}
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div className="flex flex-wrap gap-2">
            {STATUS_FILTERS.map((status) => (
              <button
                key={status}
                type="button"
                onClick={() => setStatusFilter(status)}
                className={`px-3 py-1.5 rounded-lg text-xs font-medium border transition-colors ${
                  statusFilter === status
                    ? 'bg-blue-500/20 border-blue-500/50 text-blue-300'
                    : 'bg-white/5 border-white/10 text-slate-400 hover:text-white hover:border-white/20'
                }`}
              >
                {status} ({counts[status]})
              </button>
            ))}
          </div>

          <div className="relative sm:w-64">
            <Search className="w-4 h-4 text-slate-500 absolute left-3 top-1/2 -translate-y-1/2" />
            <Input
              id="customer-search"
              placeholder="Search name or email…"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              className="pl-9"
            />
          </div>
        </div>

        {loading ? (
          <div className="flex items-center justify-center py-16"><LoadingSpinner size="lg" /></div>
        ) : filteredCustomers.length === 0 ? (
          <div className="glass-card p-8 text-center text-slate-400">No customer records found.</div>
        ) : (
          <div className="glass-card overflow-x-auto">
            <table className="data-table min-w-full">
              <thead>
                <tr>
                  <th>Name</th>
                  <th>Email</th>
                  <th>Role</th>
                  <th>Status</th>
                  <th>Created</th>
                  <th className="text-center">Actions</th>
                </tr>
              </thead>
              <tbody>
                {filteredCustomers.map((c) => {
                  const id = c.customerId ?? c.id;
                  const isAdminRow = c.role === 'ADMIN';
                  return (
                    <tr key={id}>
                      <td className="font-medium text-slate-200">{c.fullName}</td>
                      <td className="text-slate-400">{c.email}</td>
                      <td>
                        <Badge variant={isAdminRow ? 'blue' : 'gray'}>{c.role || 'CUSTOMER'}</Badge>
                      </td>
                      <td><Badge variant={onboardingBadge(c.onboardingStatus)}>{c.onboardingStatus}</Badge></td>
                      <td className="text-slate-500 text-sm">
                        {c.createdAt ? new Date(c.createdAt).toLocaleDateString() : '—'}
                      </td>
                      <td className="text-center space-x-2">
                        {isAdminRow ? (
                          <span className="text-xs text-slate-500">Protected</span>
                        ) : (
                          <>
                            {c.onboardingStatus !== 'APPROVED' && (
                              <Button variant="secondary" size="sm" onClick={() => openModal(c, 'APPROVE')}>
                                <CheckCircle2 className="w-3.5 h-3.5 text-emerald-400" />
                                Approve
                              </Button>
                            )}
                            {c.onboardingStatus !== 'REJECTED' && (
                              <Button variant="danger" size="sm" onClick={() => openModal(c, 'REJECT')}>
                                <XCircle className="w-3.5 h-3.5" />
                                Reject
                              </Button>
                            )}
                          </>
                        )}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}

        {/* Confirmation modal */}
        <Modal
          open={showModal}
          onClose={() => !submitting && setShowModal(false)}
          title={isApproveAction ? 'Approve Customer' : 'Reject Customer'}
        >
          <div className="space-y-4">
            <p className="text-slate-300">
              Are you sure you want to {isApproveAction ? 'approve' : 'reject'}{' '}
              <strong className="text-white">{selected?.fullName}</strong> ({selected?.email})?
            </p>
            <Alert
              type={isApproveAction ? 'info' : 'warning'}
              message={
                isApproveAction
                  ? 'Approved customers can sign in and open bank accounts.'
                  : 'Rejected customers will not be able to sign in.'
              }
            />
            <div className="flex gap-3 justify-end">
              <Button variant="secondary" onClick={() => setShowModal(false)} disabled={submitting}>Cancel</Button>
              <Button
                variant={isApproveAction ? 'primary' : 'danger'}
                onClick={handleConfirm}
                loading={submitting}
              >
                {isApproveAction ? 'Confirm Approve' : 'Confirm Reject'}
              </Button>
            </div>
          </div>
        </Modal>
      </div>
    </MainLayout>
  );
}
