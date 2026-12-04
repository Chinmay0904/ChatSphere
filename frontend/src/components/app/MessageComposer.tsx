import { useEffect, useRef, useState } from 'react';
import {
  CornerUpLeft,
  Loader2,
  Mic,
  Paperclip,
  SendHorizontal,
  Smile,
  Sparkles,
  Square,
  X,
} from 'lucide-react';
import { IconButton } from '@/components/ui/IconButton';
import { useToast } from '@/components/ui/toastStore';
import { createReplyRequest } from '@/lib/api/replies';
import { queryClient } from '@/lib/queryClient';
import { buildSuggestions } from '@/lib/suggestions';
import { cn } from '@/lib/utils';
import { useAuthStore } from '@/stores/useAuthStore';
import { useChatStore } from '@/stores/useChatStore';
import { useRealtimeStore } from '@/stores/useRealtimeStore';
import type { ChatMessage, Conversation } from '@/types';

const MAX_FILE_BYTES = 50 * 1024 * 1024;

interface MessageComposerProps {
  conversation: Conversation;
  lastMessage?: ChatMessage | null;
}

export function MessageComposer({ conversation, lastMessage }: MessageComposerProps) {
  const { toast } = useToast();
  const send = useChatStore((state) => state.send);
  const sendAttachment = useChatStore((state) => state.sendAttachment);
  const replyingTo = useChatStore((state) => state.replyingTo);
  const setReplyingTo = useChatStore((state) => state.setReplyingTo);
  const sendTyping = useRealtimeStore((state) => state.sendTyping);
  const currentUserId = useAuthStore((state) => state.user?.id ?? '');

  const [value, setValue] = useState('');
  const [uploading, setUploading] = useState(false);
  const [recording, setRecording] = useState(false);
  const [recordSeconds, setRecordSeconds] = useState(0);
  const [suggestionsDismissed, setSuggestionsDismissed] = useState(false);

  const textareaRef = useRef<HTMLTextAreaElement>(null);
  const fileInputRef = useRef<HTMLInputElement>(null);
  const recorderRef = useRef<MediaRecorder | null>(null);
  const streamRef = useRef<MediaStream | null>(null);
  const chunksRef = useRef<BlobPart[]>([]);
  const timerRef = useRef<number | null>(null);
  const startedAtRef = useRef(0);

  const suggestions = buildSuggestions(
    lastMessage,
    conversation.type === 'GROUP',
    currentUserId,
  );
  const showSuggestions =
    !suggestionsDismissed && !replyingTo && !recording && suggestions.length > 0;
  // Keep the row mounted while typing: collapsing it would move the send button under the
  // pointer, which turns one click on a suggestion into an accidental send.
  const chipsHidden = value.trim().length > 0;

  useEffect(() => {
    return () => {
      if (timerRef.current !== null) window.clearInterval(timerRef.current);
      streamRef.current?.getTracks().forEach((track) => track.stop());
      recorderRef.current?.stream.getTracks().forEach((track) => track.stop());
    };
  }, []);

  function resize() {
    const element = textareaRef.current;
    if (!element) return;
    element.style.height = 'auto';
    element.style.height = `${Math.min(element.scrollHeight, 148)}px`;
  }

  function focusComposer() {
    requestAnimationFrame(() => {
      resize();
      textareaRef.current?.focus();
    });
  }

  async function handleSend() {
    const text = value.trim();
    if (!text) return;

    const replyTarget = replyingTo;
    setValue('');
    setReplyingTo(null);
    sendTyping(conversation.id, false);

    // The store keeps an optimistic copy until the server confirms the stored message.
    const stored = await send(conversation.id, text);

    if (stored && replyTarget) {
      try {
        await createReplyRequest(stored.id, replyTarget.id);
        await queryClient.invalidateQueries({ queryKey: ['replies', conversation.id] });
      } catch {
        toast({
          title: 'Reply link not saved',
          description: 'The message was sent, but it is not linked to the original.',
          tone: 'warning',
        });
      }
    }

    focusComposer();
  }

  async function handleFiles(files: FileList | null) {
    const file = files?.[0];
    if (!file) return;

    if (file.size > MAX_FILE_BYTES) {
      toast({
        title: 'File is too large',
        description: 'Attachments must be 50 MB or smaller.',
        tone: 'error',
      });
      return;
    }

    setUploading(true);
    try {
      await sendAttachment(conversation.id, file);
      toast({ title: 'Attachment sent', tone: 'success' });
    } catch {
      toast({
        title: 'Could not send attachment',
        description: 'Check the file type and try again.',
        tone: 'error',
      });
    } finally {
      setUploading(false);
      if (fileInputRef.current) fileInputRef.current.value = '';
    }
  }

  async function startRecording() {
    if (typeof MediaRecorder === 'undefined' || !navigator.mediaDevices?.getUserMedia) {
      toast({ title: 'Voice recording is not supported in this browser', tone: 'error' });
      return;
    }

    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
      const recorder = new MediaRecorder(stream);
      chunksRef.current = [];
      startedAtRef.current = Date.now();

      recorder.ondataavailable = (event) => {
        if (event.data.size > 0) chunksRef.current.push(event.data);
      };

      recorder.onstop = () => {
        stream.getTracks().forEach((track) => track.stop());
        if (timerRef.current !== null) window.clearInterval(timerRef.current);
        timerRef.current = null;
        setRecordSeconds(0);
        setRecording(false);

        const durationMs = Date.now() - startedAtRef.current;
        const blob = new Blob(chunksRef.current, {
          type: recorder.mimeType || 'audio/webm',
        });

        if (blob.size === 0 || durationMs < 700) {
          toast({ title: 'Recording too short', tone: 'info' });
          return;
        }

        const file = new File([blob], `voice-${Date.now()}.webm`, {
          type: blob.type,
        });

        setUploading(true);
        void sendAttachment(conversation.id, file, { durationMs })
          .catch(() =>
            toast({ title: 'Could not send voice message', tone: 'error' }),
          )
          .finally(() => setUploading(false));
      };

      recorder.start();
      recorderRef.current = recorder;
      streamRef.current = stream;
      setRecording(true);
      setRecordSeconds(0);
      timerRef.current = window.setInterval(() => {
        setRecordSeconds((seconds) => seconds + 1);
      }, 1000);
    } catch {
      toast({
        title: 'Microphone permission is required',
        description: 'Allow microphone access to record a voice message.',
        tone: 'error',
      });
    }
  }

  function stopRecording() {
    recorderRef.current?.stop();
    recorderRef.current = null;
  }

  function insertEmoji() {
    setValue((current) => `${current}🙂`);
    focusComposer();
  }

  return (
    <div className="shrink-0 border-t border-white/[0.06] bg-ink-900/85 px-3 pb-2.5 pt-2.5 sm:px-5">
      <div className="mx-auto max-w-3xl">
        {showSuggestions ? (
          <div
            className={cn('mb-2 flex items-start gap-1.5', chipsHidden && 'invisible')}
            aria-hidden={chipsHidden || undefined}
          >
            <Sparkles className="mt-1.5 h-3 w-3 shrink-0 text-brand-300" aria-hidden="true" />
            <div className="scrollbar-slim flex gap-1.5 overflow-x-auto pb-0.5">
              {suggestions.map((suggestion) => (
                <button
                  key={suggestion}
                  type="button"
                  onClick={() => {
                    setValue(suggestion);
                    focusComposer();
                  }}
                  className="shrink-0 rounded-full border border-brand-400/25 bg-brand-500/[0.08] px-2.5 py-1 text-[11px] text-brand-200 transition-colors hover:border-brand-400/50 hover:bg-brand-500/15"
                >
                  {suggestion}
                </button>
              ))}
            </div>
            <button
              type="button"
              onClick={() => setSuggestionsDismissed(true)}
              aria-label="Hide suggested messages"
              className="mt-0.5 flex h-5 w-5 items-center justify-center rounded-md text-mist-500 hover:bg-white/[0.06] hover:text-mist-200"
            >
              <X className="h-3 w-3" />
            </button>
          </div>
        ) : null}

        {replyingTo ? (
          <div className="mb-2 flex items-start gap-2 rounded-xl border border-white/[0.07] bg-white/[0.03] px-2.5 py-1.5">
            <CornerUpLeft className="mt-1 h-3 w-3 shrink-0 text-brand-300" aria-hidden="true" />
            <div className="min-w-0 flex-1">
              <p className="text-[10.5px] font-medium text-brand-200">
                Replying to {replyingTo.sender?.displayName ?? 'message'}
              </p>
              <p className="truncate text-[11px] text-mist-400">
                {replyingTo.content ?? 'Attachment'}
              </p>
            </div>
            <button
              type="button"
              onClick={() => setReplyingTo(null)}
              aria-label="Cancel reply"
              className="mt-0.5 flex h-5 w-5 shrink-0 items-center justify-center rounded-md text-mist-500 hover:bg-white/[0.06] hover:text-mist-200"
            >
              <X className="h-3 w-3" />
            </button>
          </div>
        ) : null}

        {recording ? (
          <div className="flex items-center gap-3 rounded-2xl border border-danger-400/30 bg-danger-400/[0.06] px-4 py-3">
            <span className="h-2 w-2 animate-pulse rounded-full bg-danger-400" aria-hidden="true" />
            <p className="flex-1 text-[12.5px] text-mist-200">
              Recording voice message ·{' '}
              <span className="tabular-nums">
                {Math.floor(recordSeconds / 60)}:{String(recordSeconds % 60).padStart(2, '0')}
              </span>
            </p>
            <button
              type="button"
              onClick={stopRecording}
              className="inline-flex items-center gap-1.5 rounded-lg bg-danger-400 px-3 py-1.5 text-[11.5px] font-semibold text-ink-950"
            >
              <Square className="h-3 w-3" aria-hidden="true" />
              Stop &amp; send
            </button>
            <button
              type="button"
              onClick={() => {
                chunksRef.current = [];
                recorderRef.current?.stop();
                recorderRef.current = null;
              }}
              aria-label="Discard recording"
              className="flex h-7 w-7 items-center justify-center rounded-md text-mist-400 hover:bg-white/[0.06] hover:text-mist-100"
            >
              <X className="h-3.5 w-3.5" />
            </button>
          </div>
        ) : (
          <div className="flex items-end gap-1.5">
            <input
              ref={fileInputRef}
              type="file"
              className="hidden"
              onChange={(event) => void handleFiles(event.target.files)}
              aria-hidden="true"
              tabIndex={-1}
            />
            <IconButton
              label="Attach a file"
              onClick={() => fileInputRef.current?.click()}
              disabled={uploading}
              className="mb-0.5"
            >
              {uploading ? (
                <Loader2 className="h-[18px] w-[18px] animate-spin" />
              ) : (
                <Paperclip className="h-[18px] w-[18px]" />
              )}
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
                    void handleSend();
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
                <IconButton label="Record a voice message" onClick={() => void startRecording()}>
                  <Mic className="h-[18px] w-[18px]" />
                </IconButton>
              </span>
              <span className="hidden sm:block">
                <IconButton label="Insert emoji" onClick={insertEmoji}>
                  <Smile className="h-[18px] w-[18px]" />
                </IconButton>
              </span>
              <button
                type="button"
                onClick={() => void handleSend()}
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
        )}

        <div
          id="composer-hint"
          className="mt-1.5 flex items-center justify-between gap-3 px-1 text-[10px] text-mist-600"
        >
          <p>Enter to send · Shift + Enter for a new line</p>
          <p className="hidden sm:block">Files up to 50 MB · Reply or react from any message</p>
        </div>
      </div>
    </div>
  );
}
