import React, { useState, useRef, useEffect } from 'react';
import { 
  Sparkles, 
  X, 
  Send, 
  RotateCcw, 
  User, 
  Cpu, 
  ArrowRight, 
  Database, 
  AlertCircle
} from 'lucide-react';
import { aiApi, AiChatMessage, AiStructuredResponse } from '../api/ai.api';

interface ChatTurn {
  id: string;
  role: 'user' | 'assistant';
  text?: string;
  structured?: AiStructuredResponse;
  timestamp: Date;
}

const SUGGESTED_PROMPTS = [
  'Why is my top career match recommended for me?',
  'What should I prioritize to close my largest skill gap?',
  'Explain my adaptive roadmap sequence and milestones.',
  'How do current market hiring trends impact my path?'
];

export const AiAssistantWidget: React.FC = () => {
  const [isOpen, setIsOpen] = useState(false);
  const [input, setInput] = useState('');
  const [isLoading, setIsLoading] = useState(false);
  const [turns, setTurns] = useState<ChatTurn[]>([]);
  const [error, setError] = useState<string | null>(null);

  const messagesEndRef = useRef<HTMLDivElement>(null);
  const inputRef = useRef<HTMLInputElement>(null);

  useEffect(() => {
    if (isOpen) {
      setTimeout(() => inputRef.current?.focus(), 150);
    }
  }, [isOpen]);

  useEffect(() => {
    messagesEndRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [turns, isLoading]);

  const handleSend = async (messageToSend?: string) => {
    const question = (messageToSend || input).trim();
    if (!question || isLoading) return;

    setError(null);
    setInput('');

    const userTurn: ChatTurn = {
      id: `u-${Date.now()}`,
      role: 'user',
      text: question,
      timestamp: new Date()
    };

    const newTurns = [...turns, userTurn];
    setTurns(newTurns);
    setIsLoading(true);

    try {
      // Build history for backend bounded context (last 4 turns)
      const historyPayload: AiChatMessage[] = newTurns.slice(-5, -1).map(t => ({
        role: t.role,
        content: t.text || t.structured?.summary || ''
      }));

      const res = await aiApi.askAssistant(question, historyPayload);

      const assistantTurn: ChatTurn = {
        id: `a-${Date.now()}`,
        role: 'assistant',
        structured: res,
        timestamp: new Date()
      };

      setTurns(prev => [...prev, assistantTurn]);
    } catch (err: any) {
      setError(err?.message || 'Failed to reach SkillPilot AI assistant.');
    } finally {
      setIsLoading(false);
    }
  };

  const handleReset = () => {
    setTurns([]);
    setError(null);
    setInput('');
  };

  return (
    <>
      {/* Floating Trigger Button */}
      {!isOpen && (
        <button
          onClick={() => setIsOpen(true)}
          className="fixed bottom-6 right-6 z-40 flex items-center gap-2 px-4 py-3 bg-gradient-to-r from-indigo-600 via-indigo-700 to-cyan-600 hover:from-indigo-500 hover:to-cyan-500 text-white rounded-full shadow-xl shadow-indigo-500/25 transition-all duration-200 hover:scale-105 cursor-pointer font-sans"
          aria-label="Open SkillPilot AI Assistant"
        >
          <div className="w-6 h-6 rounded-full bg-white/20 flex items-center justify-center">
            <Sparkles className="w-3.5 h-3.5 text-cyan-200 animate-pulse" />
          </div>
          <span className="text-xs font-bold tracking-wide">Ask SkillPilot</span>
        </button>
      )}

      {/* Slide-over Assistant Drawer / Dialog */}
      {isOpen && (
        <div className="fixed inset-0 z-50 flex justify-end bg-slate-950/60 backdrop-blur-xs animate-in fade-in duration-200">
          <div 
            className="w-full max-w-lg bg-slate-900 border-l border-slate-800 h-full flex flex-col shadow-2xl animate-in slide-in-from-right duration-200 text-slate-100"
            role="dialog"
            aria-modal="true"
          >
            {/* Drawer Header */}
            <div className="px-5 py-4 border-b border-slate-800 bg-slate-950/80 flex items-center justify-between shrink-0">
              <div className="flex items-center gap-3">
                <div className="w-9 h-9 rounded-xl bg-gradient-to-tr from-indigo-600 to-cyan-500 flex items-center justify-center text-white shadow-md shadow-indigo-500/20">
                  <Sparkles className="w-5 h-5" />
                </div>
                <div>
                  <div className="flex items-center gap-2">
                    <h3 className="text-sm font-bold text-white tracking-tight">Ask SkillPilot</h3>
                    <span className="text-[10px] font-mono text-cyan-400 bg-cyan-950/60 border border-cyan-800/80 px-1.5 py-0.2 rounded">
                      Grounded AI
                    </span>
                  </div>
                  <p className="text-[11px] text-slate-400">
                    Context-aware guidance across careers, skills & roadmap
                  </p>
                </div>
              </div>

              <div className="flex items-center gap-1">
                {turns.length > 0 && (
                  <button
                    onClick={handleReset}
                    className="p-1.5 text-slate-400 hover:text-slate-200 hover:bg-slate-800 rounded-lg transition"
                    title="Reset conversation"
                  >
                    <RotateCcw className="w-4 h-4" />
                  </button>
                )}
                <button
                  onClick={() => setIsOpen(false)}
                  className="p-1.5 text-slate-400 hover:text-white hover:bg-slate-800 rounded-lg transition"
                  title="Close Assistant"
                >
                  <X className="w-5 h-5" />
                </button>
              </div>
            </div>

            {/* Invariant Banner */}
            <div className="px-4 py-2 bg-indigo-950/40 border-b border-indigo-900/50 text-[11px] text-indigo-300 flex items-center gap-2">
              <span className="w-1.5 h-1.5 rounded-full bg-cyan-400 shrink-0" />
              <span>Grounded strictly in your verified assessment and current market telemetry.</span>
            </div>

            {/* Conversation Flow */}
            <div className="flex-1 overflow-y-auto p-4 space-y-4">
              {turns.length === 0 && (
                <div className="py-6 space-y-4 text-center">
                  <div className="w-12 h-12 rounded-2xl bg-slate-800/80 border border-slate-700 mx-auto flex items-center justify-center text-indigo-400">
                    <Sparkles className="w-6 h-6" />
                  </div>
                  <div className="space-y-1">
                    <p className="text-sm font-bold text-white">How can I assist your career navigation?</p>
                    <p className="text-xs text-slate-400 max-w-xs mx-auto">
                      Ask me about your match reasons, key skill gaps, milestone sequencing, or verified learning resources.
                    </p>
                  </div>

                  {/* Starter Suggestions */}
                  <div className="pt-2 space-y-2 text-left">
                    <p className="text-[10px] font-bold text-slate-500 uppercase tracking-wider px-1">
                      Suggested Questions
                    </p>
                    {SUGGESTED_PROMPTS.map((prompt, idx) => (
                      <button
                        key={idx}
                        onClick={() => handleSend(prompt)}
                        className="w-full text-left p-2.5 rounded-xl bg-slate-800/60 hover:bg-slate-800 border border-slate-700/60 text-xs text-slate-300 hover:text-white transition flex items-center justify-between group cursor-pointer"
                      >
                        <span>{prompt}</span>
                        <ArrowRight className="w-3.5 h-3.5 text-slate-500 group-hover:text-cyan-400 transition" />
                      </button>
                    ))}
                  </div>
                </div>
              )}

              {turns.map((turn) => (
                <div key={turn.id} className="space-y-2">
                  {turn.role === 'user' ? (
                    <div className="flex items-start justify-end gap-2">
                      <div className="max-w-[85%] rounded-2xl rounded-tr-xs bg-indigo-600 px-4 py-2.5 text-xs text-white shadow-md">
                        {turn.text}
                      </div>
                      <div className="w-7 h-7 rounded-lg bg-indigo-800 flex items-center justify-center text-white shrink-0 mt-0.5">
                        <User className="w-4 h-4" />
                      </div>
                    </div>
                  ) : (
                    <div className="flex items-start gap-2.5">
                      <div className="w-7 h-7 rounded-lg bg-gradient-to-tr from-indigo-600 to-cyan-500 flex items-center justify-center text-white shrink-0 mt-0.5 shadow-xs">
                        <Sparkles className="w-4 h-4" />
                      </div>
                      <div className="max-w-[90%] space-y-2.5">
                        {turn.structured ? (
                          <div className="p-4 rounded-2xl rounded-tl-xs bg-slate-800/80 border border-slate-700 space-y-3 text-xs">
                            {/* Title & Badge */}
                            <div className="flex items-center justify-between gap-2 border-b border-slate-700/60 pb-2">
                              <span className="font-bold text-white text-xs">
                                {turn.structured.title}
                              </span>
                              <div className="flex items-center gap-1.5">
                                <span className={`text-[9px] font-mono font-semibold px-1.5 py-0.2 rounded border ${
                                  turn.structured.source === 'DETERMINISTIC_FALLBACK' || turn.structured.source === 'DETERMINISTIC_FALLBACK_RULE_ENGINE'
                                    ? 'bg-amber-950/60 text-amber-300 border-amber-800/80'
                                    : 'bg-emerald-950/60 text-emerald-300 border-emerald-800/80'
                                }`}>
                                  {turn.structured.source || 'GEMINI'}
                                </span>
                                {turn.structured.providerStatus && (
                                  <span className={`text-[9px] font-mono px-1.5 py-0.2 rounded border ${
                                    turn.structured.providerStatus === 'CONNECTED'
                                      ? 'bg-emerald-950/40 text-emerald-300 border-emerald-800/60'
                                      : 'bg-amber-950/40 text-amber-300 border-amber-800/60'
                                  }`}>
                                    {turn.structured.providerStatus}
                                  </span>
                                )}
                              </div>
                            </div>

                            {/* Summary */}
                            <p className="text-slate-200 leading-relaxed font-medium">
                              {turn.structured.summary}
                            </p>

                            {/* Key Points */}
                            {turn.structured.keyPoints && turn.structured.keyPoints.length > 0 && (
                              <div className="space-y-1.5 pt-1">
                                {turn.structured.keyPoints.map((pt, pIdx) => (
                                  <div key={pIdx} className="flex items-start gap-2 text-slate-300">
                                    <span className="text-cyan-400 font-bold select-none">•</span>
                                    <span className="leading-relaxed">{pt}</span>
                                  </div>
                                ))}
                              </div>
                            )}

                            {/* Next Step */}
                            {turn.structured.nextStep && (
                              <div className="p-2.5 rounded-lg bg-indigo-950/60 border border-indigo-800/80 text-cyan-200 flex items-start gap-2">
                                <ArrowRight className="w-3.5 h-3.5 text-cyan-400 shrink-0 mt-0.5" />
                                <span className="leading-relaxed font-medium">{turn.structured.nextStep}</span>
                              </div>
                            )}

                            {/* Grounded Facts Footer */}
                            {turn.structured.groundedFacts && turn.structured.groundedFacts.length > 0 && (
                              <div className="pt-2 border-t border-slate-700/60 text-[10px] text-slate-400 space-y-1">
                                <div className="flex items-center gap-1 font-semibold text-slate-300">
                                  <Database className="w-3 h-3 text-cyan-400" />
                                  <span>Grounded Facts Referenced</span>
                                </div>
                                <div className="font-mono text-slate-400 space-y-0.5">
                                  {turn.structured.groundedFacts.slice(0, 3).map((f, fIdx) => (
                                    <div key={fIdx}>- {f}</div>
                                  ))}
                                </div>
                              </div>
                            )}

                            {/* Telemetry metadata */}
                            <div className="flex items-center justify-between text-[9px] font-mono text-slate-500 pt-1">
                              <span>
                                {turn.structured.source && `${turn.structured.source} • `}
                                {turn.structured.model && `${turn.structured.model} • `}
                                {turn.structured.latencyMs ? `${turn.structured.latencyMs}ms` : ''}
                              </span>
                              <span>{turn.structured.cached ? 'cached' : (turn.structured.providerStatus || 'live')}</span>
                            </div>
                          </div>
                        ) : (
                          <div className="p-3.5 rounded-2xl rounded-tl-xs bg-slate-800 text-xs text-slate-200">
                            {turn.text}
                          </div>
                        )}
                      </div>
                    </div>
                  )}
                </div>
              ))}

              {isLoading && (
                <div className="flex items-start gap-2.5">
                  <div className="w-7 h-7 rounded-lg bg-gradient-to-tr from-indigo-600 to-cyan-500 flex items-center justify-center text-white shrink-0 mt-0.5">
                    <Sparkles className="w-4 h-4 animate-spin" />
                  </div>
                  <div className="p-3 rounded-2xl rounded-tl-xs bg-slate-800/80 border border-slate-700 text-xs text-slate-400 flex items-center gap-2">
                    <Cpu className="w-4 h-4 animate-pulse text-indigo-400" />
                    <span>Grounding response in your verified profile...</span>
                  </div>
                </div>
              )}

              {error && (
                <div className="p-3 rounded-xl bg-rose-950/60 border border-rose-800 text-xs text-rose-300 flex items-start gap-2">
                  <AlertCircle className="w-4 h-4 text-rose-400 shrink-0 mt-0.5" />
                  <div>
                    <p className="font-semibold text-rose-200">Assistant Notice</p>
                    <p>{error}</p>
                  </div>
                </div>
              )}

              <div ref={messagesEndRef} />
            </div>

            {/* Input Bar */}
            <div className="p-3 border-t border-slate-800 bg-slate-950/80 shrink-0">
              <form
                onSubmit={(e) => {
                  e.preventDefault();
                  handleSend();
                }}
                className="flex items-center gap-2"
              >
                <input
                  ref={inputRef}
                  type="text"
                  value={input}
                  onChange={(e) => setInput(e.target.value)}
                  placeholder="Ask about careers, skill gaps, or roadmaps..."
                  disabled={isLoading}
                  className="flex-1 bg-slate-900 border border-slate-700 focus:border-indigo-500 rounded-xl px-3.5 py-2.5 text-xs text-white placeholder-slate-500 focus:outline-hidden transition"
                />
                <button
                  type="submit"
                  disabled={!input.trim() || isLoading}
                  className="p-2.5 bg-indigo-600 hover:bg-indigo-500 disabled:bg-slate-800 disabled:text-slate-600 text-white rounded-xl transition cursor-pointer shadow-xs shrink-0"
                  title="Send question"
                >
                  <Send className="w-4 h-4" />
                </button>
              </form>
            </div>
          </div>
        </div>
      )}
    </>
  );
};
