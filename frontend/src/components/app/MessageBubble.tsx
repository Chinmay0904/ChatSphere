import { AlertCircle, Check, CheckCheck, Clock3, RotateCcw } from 'lucide-react';
import { ProfileAvatar } from '@/components/ui/ProfileAvatar';
import { cn, formatTime } from '@/lib/utils';
import type { ChatMessage } from '@/types';

const authorColors = [
  'text-brand-300',
  'text-accent-300',
  'text-rose-300',
  'text-amber-300',
  'text-emerald-300',
  'text-sky-300',
];

function authorColor(id: string): string {
  const index = [...id].reduce((total, char) => total + char.charCodeAt(0), 0);
  return authorColors[index % authorColors.length]!;
}

interface MessageBubbleProps {
  message: ChatMessage;
  isMine: boolean;
  isGroup: boolean;
  compact: boolean;
  onRetry?: (message: ChatMessage) => void;
}

export function MessageBubble({
  message,
  isMine,
  isGroup,
  compact,
  onRetry,
}: MessageBubbleProps) {
  const senderName = message.sender?.displayName ?? 'Sending…';
  const showAuthor = isGroup && !isMine && !compact;
  const failed = message.status === 'FAILED';
  const isDeleted = !!message.deletedAt;
  const isEdited = !!message.editedAt;

  const statusIcon =
    message.status === 'FAILED' ? (
      <AlertCircle className="h-3 w-3 text-danger-400" aria-label="Failed to send" />
    ) : message.status === 'SENDING' ? (
      <Clock3 className="h-3 w-3 text-white/60" aria-label="Sending" />
    ) : message.status === 'READ' ? (
      <CheckCheck className="h-3.5 w-3.5 text-accent-300" aria-label="Read" />
    ) : message.status === 'DELIVERED' ? (
      <CheckCheck className="h-3.5 w-3.5 text-white/60" aria-label="Delivered" />
    ) : (
      <Check className="h-3 w-3 text-white/60" aria-label="Sent" />
    );

  return (
    <div
      className={cn(
        'flex w-full gap-2',
        isMine ? 'justify-end' : 'justify-start',
        compact ? 'mt-0.5' : 'mt-3',
      )}
    >
      {!isMine ? (
        showAuthor ? (
          <ProfileAvatar
            name={senderName}
            src={message.sender?.avatarUrl}
            size="sm"
            className="mt-0.5"
          />
        ) : (
          <span className="w-8 shrink-0" aria-hidden="true" />
        )
      ) : null}

      <div className={cn('flex max-w-[86%] flex-col sm:max-w-[70%]', isMine && 'items-end')}>
        {showAuthor ? (
          <p
            className={cn(
              'mb-1 ml-1 text-[11px] font-medium',
              authorColor(message.sender?.id ?? 'unknown'),
            )}
          >
            {senderName}
          </p>
        ) : null}

        <div
          className={cn(
            'relative w-fit max-w-full px-3 py-2 text-[13px] leading-relaxed shadow-sm',
            isMine
              ? 'rounded-2xl rounded-br-md bg-gradient-to-br from-brand-600 to-brand-500 text-white shadow-[0_12px_28px_-18px_rgba(124,108,247,0.95)]'
              : 'rounded-2xl rounded-bl-md border border-white/[0.06] bg-ink-750/90 text-mist-100',
            failed && 'ring-1 ring-danger-400/50',
          )}
        >
          {isDeleted ? (
            <p className="whitespace-pre-wrap break-words italic text-gray-500/80">This message was deleted</p>
          ) : message.content ? (
            <p className="whitespace-pre-wrap break-words">{message.content}</p>
          ) : null}

          <div
            className={cn(
              'mt-1 flex items-center justify-end gap-1 text-[10px]',
              isMine ? 'text-white/60' : 'text-mist-500',
            )}
          >
            <time dateTime={message.createdAt}>{formatTime(message.createdAt)}</time>
            {isMine ? statusIcon : null}
            {isEdited && <span className="mt-0.5 text-[9px] text-brand-400/80">edited</span>}
            {isDeleted && <span className="mt-0.5 text-[9px] text-gray-500/60 line-through">deleted</span>}
          </div>
        </div>

        {isMine && isGroup && (message.readCount ?? 0) > 0 ? (
          <span className="mt-0.5 pr-1 text-[9.5px] text-mist-500">
            Read by {message.readCount} of {message.recipientCount ?? 0}
          </span>
        ) : null}

        {failed ? (
          <div className="mt-1 flex items-center gap-1.5">
            <span className="text-[10px] text-danger-400">Not sent</span>
            {onRetry ? (
              <button
                type="button"
                onClick={() => onRetry(message)}
                className="inline-flex items-center gap-1 rounded-md px-1.5 py-0.5 text-[10px] font-medium text-mist-200 transition-colors hover:bg-white/[0.06]"
              >
                <RotateCcw className="h-2.5 w-2.5" aria-hidden="true" />
                Retry
              </button>
            ) : null}
          </div>
        ) : null}
      </div>
    </div>
  );
}
