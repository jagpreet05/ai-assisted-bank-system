import { useEffect, useState } from 'react';
import MainLayout from '../../layouts/MainLayout.jsx';
import { analyzerApi } from '../../api/analyzer.js';
import LoadingSpinner from '../../components/ui/LoadingSpinner.jsx';
import Badge from '../../components/ui/Badge.jsx';
import { TrendingUp, TrendingDown, BarChart3, RefreshCw } from 'lucide-react';
import Button from '../../components/ui/Button.jsx';
import Alert from '../../components/ui/Alert.jsx';
import { formatCurrency } from '../../utils/currency.js';

export default function AnalyticsPage(){
  const [summary, setSummary] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = async ()=>{
    setLoading(true);
    setError('');
    try{
      const data = await analyzerApi.getSummary();
      setSummary(data);
    }catch(err){
      setError(err.message || 'Failed to load analytics');
    }finally{
      setLoading(false);
    }
  };

  useEffect(()=>{load();},[]);

  const totalIncoming = Number(summary?.totalIncoming ?? summary?.totalIncome ?? 0);
  const totalOutgoing = Number(summary?.totalOutgoing ?? summary?.totalExpense ?? 0);
  const netSavings = summary?.netSavings ?? (totalIncoming - totalOutgoing);
  const topCategories = summary?.categoryTotals
    ? Object.entries(summary.categoryTotals)
        .filter(([category]) => category !== 'INCOME')
        .map(([category, amount]) => ({ category, amount: Number(amount) || 0 }))
        .sort((a, b) => b.amount - a.amount)
    : (summary?.topCategories || []);

  return (
    <MainLayout>
      <div className="space-y-6 animate-fade-in">
        <div className="flex items-center justify-between">
          <h1 className="text-2xl font-bold text-white">Spending Analytics</h1>
          <Button variant="secondary" onClick={load} disabled={loading}>
            <RefreshCw className="w-4 h-4 mr-1" />Refresh
          </Button>
        </div>

        <Alert type="error" message={error} onClose={()=>setError('')} />

        {loading ? (
          <div className="flex items-center justify-center py-16"><LoadingSpinner size="lg" /></div>
        ) : summary ? (
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            <div className="glass-card p-6">
              <div className="flex items-center gap-3 mb-2">
                <TrendingUp className="w-5 h-5 text-emerald-400" />
                <h2 className="text-lg font-medium text-white">Total Income</h2>
              </div>
              <p className="text-3xl font-bold text-emerald-300">{formatCurrency(totalIncoming)}</p>
            </div>
            <div className="glass-card p-6">
              <div className="flex items-center gap-3 mb-2">
                <TrendingDown className="w-5 h-5 text-rose-400" />
                <h2 className="text-lg font-medium text-white">Total Expenses</h2>
              </div>
              <p className="text-3xl font-bold text-rose-300">{formatCurrency(totalOutgoing)}</p>
            </div>
            <div className="glass-card p-6">
              <div className="flex items-center gap-3 mb-2">
                <BarChart3 className="w-5 h-5 text-blue-400" />
                <h2 className="text-lg font-medium text-white">Net Savings</h2>
              </div>
              <p className="text-3xl font-bold text-blue-300">{formatCurrency(netSavings)}</p>
            </div>
            <div className="glass-card p-6">
              <h2 className="text-lg font-medium text-white mb-2">Top Categories</h2>
              {topCategories.length ? (
                <ul className="space-y-2">
                  {topCategories.map((c,i)=> (
                    <li key={c.category || i} className="flex items-center justify-between">
                      <span className="text-slate-300">{c.category}</span>
                      <Badge variant="blue">{formatCurrency(c.amount)}</Badge>
                    </li>
                  ))}
                </ul>
              ) : (
                <p className="text-slate-400 text-sm">No category data.</p>
              )}
            </div>
          </div>
        ) : (
          <p className="text-slate-400">No analytics data available.</p>
        )}
      </div>
    </MainLayout>
  );
}
