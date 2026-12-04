import { useMemo, useState, type ReactNode } from 'react';
import {
  AlertCircle,
  Check,
  CheckCheck,
  Clock3,
  Copy,
  CornerUpLeft,
  Flag,
  MoreHorizontal,
  Pencil,
  RotateCcw,
  SmilePlus,
  Trash2,
} from 'lucide-react';
import { AttachmentList } from '@/components/app/AttachmentList';
import { ReportMessageDialog } from '@/components/app/ReportMessageDialog';
import { ProfileAvatar } from '@/components/ui/ProfileAvatar';
import { useToast } from '@/components/ui/toastStore';
import { cn, formatTime } from '@/lib/utils';
import { useChatStore } from '@/stores/useChatStore';
import type { ChatMessage, MessageAttachment, MessageReaction, MessageReply } from '@/types';

const authorColors = [
  'text-brand-300',
  'text-accent-300',
  'text-rose-300',
  'text-amber-300',
  'text-emerald-300',
  'text-sky-300',
];

const QUICK_REACTIONS = ['👍', '❤️', '😂', '😮', '🙏', '🔥'];

function authorColor(id: string): string {
  const index = [...id].reduce((total, char) => total + char.charCodeAt(0), 0);
  return authorColors[index % authorColors.length]!;
}

interface MessageBubbleProps {
  message: ChatMessage;
  isMine: boolean;
  isGroup: boolean;
  compact: boolean;
  reactions?: MessageReaction[];
  reply?: MessageReply;
  attachments?: MessageAttachment[];
  currentUserId: string;
  onRetry?: (message: ChatMessage) => void;
  onReply?: (message: ChatMessage) => void;
  onReact?: (message: ChatMessage, emoji: string) => void;
  onJumpToMessage?: (messageId: string) => void;
}

export function MessageBubble({
  message,
  isMine,
  isGroup,
  compact,
  reactions = [],
  reply,
  attachments = [],
  currentUserId,
  onRetry,
  onReply,
  onReact,
  onJumpToMessage,
}: MessageBubbleProps) {
  const { toast } = useToast();
  const [pickerOpen, setPickerOpen] = useState(false);
  const [menuOpen, setMenuOpen] = useState(false);
  const [reportOpen, setReportOpen] = useState(false);
  const [editing, setEditing] = useState(false);
  const [draft, setDraft] = useState(message.content ?? '');

  const editMessage = useChatStore((state) => state.editMessage);
  const deleteMessage = useChatStore((state) => state.deleteMessage);

  const senderName = message.sender?.displayName ?? 'Sending…';
  const showAuthor = isGroup && !isMine && !compact;
  const failed = message.status === 'FAILED';
  const isDeleted = !!message.deletedAt;
  const isEdited = !!message.editedAt;
  const canInteract = !isDeleted && message.status !== 'SENDING' && !message.id.startsWith('local-');

  const grouped = useMemo(() => {
    const map = new Map<string, { count: number; mine: boolean }>();

    for (const reaction of reactions) {
      const entry = map.get(reaction.emoji) ?? { count: 0, mine: false };
      entry.count += 1;
      entry.mine = entry.mine || reaction.userId === currentUserId;
      map.set(reaction.emoji, entry);
    }

    return [...map.entries()];
  }, [reactions, currentUserId]);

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

  function react(emoji: string) {
    onReact?.(message, emoji);
    setPickerOpen(false);
    setMenuOpen(false);
  }

  async function saveEdit() {
    const next = draft.trim();
    if (!next || next === message.content) {
      setEditing(false);
      return;
    }

    await editMessage(message.conversationId, message.id, next);
    setEditing(false);
    toast({ title: 'Message updated', tone: 'success' });
  }

  async function removeMessage() {
    setMenuOpen(false);
    await deleteMessage(message.conversationId, message.id);
    toast({ title: 'Message deleted', tone: 'success' });
  }

  async function copyMessage() {
    try {
      await navigator.clipboard.writeText(message.content ?? '');
      toast({ title: 'Copied to clipboard', tone: 'success' });
    } catch {
      toast({ title: 'Could not copy message', tone: 'error' });
    }
    setMenuOpen(false);
  }

  return (
    <div
      id={`message-${message.id}`}
      className={cn(
        'group flex w-full scroll-mt-24 gap-2',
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

      {!isMine ? (
        <div className="flex items-center self-center">
          <MessageToolbar
            open={pickerOpen}
            menuOpen={menuOpen}
            canInteract={canInteract}
            onTogglePicker={() => setPickerOpen((value) => !value)}
            onToggleMenu={() => setMenuOpen((value) => !value)}
            onReply={() => onReply?.(message)}
            onReact={react}
            onCopy={() => void copyMessage()}
            onEdit={
              isMine && !isDeleted && message.content
                ? () => {
                    setDraft(message.content ?? '');
                    setEditing(true);
                    setMenuOpen(false);
                  }
                : undefined
            }
            onDelete={isMine && !isDeleted ? () => void removeMessage() : undefined}
            onReport={() => {
              setMenuOpen(false);
              setReportOpen(true);
            }}
            align="left"
          />
        </div>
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
            'relative w-fit max-w-full overflow-hidden px-3 py-2 text-[13px] leading-relaxed shadow-sm',
            isMine
              ? 'rounded-2xl rounded-br-md bg-gradient-to-br from-brand-600 to-brand-500 text-white shadow-[0_12px_28px_-18px_rgba(124,108,247,0.95)]'
              : 'rounded-2xl rounded-bl-md border border-white/[0.06] bg-ink-750/90 text-mist-100',
            failed && 'ring-1 ring-danger-400/50',
          )}
        >
          {reply ? (
            <button
              type="button"
              onClick={() => onJumpToMessage?.(reply.originalMessageId)}
              className={cn(
                'mb-1.5 flex w-full items-start gap-2 rounded-lg border-l-2 px-2 py-1 text-left text-[11px] transition-colors',
                isMine
                  ? 'border-white/60 bg-black/15 text-white/80 hover:bg-black/25'
                  : 'border-brand-400 bg-white/[0.04] text-mist-400 hover:bg-white/[0.07]',
              )}
            >
              <CornerUpLeft className="mt-0.5 h-3 w-3 shrink-0" aria-hidden="true" />
              <span className="line-clamp-2 break-words">{reply.quotedPreview || 'Original message'}</span>
            </button>
          ) : null}

          {!isDeleted ? <AttachmentList attachments={attachments} isMine={isMine} /> : null}

          {isDeleted ? (
            <p className="whitespace-pre-wrap break-words italic text-gray-500/80">
              This message was deleted
            </p>
          ) : editing ? (
            <div className="min-w-[220px]">
              <textarea
                value={draft}
                onChange={(event) => setDraft(event.target.value)}
                rows={2}
                maxLength={4000}
                autoFocus
                aria-label="Edit message"
                className="w-full resize-none rounded-lg bg-black/20 px-2 py-1 text-[13px] text-white placeholder:text-white/50 focus:outline-none"
              />
              <div className="mt-1 flex justify-end gap-1.5">
                <button
                  type="button"
                  onClick={() => {
                    setDraft(message.content ?? '');
                    setEditing(false);
                  }}
                  className="rounded-md px-2 py-0.5 text-[10.5px] text-white/70 hover:bg-white/10"
                >
                  Cancel
                </button>
                <button
                  type="button"
                  onClick={() => void saveEdit()}
                  disabled={!draft.trim()}
                  className="rounded-md bg-white/15 px-2 py-0.5 text-[10.5px] font-medium text-white hover:bg-white/25 disabled:opacity-50"
                >
                  Save
                </button>
              </div>
            </div>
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
            {isDeleted && (
              <span className="mt-0.5 text-[9px] text-gray-500/60 line-through">deleted</span>
            )}
          </div>
        </div>

        {grouped.length > 0 ? (
          <div className={cn('mt-1 flex flex-wrap gap-1', isMine ? 'justify-end' : 'justify-start')}>
            {grouped.map(([emoji, entry]) => (
              <button
                key={emoji}
                type="button"
                onClick={() => onReact?.(message, emoji)}
                aria-label={`${entry.mine ? 'Remove' : 'Add'} ${emoji} reaction`}
                className={cn(
                  'inline-flex items-center gap-1 rounded-full border px-1.5 py-0.5 text-[11px] transition-colors',
                  entry.mine
                    ? 'border-brand-400/50 bg-brand-500/20 text-brand-200'
                    : 'border-white/[0.08] bg-white/[0.04] text-mist-300 hover:border-white/20 hover:text-mist-100',
                )}
              >
                <span aria-hidden="true">{emoji}</span>
                <span>{entry.count}</span>
              </button>
            ))}
          </div>
        ) : null}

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

      {isMine ? (
        <div className="flex items-center self-center">
          <MessageToolbar
            open={pickerOpen}
            menuOpen={menuOpen}
            canInteract={canInteract}
            onTogglePicker={() => setPickerOpen((value) => !value)}
            onToggleMenu={() => setMenuOpen((value) => !value)}
            onReply={() => onReply?.(message)}
            onReact={react}
            onCopy={() => void copyMessage()}
            onEdit={
              isMine && !isDeleted && message.content
                ? () => {
                    setDraft(message.content ?? '');
                    setEditing(true);
                    setMenuOpen(false);
                  }
                : undefined
            }
            onDelete={isMine && !isDeleted ? () => void removeMessage() : undefined}
            onReport={() => {
              setMenuOpen(false);
              setReportOpen(true);
            }}
            align="right"
          />
        </div>
      ) : null}

      {reportOpen ? (
        <ReportMessageDialog message={message} onClose={() => setReportOpen(false)} />
      ) : null}
    </div>
  );
}

interface MessageToolbarProps {
  open: boolean;
  menuOpen: boolean;
  canInteract: boolean;
  align: 'left' | 'right';
  onTogglePicker: () => void;
  onToggleMenu: () => void;
  onReply: () => void;
  onReact: (emoji: string) => void;
  onCopy: () => void;
  onEdit?: () => void;
  onDelete?: () => void;
  onReport: () => void;
}

function MessageToolbar({
  open,
  menuOpen,
  canInteract,
  align,
  onTogglePicker,
  onToggleMenu,
  onReply,
  onReact,
  onCopy,
  onEdit,
  onDelete,
  onReport,
}: MessageToolbarProps) {
  if (!canInteract) return null;

  return (
    <div className="relative flex items-center gap-0.5 opacity-0 transition-opacity focus-within:opacity-100 group-hover:opacity-100">
      <ToolbarButton label="Add a reaction" onClick={onTogglePicker}>
        <SmilePlus className="h-3.5 w-3.5" />
      </ToolbarButton>
      <ToolbarButton label="Reply to message" onClick={onReply}>
        <CornerUpLeft className="h-3.5 w-3.5" />
      </ToolbarButton>
      <ToolbarButton label="More message actions" onClick={onToggleMenu}>
        <MoreHorizontal className="h-3.5 w-3.5" />
      </ToolbarButton>

      {open ? (
        <div
          className={cn(
            'absolute bottom-full z-30 mb-1 flex items-center gap-0.5 rounded-full border border-white/10 bg-ink-800 px-1.5 py-1 shadow-xl',
            align === 'right' ? 'right-0' : 'left-0',
          )}
          role="menu"
          aria-label="Reactions"
        >
          {QUICK_REACTIONS.map((emoji) => (
            <button
              key={emoji}
              type="button"
              onClick={() => onReact(emoji)}
              className="rounded-full px-1 py-0.5 text-base leading-none transition-transform hover:scale-125"
              aria-label={`React with ${emoji}`}
            >
              {emoji}
            </button>
          ))}
        </div>
      ) : null}

      {menuOpen ? (
        <div
          className={cn(
            'absolute bottom-full z-30 mb-1 w-36 overflow-hidden rounded-lg border border-white/10 bg-ink-800 py-1 shadow-xl',
            align === 'right' ? 'right-0' : 'left-0',
          )}
          role="menu"
        >
          <MenuItem onClick={onCopy}>
            <Copy className="h-3.5 w-3.5" aria-hidden="true" />
            Copy text
          </MenuItem>
          {onEdit ? (
            <MenuItem onClick={onEdit}>
              <Pencil className="h-3.5 w-3.5" aria-hidden="true" />
              Edit message
            </MenuItem>
          ) : null}
          {onDelete ? (
            <MenuItem onClick={onDelete} danger>
              <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
              Delete message
            </MenuItem>
          ) : null}
          <MenuItem onClick={onReport} danger>
            <Flag className="h-3.5 w-3.5" aria-hidden="true" />
            Report message
          </MenuItem>
        </div>
      ) : null}
    </div>
  );
}

function ToolbarButton({
  label,
  onClick,
  children,
}: {
  label: string;
  onClick: () => void;
  children: ReactNode;
}) {
  return (
    <button
      type="button"
      onClick={onClick}
      aria-label={label}
      className="flex h-6 w-6 items-center justify-center rounded-md text-mist-400 transition-colors hover:bg-white/[0.08] hover:text-mist-100"
    >
      {children}
    </button>
  );
}

function MenuItem({
  onClick,
  danger,
  children,
}: {
  onClick: () => void;
  danger?: boolean;
  children: ReactNode;
}) {
  return (
    <button
      type="button"
      role="menuitem"
      onClick={onClick}
      className={cn(
        'flex w-full items-center gap-2 px-3 py-1.5 text-left text-[11.5px] transition-colors',
        danger
          ? 'text-danger-400 hover:bg-danger-400/10'
          : 'text-mist-300 hover:bg-white/[0.06] hover:text-mist-100',
      )}
    >
      {children}
    </button>
  );
}
