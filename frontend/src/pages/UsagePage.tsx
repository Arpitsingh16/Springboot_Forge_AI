import { Cpu, Eye, FolderKanban, Infinity as InfinityIcon } from 'lucide-react';
import { useEffect, useState } from 'react';
import { extractApiError } from '../api/client';
import { usageApi } from '../api/services';
import { AlertBanner, LoadingSpinner } from '../components/Ui';
import type { PlanLimits, UsageToday } from '../types/api';

function ProgressMeter({ used, limit, unlimited }: { used: number; limit: number; unlimited?: boolean }) {
  const pct = unlimited || limit <= 0 ? 0 : Math.min(100, Math.round((used / limit) * 100));
  return (
    <div className="mt-3">
      <div className="h-2.5 w-full overflow-hidden rounded-full bg-slate-800">
        <div
          className={`h-full rounded-full transition-all ${
            pct >= 90 ? 'bg-rose-500' : pct >= 70 ? 'bg-amber-400' : 'bg-indigo-500'
          }`}
          style={{ width: `${unlimited ? 8 : pct}%` }}
        />
      </div>
      <div className="mt-1.5 flex justify-between text-xs text-slate-400">
        <span>{used.toLocaleString()} used</span>
        <span>{unlimited ? 'Unlimited' : `${limit.toLocaleString()} limit`}</span>
      </div>
    </div>
  );
}

export function UsagePage() {
  const [usage, setUsage] = useState<UsageToday | null>(null);
  const [limits, setLimits] = useState<PlanLimits | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    (async () => {
      setLoading(true);
      setError(null);
      try {
        const [u, l] = await Promise.all([usageApi.today(), usageApi.limits()]);
        setUsage(u);
        setLimits(l);
      } catch (err) {
        setError(extractApiError(err, 'Failed to load usage metrics.'));
      } finally {
        setLoading(false);
      }
    })();
  }, []);

  if (loading) {
    return <LoadingSpinner label="Loading usage metrics..." />;
  }

  return (
    <div className="mx-auto max-w-5xl space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-white">Usage & Plan Limits</h1>
        <p className="mt-1 text-sm text-slate-400">
          Real-time daily AI token consumption and preview capacity for your account.
        </p>
      </div>

      {error && <AlertBanner message={error} onDismiss={() => setError(null)} />}

      {usage && limits && (
        <div className="grid gap-5 md:grid-cols-3">
          <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-6">
            <div className="flex items-center gap-2 text-sm font-medium text-slate-300">
              <Cpu className="h-4 w-4 text-indigo-400" />
              AI Tokens Today
            </div>
            <p className="mt-3 text-3xl font-bold text-white">{usage.tokensUsed.toLocaleString()}</p>
            <ProgressMeter
              used={usage.tokensUsed}
              limit={usage.tokensLimit}
              unlimited={limits.unlimitedAi}
            />
          </div>

          <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-6">
            <div className="flex items-center gap-2 text-sm font-medium text-slate-300">
              <Eye className="h-4 w-4 text-emerald-400" />
              Active Previews
            </div>
            <p className="mt-3 text-3xl font-bold text-white">{usage.previewsRunning}</p>
            <ProgressMeter used={usage.previewsRunning} limit={usage.previewsLimit} />
          </div>

          <div className="rounded-2xl border border-slate-800 bg-slate-900/70 p-6">
            <div className="flex items-center gap-2 text-sm font-medium text-slate-300">
              <FolderKanban className="h-4 w-4 text-amber-400" />
              Effective Plan
            </div>
            <p className="mt-3 text-3xl font-bold text-white">{limits.planName}</p>
            <div className="mt-4 space-y-1.5 text-xs text-slate-400">
              <p>Max projects: <strong className="text-slate-200">{limits.maxProjects}</strong></p>
              <p className="flex items-center gap-1">
                Unlimited AI:{' '}
                <strong className="inline-flex items-center gap-1 text-slate-200">
                  {limits.unlimitedAi ? (
                    <>
                      <InfinityIcon className="h-3.5 w-3.5 text-emerald-400" /> Yes
                    </>
                  ) : (
                    'No'
                  )}
                </strong>
              </p>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
