import { useRef, useState } from 'react';
import { Paperclip, SendHorizontal, Smile } from 'lucide-react';
import { IconButton } from '@/components/ui/IconButton';
import { useToast } from '@/components/ui/toastStore';
import { cn } from '@/lib/utils';
import { useChatStore } from '@/stores/useChatStore';
import { useRealtimeStore } from '@/stores/useRealtimeStore';
import type { Conversation } from '@/types';

interface MessageComposerProps {
  conversation: Conversation;
}

export function MessageComposer({ conversation }: MessageComposerProps) {
  const { toast } = useToast();
  const send = useChatStore((state) => state.send);
  const sendTyping = useRealtimeStore((state) => state.sendTyping);
  const [value, setValue] = useState('');
  const textareaRef = useRef<HTMLTextAreaElement>(null);

  function resize() {
    const element = textareaRef.current;
    if (!element) return;
    element.style.height = 'auto';
    element.style.height = `${Math.min(element.scrollHeight, 148)}px`;
  }

  function handleSend() {
    const text = value.trim();
    if (!text) return;

    // The store keeps an optimistic copy until the server confirms the stored message.
    setValue('');
    sendTyping(conversation.id, false);
    void send(conversation.id, text);
    requestAnimationFrame(() => {
      resize();
      textareaRef.current?.focus();
    });
  }

  function insertEmoji() {
    setValue((current) => `${current}🙂`);
    requestAnimationFrame(() => {
      resize();
      textareaRef.current?.focus();
    });
  }

  return (
    <div className="shrink-0 border-t border-white/[0.06] bg-ink-900/85 px-3 pb-2.5 pt-2.5 sm:px-5">
      <div className="mx-auto max-w-3xl">
        <div className="flex items-end gap-1.5">
          <IconButton
            label="Attach a file (out of scope)"
            onClick={() =>
              toast({
                title: 'Attachments are not part of this phase',
                description: 'Upload validation, size limits and storage are out of scope for now.',
                tone: 'info',
              })
            }
            className="mb-0.5"
          >
            <Paperclip className="h-[18px] w-[18px]" />
          </IconButton>

          <div className="flex-1 rounded-2xl border border-white/[0.08] bg-ink-850 px-3 py-2 transition-colors focus-within:border-brand-400/40 focus-within:ring-2 focus-within:ring-brand-500/10">
            <textarea
              ref={textareaRef}
              rows={1}
              value={value}
              onChange={(event) => {
                setValue(event.target.value);
                sendTyping(conversation.id, event.target.value.length > 0);
                resize();
              }}
              onBlur={() => sendTyping(conversation.id, false)}
              onKeyDown={(event) => {
                if (event.key === 'Enter' && !event.shiftKey) {
                  event.preventDefault();
                  handleSend();
                }
              }}
              maxLength={4000}
              placeholder={`Message ${conversation.title}…`}
              aria-label={`Message ${conversation.title}`}
              aria-describedby="composer-hint"
              className="scrollbar-slim block max-h-[148px] w-full resize-none bg-transparent text-[13.5px] leading-relaxed text-mist-100 placeholder:text-mist-500 focus:outline-none"
            />
          </div>

          <div className="mb-0.5 flex items-center gap-1">
            <span className="hidden sm:block">
              <IconButton label="Insert emoji" onClick={insertEmoji}>
                <Smile className="h-[18px] w-[18px]" />
              </IconButton>
            </span>
            <button
              type="button"
              onClick={handleSend}
              disabled={!value.trim()}
              aria-label="Send message"
              className={cn(
                'inline-flex h-9 w-9 items-center justify-center rounded-xl transition-all',
                value.trim()
                  ? 'bg-gradient-to-br from-brand-500 to-brand-600 text-white shadow-[0_8px_20px_-10px_rgba(124,108,247,0.9)] hover:from-brand-400 hover:to-brand-500'
                  : 'cursor-not-allowed bg-white/[0.05] text-mist-600',
              )}
            >
              <SendHorizontal className="h-[17px] w-[17px]" />
            </button>
          </div>
        </div>

        <div
          id="composer-hint"
          className="mt-1.5 flex items-center justify-between gap-3 px-1 text-[10px] text-mist-600"
        >
          <p>Enter to send · Shift + Enter for a new line</p>
          <p className="hidden sm:block">Saved to your conversation history</p>
        </div>
      </div>
    </div>
  );
}
