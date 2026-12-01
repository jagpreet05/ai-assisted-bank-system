import { useState, useEffect, useRef } from 'react';
import { useNavigate } from 'react-router-dom';
import MainLayout from '../../layouts/MainLayout.jsx';
import { assistantApi } from '../../api/assistant.js';
import { useAuth } from '../../context/AuthContext.jsx';
import Button from '../../components/ui/Button.jsx';
import Input from '../../components/ui/Input.jsx';
import Alert from '../../components/ui/Alert.jsx';
import MarkdownContent from '../../components/ui/MarkdownContent.jsx';
import { Bot, Send, RefreshCw, Sparkles, User, ShieldCheck } from 'lucide-react';

const STARTER_PROMPTS = [
  'What is my account balance?',
  'How do I make a transfer?',
  'Summarize my spending categories',
  'Do you support UPI or QR payments?'
];

export default function AssistantPage() {
  const { user } = useAuth();
  const navigate = useNavigate();
  const [messages, setMessages] = useState([]);
  const [input, setInput] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const containerRef = useRef(null);

  // Auto-scroll to bottom when new messages arrive
  useEffect(() => {
    const el = containerRef.current;
    if (el) {
      el.scrollTo({ top: el.scrollHeight, behavior: 'smooth' });
    }
  }, [messages, loading]);

  const handleSendText = async (textToSend) => {
    const trimmed = textToSend.trim();
    if (!trimmed || loading) return;

    const userMsg = { from: 'user', text: trimmed };
    setMessages((prev) => [...prev, userMsg]);
    setInput('');
    setLoading(true);
    setError('');

    try {
      const historyPayload = messages.map((m) => ({
        role: m.from === 'assistant' ? 'assistant' : 'user',
        content: m.text,
      }));

      const resp = await assistantApi.chat(trimmed, historyPayload);
      const assistantMsg = {
        from: 'assistant',
        text: resp.reply || resp.message || 'I could not generate a response.',
        model: resp.model,
        disclaimer: resp.disclaimer,
        suggestedActions: resp.suggestedActions || [],
      };
      setMessages((prev) => [...prev, assistantMsg]);
    } catch (err) {
      setError(err.message || 'Assistant request failed');
    } finally {
      setLoading(false);
    }
  };

  const handleSubmit = (e) => {
    e.preventDefault();
    handleSendText(input);
  };

  const handleActionClick = (action) => {
    if (action === 'Go to Transfers') {
      navigate('/transfers');
    } else if (action === 'View Transaction Ledger') {
      navigate('/transactions');
    } else if (action === 'View Spending Summary' || action === 'View Categorized Transactions') {
      navigate('/analytics');
    } else if (action === 'View My Accounts') {
      navigate('/accounts');
    } else {
      handleSendText(action);
    }
  };

  const clearChat = () => {
    setMessages([]);
    setError('');
  };

  return (
    <MainLayout>
      <div className="max-w-4xl mx-auto flex flex-col h-[calc(100vh-8rem)]">
        {/* Header */}
        <div className="flex items-center justify-between mb-4 pb-2 border-b border-white/10">
          <div>
            <h1 className="text-2xl font-bold text-white flex items-center gap-2">
              <span className="p-2 rounded-xl bg-blue-500/10 border border-blue-500/20 text-blue-400">
                <Bot className="w-6 h-6" />
              </span>
              NexaBank AI Assistant
            </h1>
            <p className="text-xs text-slate-400 mt-1 flex items-center gap-1.5">
              <ShieldCheck className="w-3.5 h-3.5 text-emerald-400" />
              Read-only banking advisor & financial guide
            </p>
          </div>
          <Button variant="secondary" size="sm" onClick={clearChat} disabled={loading && messages.length === 0}>
            <RefreshCw className="w-4 h-4 mr-1.5" />
            New Chat
          </Button>
        </div>

        <Alert type="error" message={error} onClose={() => setError('')} />

        {/* Message Container */}
        <div
          ref={containerRef}
          className="flex-1 overflow-y-auto space-y-4 pr-2 pb-4 glass-card p-4 sm:p-6 rounded-2xl border border-white/10"
        >
          {messages.length === 0 ? (
            <div className="h-full flex flex-col items-center justify-center text-center px-4 py-8">
              <div className="w-14 h-14 rounded-2xl bg-gradient-to-br from-blue-600/20 to-cyan-500/20 border border-blue-500/30 flex items-center justify-center text-blue-400 mb-4 shadow-lg shadow-blue-500/10">
                <Sparkles className="w-7 h-7" />
              </div>
              <h2 className="text-lg font-semibold text-white mb-2">Welcome to NexaBank Assistant</h2>
              <p className="text-sm text-slate-400 max-w-md mb-6 leading-relaxed">
                Ask questions about your accounts, internal transfers, spending summaries, or general personal budgeting.
              </p>

              <div className="w-full max-w-md grid grid-cols-1 sm:grid-cols-2 gap-2">
                {STARTER_PROMPTS.map((prompt, i) => (
                  <button
                    key={i}
                    onClick={() => handleSendText(prompt)}
                    className="p-3 text-left rounded-xl bg-white/5 border border-white/10 hover:bg-white/10 hover:border-blue-500/40 transition-all text-xs text-slate-300 hover:text-white"
                  >
                    "{prompt}"
                  </button>
                ))}
              </div>
            </div>
          ) : (
            messages.map((msg, idx) => (
              <div
                key={idx}
                className={`flex gap-3 ${msg.from === 'user' ? 'justify-end' : 'justify-start'}`}
              >
                {msg.from === 'assistant' && (
                  <div className="w-8 h-8 rounded-lg bg-blue-500/15 border border-blue-500/30 text-blue-400 flex items-center justify-center flex-shrink-0 mt-0.5">
                    <Bot className="w-4 h-4" />
                  </div>
                )}

                <div
                  className={`rounded-2xl text-sm leading-relaxed ${
                    msg.from === 'user'
                      ? 'max-w-md bg-gradient-to-r from-blue-600 to-blue-500 text-white px-4 py-3 rounded-tr-sm shadow-md'
                      : 'max-w-2xl bg-slate-900/80 border border-slate-700/60 text-slate-100 p-4 sm:p-5 rounded-tl-sm shadow-xl'
                  }`}
                >
                  {msg.from === 'user' ? (
                    <div className="whitespace-pre-wrap">{msg.text}</div>
                  ) : (
                    <div>
                      <MarkdownContent content={msg.text} />

                      {/* Suggested Actions if any */}
                      {msg.suggestedActions && msg.suggestedActions.length > 0 && (
                        <div className="mt-3.5 pt-3 border-t border-white/10">
                          <span className="text-[11px] font-medium text-slate-400 uppercase tracking-wider block mb-2">
                            Suggested Actions:
                          </span>
                          <div className="flex flex-wrap gap-1.5">
                            {msg.suggestedActions.map((action, aIdx) => (
                              <button
                                key={aIdx}
                                onClick={() => handleActionClick(action)}
                                className="px-2.5 py-1 rounded-lg text-xs font-medium bg-blue-500/15 border border-blue-500/30 text-blue-300 hover:bg-blue-500/25 hover:border-blue-400 transition-colors"
                              >
                                {action}
                              </button>
                            ))}
                          </div>
                        </div>
                      )}

                      {/* Model & Disclaimer */}
                      {msg.disclaimer && (
                        <div className="mt-3 pt-2 text-[11px] text-slate-400 border-t border-white/5 leading-relaxed">
                          {msg.disclaimer}
                        </div>
                      )}
                    </div>
                  )}
                </div>

                {msg.from === 'user' && (
                  <div className="w-8 h-8 rounded-lg bg-blue-600/20 border border-blue-500/30 text-blue-300 flex items-center justify-center flex-shrink-0 mt-0.5">
                    <User className="w-4 h-4" />
                  </div>
                )}
              </div>
            ))
          )}

          {loading && (
            <div className="flex gap-3 justify-start animate-fade-in">
              <div className="w-8 h-8 rounded-lg bg-blue-500/15 border border-blue-500/30 text-blue-400 flex items-center justify-center flex-shrink-0">
                <Bot className="w-4 h-4" />
              </div>
              <div className="bg-slate-900/80 border border-slate-700/60 rounded-2xl rounded-tl-sm px-4 py-3 text-slate-300 text-sm flex items-center gap-2 shadow-lg">
                <span className="inline-block w-2 h-2 rounded-full bg-blue-400 animate-pulse"></span>
                <span className="inline-block w-2 h-2 rounded-full bg-cyan-400 animate-pulse delay-150"></span>
                <span className="inline-block w-2 h-2 rounded-full bg-emerald-400 animate-pulse delay-300"></span>
                <span className="text-xs text-slate-400 ml-1">NexaBank Assistant is thinking…</span>
              </div>
            </div>
          )}
        </div>

        {/* Input Bar */}
        <form onSubmit={handleSubmit} className="mt-3 flex gap-2 items-center">
          <Input
            id="assistant-input"
            placeholder="Ask NexaBank Assistant about balances, transfers, or budgeting tips…"
            value={input}
            onChange={(e) => setInput(e.target.value)}
            disabled={loading}
            className="flex-1"
          />
          <Button type="submit" disabled={loading || !input.trim()} loading={loading}>
            <Send className="w-4 h-4" />
          </Button>
        </form>
      </div>
    </MainLayout>
  );
}
