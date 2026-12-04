import { useEffect, useState } from 'react';
import { useMutation, useQuery } from '@tanstack/react-query';
import { useSearchParams } from 'react-router-dom';
import { AppSidebar } from '@/components/app/AppSidebar';
import { ChatHeader } from '@/components/app/ChatHeader';
import { ChatWindow } from '@/components/app/ChatWindow';
import { ConnectionBanner } from '@/components/app/ConnectionBanner';
import { ConversationSearchPanel } from '@/components/app/ConversationSearchPanel';
import { ConversationList } from '@/components/app/ConversationList';
import { EmptyChatState } from '@/components/app/EmptyChatState';
import { MessageComposer } from '@/components/app/MessageComposer';
import { NewChatDialog } from '@/components/app/NewChatDialog';
import { RealtimeProvider } from '@/components/app/RealtimeProvider';
import { RightInfoPanel } from '@/components/app/RightInfoPanel';
import { TypingIndicator } from '@/components/app/TypingIndicator';
import { fetchConversations, markConversationRead } from '@/lib/api/conversations';
import { queryClient } from '@/lib/queryClient';
import { useMediaQuery } from '@/lib/useMediaQuery';
import { cn } from '@/lib/utils';
import { useAuthStore } from '@/stores/useAuthStore';
import { useUiStore } from '@/stores/useUiStore';

export function DashboardPage() {
  const isLargeDesktop = useMediaQuery('(min-width: 1536px)');
  const currentUser = useAuthStore((state) => state.user);

  const activeConversationId = useUiStore((state) => state.activeConversationId);
  const detailsOpen = useUiStore((state) => state.detailsOpen);
  const setActiveConversation = useUiStore((state) => state.setActiveConversation);
  const clearActiveConversation = useUiStore((state) => state.clearActiveConversation);
  const toggleDetails = useUiStore((state) => state.toggleDetails);
  const setDetailsOpen = useUiStore((state) => state.setDetailsOpen);

  const [newChatOpen, setNewChatOpen] = useState(false);
  const [searchOpenFor, setSearchOpenFor] = useState<string | null>(null);
  const [searchParams, setSearchParams] = useSearchParams();

  const conversationsQuery = useQuery({
    queryKey: ['conversations'],
    queryFn: ({ signal }) => fetchConversations(signal),
  });

  const conversations = conversationsQuery.data ?? [];
  const activeConversation =
    conversations.find((conversation) => conversation.id === activeConversationId) ?? null;

  const { mutate: markRead } = useMutation({
    mutationFn: markConversationRead,
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['conversations'] });
    },
  });

  useEffect(() => {
    if (activeConversationId) markRead(activeConversationId);
  }, [activeConversationId, markRead]);


  // Group creation lands here with a conversation id so the new thread opens immediately.
  useEffect(() => {
    const requested = searchParams.get('conversation');
    if (!requested) return;

    setActiveConversation(requested);
    const next = new URLSearchParams(searchParams);
    next.delete('conversation');
    setSearchParams(next, { replace: true });
  }, [searchParams, setActiveConversation, setSearchParams]);

  useEffect(() => {
    if (!detailsOpen) return undefined;

    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') setDetailsOpen(false);
    };

    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [detailsOpen, setDetailsOpen]);

  function handleConversationCreated(conversationId: string) {
    setActiveConversation(conversationId);
    void queryClient.invalidateQueries({ queryKey: ['conversations'] });
  }

  return (
    <div className="flex h-dvh overflow-hidden bg-ink-950">
      <RealtimeProvider
        currentUserId={currentUser?.id ?? null}
        activeConversationId={activeConversation?.id ?? null}
        otherUserId={activeConversation?.otherUser?.id ?? null}
      />

      <AppSidebar className="hidden md:flex" />

      <div
        className={cn(
          'min-h-0 w-full min-w-0 shrink-0 border-r border-white/[0.06] md:flex md:w-[336px]',
          activeConversation ? 'hidden' : 'flex',
        )}
      >
        <ConversationList
          conversations={conversations}
          activeId={activeConversationId}
          onSelect={setActiveConversation}
          loading={conversationsQuery.isPending}
          error={conversationsQuery.isError}
          onRetry={() => void conversationsQuery.refetch()}
          onNewChat={() => setNewChatOpen(true)}
        />
      </div>

      <main
        className={cn(
          'min-h-0 min-w-0 flex-1 flex-col',
          activeConversation ? 'flex' : 'hidden md:flex',
        )}
      >
        {activeConversation ? (
          <>
            <ChatHeader
              conversation={activeConversation}
              onBack={clearActiveConversation}
              onToggleDetails={isLargeDesktop ? undefined : toggleDetails}
              onSearch={() =>
                setSearchOpenFor((current) =>
                  current === activeConversation.id ? null : activeConversation.id,
                )
              }
              detailsOpen={detailsOpen}
            />
            <ConnectionBanner />
            {searchOpenFor === activeConversation.id ? (
              <ConversationSearchPanel
                conversationId={activeConversation.id}
                onClose={() => setSearchOpenFor(null)}
              />
            ) : null}
            <ChatWindow
              key={activeConversation.id}
              conversation={activeConversation}
              currentUserId={currentUser?.id ?? ''}
            />
            <TypingIndicator
              conversationId={activeConversation.id}
              isGroup={activeConversation.type === 'GROUP'}
            />
            <MessageComposer
              conversation={activeConversation}
              lastMessage={activeConversation.lastMessage}
            />
          </>
        ) : (
          <EmptyChatState
            hasConversations={conversations.length > 0}
            onNewChat={() => setNewChatOpen(true)}
          />
        )}
      </main>

      {activeConversation && detailsOpen ? (
        <button
          type="button"
          className="fixed inset-0 z-40 bg-ink-950/60 backdrop-blur-sm 2xl:hidden"
          onClick={() => setDetailsOpen(false)}
          aria-label="Close conversation details"
        />
      ) : null}

      {activeConversation ? (
        <div
          className={cn(
            'h-full w-[320px] shrink-0 border-l border-white/[0.06] bg-ink-900',
            detailsOpen
              ? 'fixed inset-y-0 right-0 z-50 flex shadow-2xl 2xl:static 2xl:shadow-none'
              : 'hidden 2xl:flex',
          )}
        >
          <RightInfoPanel
            conversation={activeConversation}
            onClose={() => setDetailsOpen(false)}
          />
        </div>
      ) : null}

      {newChatOpen ? (
        <NewChatDialog
          onClose={() => setNewChatOpen(false)}
          onCreated={handleConversationCreated}
        />
      ) : null}
    </div>
  );
}
