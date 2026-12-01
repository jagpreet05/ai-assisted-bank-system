import { BrowserRouter as Router, Routes, Route, Navigate, Outlet } from 'react-router-dom';
import { AuthProvider, useAuth } from './context/AuthContext.jsx';
import ProtectedRoute from './components/ProtectedRoute.jsx';
import LoginPage from './pages/auth/LoginPage.jsx';
import RegisterPage from './pages/auth/RegisterPage.jsx';
import DashboardPage from './pages/customer/DashboardPage.jsx';
import AccountsPage from './pages/customer/AccountsPage.jsx';
import TransfersPage from './pages/customer/TransfersPage.jsx';
import TransactionsPage from './pages/customer/TransactionsPage.jsx';
import AnalyticsPage from './pages/customer/AnalyticsPage.jsx';
import AssistantPage from './pages/customer/AssistantPage.jsx';
import AdminDashboard from './pages/admin/AdminDashboard.jsx';
import CustomerApprovalPage from './pages/admin/CustomerApproval.jsx';

function RequireAuth({ requiredRole }) {
  const { user, loading } = useAuth();
  if (loading) return <div className="min-h-screen flex items-center justify-center bg-slate-950"><p className="text-slate-400">Loading…</p></div>;
  if (!user) return <Navigate to="/login" replace />;
  if (requiredRole && user.role !== requiredRole) return <Navigate to="/dashboard" replace />;
  return <Outlet />;
}

export default function App() {
  return (
    <AuthProvider>
      <Router>
        <Routes>
          {/* Public routes */}
          <Route path="/login" element={<LoginPage />} />
          <Route path="/register" element={<RegisterPage />} />

          {/* Customer protected routes */}
          <Route element={<RequireAuth requiredRole="CUSTOMER" />}>
            <Route path="/dashboard" element={<DashboardPage />} />
            <Route path="/accounts" element={<AccountsPage />} />
            <Route path="/transfers" element={<TransfersPage />} />
            <Route path="/transactions" element={<TransactionsPage />} />
            <Route path="/analytics" element={<AnalyticsPage />} />
            <Route path="/assistant" element={<AssistantPage />} />
          </Route>

          {/* Admin protected routes */}
          <Route element={<RequireAuth requiredRole="ADMIN" />}>
            <Route path="/admin" element={<AdminDashboard />} />
            <Route path="/admin/customers" element={<CustomerApprovalPage />} />
          </Route>

          {/* Default redirect */}
          <Route path="*" element={<RedirectToHome />} />
        </Routes>
      </Router>
    </AuthProvider>
  );
}

function RedirectToHome() {
  const { user, loading } = useAuth();
  if (loading) return <Navigate to="/login" replace />;
  if (!user) return <Navigate to="/login" replace />;
  return user.role === 'ADMIN' ? <Navigate to="/admin" replace /> : <Navigate to="/dashboard" replace />;
}
