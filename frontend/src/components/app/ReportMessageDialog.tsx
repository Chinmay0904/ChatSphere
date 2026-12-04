import { useState } from 'react';
import { Loader2, ShieldAlert, X } from 'lucide-react';
import { IconButton } from '@/components/ui/IconButton';
import { useToast } from '@/components/ui/toastStore';
import { reportMessageRequest } from '@/lib/api/moderation';
import { cn } from '@/lib/utils';
import type { ChatMessage } from '@/types';

const REASONS = ['Spam or scam', 'Harassment or bullying', 'Inappropriate content', 'Something else'];

interface ReportMessageDialogProps {
  message: ChatMessage;
  onClose: () => void;
}

export function ReportMessageDialog({ message, onClose }: ReportMessageDialogProps) {
  const { toast } = useToast();
  const [reason, setReason] = useState(REASONS[0]!);
  const [submitting, setSubmitting] = useState(false);

  async function submit() {
    setSubmitting(true);
    try {
      await reportMessageRequest(message.id, reason);
      toast({
        title: 'Report submitted',
        description: 'Thanks for flagging this. Your report is visible only to you.',
        tone: 'success',
      });
      onClose();
    } catch {
      toast({
        title: 'Could not submit report',
        description: 'You may have already reported this message.',
        tone: 'error',
      });
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="fixed inset-0 z-[60] flex items-center justify-center bg-ink-950/70 p-4 backdrop-blur-sm">
      <div
        role="dialog"
        aria-modal="true"
        aria-labelledby="report-title"
        className="w-full max-w-sm rounded-2xl border border-white/10 bg-ink-900 p-5 shadow-2xl"
      >
        <div className="flex items-start justify-between gap-3">
          <div className="flex items-center gap-2">
            <ShieldAlert className="h-4 w-4 text-danger-400" aria-hidden="true" />
            <h2 id="report-title" className="text-sm font-semibold text-white">
              Report message
            </h2>
          </div>
          <IconButton label="Close report dialog" onClick={onClose}>
            <X className="h-4 w-4" />
          </IconButton>
        </div>

        <p className="mt-2 line-clamp-2 rounded-lg border border-white/[0.06] bg-white/[0.03] px-3 py-2 text-[11.5px] text-mist-400">
          {message.content ?? 'Attachment'}
        </p>

        <fieldset className="mt-4 space-y-2">
          <legend className="mb-1 text-[11px] font-medium uppercase tracking-wider text-mist-500">
            Reason
          </legend>
          {REASONS.map((option) => (
            <label
              key={option}
              className={cn(
                'flex cursor-pointer items-center gap-2 rounded-lg border px-3 py-2 text-[12px] transition-colors',
                reason === option
                  ? 'border-brand-400/40 bg-brand-500/10 text-mist-100'
                  : 'border-white/[0.07] text-mist-400 hover:border-white/15 hover:text-mist-200',
              )}
            >
              <input
                type="radio"
                name="report-reason"
                value={option}
                checked={reason === option}
                onChange={() => setReason(option)}
                className="accent-brand-500"
              />
              {option}
            </label>
          ))}
        </fieldset>

        <div className="mt-5 flex justify-end gap-2">
          <button
            type="button"
            onClick={onClose}
            className="rounded-lg border border-white/10 px-3 py-1.5 text-xs font-medium text-mist-300 hover:bg-white/[0.05]"
          >
            Cancel
          </button>
          <button
            type="button"
            onClick={() => void submit()}
            disabled={submitting}
            className="inline-flex items-center gap-1.5 rounded-lg bg-danger-400 px-3 py-1.5 text-xs font-semibold text-ink-950 hover:bg-danger-400/90 disabled:opacity-60"
          >
            {submitting ? <Loader2 className="h-3 w-3 animate-spin" aria-hidden="true" /> : null}
            Submit report
          </button>
        </div>
      </div>
    </div>
  );
}
