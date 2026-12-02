import { MessageSquarePlus, Plus } from 'lucide-react';
import { LogoMark } from '@/components/ui/Logo';
import { Button } from '@/components/ui/Button';

interface EmptyChatStateProps {
  hasConversations: boolean;
  onNewChat: () => void;
}

export function EmptyChatState({ hasConversations, onNewChat }: EmptyChatStateProps) {
  return (
    <div className="relative flex h-full flex-1 flex-col items-center justify-center overflow-hidden px-6 text-center">
      <div
        className="pointer-events-none absolute inset-0 bg-[radial-gradient(28rem_18rem_at_50%_35%,rgba(124,108,247,0.12),transparent_70%)]"
        aria-hidden="true"
      />
      <div className="relative flex flex-col items-center">
        <div className="relative">
          <div className="absolute inset-0 rounded-3xl bg-brand-500/25 blur-2xl" aria-hidden="true" />
          <LogoMark size={64} className="relative" />
        </div>

        <h2 className="mt-6 font-display text-xl font-semibold tracking-tight text-white">
          {hasConversations ? 'Select a conversation' : 'Your messages live here'}
        </h2>
        <p className="mt-2 max-w-xs text-sm leading-relaxed text-mist-400">
          {hasConversations
            ? 'Choose a chat from the list, or start a new direct conversation with someone.'
            : 'Find a registered user by name or username and send the first message.'}
        </p>

        <Button
          variant="secondary"
          size="md"
          className="mt-6"
          onClick={onNewChat}
          leftIcon={
            hasConversations ? (
              <MessageSquarePlus className="h-4 w-4" />
            ) : (
              <Plus className="h-4 w-4" />
            )
          }
        >
          {hasConversations ? 'New chat' : 'Start a conversation'}
        </Button>

        <p className="mt-6 text-[10.5px] text-mist-600">
          Messages are persisted server-side · reloading keeps your history
        </p>
      </div>
    </div>
  );
}
