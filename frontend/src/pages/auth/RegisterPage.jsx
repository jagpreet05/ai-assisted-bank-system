import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { customersApi } from '../../api/customers.js';
import Alert from '../../components/ui/Alert.jsx';
import Button from '../../components/ui/Button.jsx';
import Input from '../../components/ui/Input.jsx';
import { Building2, User, Mail, Lock, Phone } from 'lucide-react';

export default function RegisterPage() {
  const navigate = useNavigate();

  const [form, setForm] = useState({ fullName: '', email: '', password: '', phone: '' });
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  const handleChange = (field) => (e) => setForm((f) => ({ ...f, [field]: e.target.value }));

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSuccess('');
    if (form.password.length < 8) {
      setError('Password must be at least 8 characters.');
      return;
    }
    setLoading(true);
    try {
      await customersApi.register({
        fullName: form.fullName.trim(),
        email: form.email.trim(),
        password: form.password,
        phone: form.phone.trim() || undefined,
      });
      setSuccess('Registration successful! Your account is pending admin approval. Please log in once approved.');
      setTimeout(() => navigate('/login'), 4000);
    } catch (err) {
      setError(err.message || 'Registration failed. Please try again.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-screen flex items-center justify-center bg-slate-950 relative overflow-hidden px-4 py-12">
      {/* Background glows */}
      <div className="absolute top-1/4 right-1/4 w-96 h-96 bg-blue-600/15 rounded-full blur-3xl pointer-events-none" />
      <div className="absolute bottom-1/4 left-1/4 w-96 h-96 bg-emerald-600/10 rounded-full blur-3xl pointer-events-none" />

      <div className="relative w-full max-w-md animate-fade-in">
        {/* Logo */}
        <div className="flex flex-col items-center mb-8">
          <div className="w-16 h-16 rounded-2xl bg-gradient-to-br from-blue-500 to-cyan-500 flex items-center justify-center shadow-2xl shadow-blue-500/40 mb-4 animate-pulse-glow">
            <Building2 className="w-8 h-8 text-white" />
          </div>
          <h1 className="text-3xl font-bold gradient-text">NexaBank</h1>
          <p className="text-slate-400 text-sm mt-1">Create your account</p>
        </div>

        <div className="glass-card p-8">
          <form onSubmit={handleSubmit} noValidate className="space-y-5">
            <Alert type="error" message={error} onClose={() => setError('')} />
            <Alert type="success" message={success} />

            <div className="relative">
              <User className="absolute left-3.5 top-10 w-4 h-4 text-slate-500" />
              <Input
                id="register-name"
                label="Full Name"
                placeholder="Jane Doe"
                value={form.fullName}
                onChange={handleChange('fullName')}
                className="pl-10"
                required
              />
            </div>

            <div className="relative">
              <Mail className="absolute left-3.5 top-10 w-4 h-4 text-slate-500" />
              <Input
                id="register-email"
                type="email"
                label="Email Address"
                placeholder="jane@example.com"
                value={form.email}
                onChange={handleChange('email')}
                className="pl-10"
                autoComplete="email"
                required
              />
            </div>

            <div className="relative">
              <Lock className="absolute left-3.5 top-10 w-4 h-4 text-slate-500" />
              <Input
                id="register-password"
                type="password"
                label="Password"
                placeholder="At least 8 characters"
                value={form.password}
                onChange={handleChange('password')}
                className="pl-10"
                autoComplete="new-password"
                required
              />
            </div>

            <div className="relative">
              <Phone className="absolute left-3.5 top-10 w-4 h-4 text-slate-500" />
              <Input
                id="register-phone"
                type="tel"
                label="Phone Number (optional)"
                placeholder="+1 234 567 8900"
                value={form.phone}
                onChange={handleChange('phone')}
                className="pl-10"
              />
            </div>

            <Button
              id="register-submit"
              type="submit"
              className="w-full"
              loading={loading}
              disabled={!form.fullName || !form.email || !form.password}
            >
              Create Account
            </Button>
          </form>

          <p className="text-center text-sm text-slate-400 mt-6">
            Already have an account?{' '}
            <Link to="/login" className="text-blue-400 hover:text-blue-300 font-medium transition-colors">
              Sign in
            </Link>
          </p>
        </div>
      </div>
    </div>
  );
}
