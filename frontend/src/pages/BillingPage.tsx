import { Check, ExternalLink, Loader2 } from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import { extractApiError } from '../api/client';
import { billingApi } from '../api/services';
import { AlertBanner, LoadingSpinner } from '../components/Ui';
import type { Plan, Subscription } from '../types/api';

export function BillingPage() {
  const [plans, setPlans] = useState<Plan[]>([]);
  const [subscription, setSubscription] = useState<Subscription | null>(null);
  const [loading, setLoading] = useState(true);
  const [busyPlanId, setBusyPlanId] = useState<number | null>(null);
  const [portalBusy, setPortalBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const loadBilling = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [planList, currentSub] = await Promise.all([billingApi.plans(), billingApi.subscription()]);
      setPlans(planList);
      setSubscription(currentSub);
    } catch (err) {
      setError(extractApiError(err, 'Failed to load billing details.'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadBilling();
  }, [loadBilling]);

  const handleCheckout = async (plan: Plan) => {
    setBusyPlanId(plan.id);
    setError(null);
    setNotice(null);
    try {
      const { checkoutUrl } = await billingApi.checkout(plan.id);
      setNotice(`Checkout session created: ${checkoutUrl}`);
    } catch (err) {
      setError(extractApiError(err, 'Checkout failed.'));
    } finally {
      setBusyPlanId(null);
    }
  };

  const handlePortal = async () => {
    setPortalBusy(true);
    setError(null);
    setNotice(null);
    try {
      const { portalUrl } = await billingApi.portal();
      setNotice(`Billing portal session ready: ${portalUrl}`);
    } catch (err) {
      setError(extractApiError(err, 'Unable to open billing portal.'));
    } finally {
      setPortalBusy(false);
    }
  };

  if (loading) {
    return <LoadingSpinner label="Loading plans & subscription..." />;
  }

  return (
    <div className="mx-auto max-w-5xl space-y-6">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="text-2xl font-bold text-white">Subscription & Plans</h1>
          <p className="mt-1 text-sm text-slate-400">
            Manage your workspace plan, quotas, and Stripe billing portal.
          </p>
        </div>
        <button
          type="button"
          disabled={portalBusy}
          onClick={() => void handlePortal()}
          className="inline-flex items-center justify-center gap-2 rounded-lg border border-slate-700 bg-slate-900 px-4 py-2 text-sm font-medium text-slate-200 hover:bg-slate-800 disabled:opacity-60"
        >
          {portalBusy ? <Loader2 className="h-4 w-4 animate-spin" /> : <ExternalLink className="h-4 w-4" />}
          Customer Portal
        </button>
      </div>

      {error && <AlertBanner message={error} onDismiss={() => setError(null)} />}
      {notice && <AlertBanner variant="info" message={notice} onDismiss={() => setNotice(null)} />}

      {subscription && (
        <div className="rounded-2xl border border-indigo-500/30 bg-indigo-500/10 p-5">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <p className="text-xs font-semibold tracking-wider text-indigo-300 uppercase">Current Plan</p>
              <p className="mt-1 text-xl font-bold text-white">
                {subscription.plan.name}{' '}
                <span className="text-sm font-normal text-indigo-200">({subscription.plan.price})</span>
              </p>
            </div>
            <span className="rounded-full border border-emerald-500/30 bg-emerald-500/15 px-3 py-1 text-xs font-semibold text-emerald-300">
              {subscription.status}
            </span>
          </div>
          <p className="mt-2 text-xs text-slate-300">
            Tokens used this cycle:{' '}
            <strong className="text-white">{subscription.tokensUsedThisCycle.toLocaleString()}</strong>
          </p>
        </div>
      )}

      <div className="grid gap-5 md:grid-cols-3">
        {plans.map((plan) => {
          const isCurrent = subscription?.plan.id === plan.id;
          return (
            <div
              key={plan.id}
              className={`flex flex-col justify-between rounded-2xl border p-6 ${
                isCurrent
                  ? 'border-indigo-500 bg-slate-900 shadow-lg shadow-indigo-500/10'
                  : 'border-slate-800 bg-slate-900/70'
              }`}
            >
              <div>
                <h2 className="text-lg font-bold text-white">{plan.name}</h2>
                <p className="mt-2 text-3xl font-extrabold text-white">{plan.price}</p>
                <ul className="mt-5 space-y-2.5 text-sm text-slate-300">
                  <li className="flex items-center gap-2">
                    <Check className="h-4 w-4 text-emerald-400" />
                    Up to {plan.maxProjects} active {plan.maxProjects === 1 ? 'project' : 'projects'}
                  </li>
                  <li className="flex items-center gap-2">
                    <Check className="h-4 w-4 text-emerald-400" />
                    {plan.unlimitedAi
                      ? 'Unlimited AI generations'
                      : `${plan.maxTokensPerDay.toLocaleString()} tokens / day`}
                  </li>
                  <li className="flex items-center gap-2">
                    <Check className="h-4 w-4 text-emerald-400" />
                    {plan.maxPreviews} concurrent {plan.maxPreviews === 1 ? 'preview' : 'previews'}
                  </li>
                </ul>
              </div>

              <button
                type="button"
                disabled={isCurrent || busyPlanId === plan.id}
                onClick={() => void handleCheckout(plan)}
                className={`mt-6 flex w-full items-center justify-center gap-2 rounded-lg px-4 py-2.5 text-sm font-semibold transition ${
                  isCurrent
                    ? 'cursor-default border border-indigo-500/40 bg-indigo-500/15 text-indigo-200'
                    : 'bg-indigo-600 text-white hover:bg-indigo-500 disabled:opacity-60'
                }`}
              >
                {busyPlanId === plan.id && <Loader2 className="h-4 w-4 animate-spin" />}
                {isCurrent ? 'Current plan' : `Choose ${plan.name}`}
              </button>
            </div>
          );
        })}
      </div>
    </div>
  );
}
