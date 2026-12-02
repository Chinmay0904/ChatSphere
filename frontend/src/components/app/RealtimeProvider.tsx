import { useEffect } from 'react';
import { useRealtimeStore } from '@/stores/useRealtimeStore';

interface RealtimeProviderProps {
  currentUserId: string | null;
  activeConversationId: string | null;
  otherUserId: string | null;
}

/**
 * Owns the socket lifecycle. Mounted once in the dashboard so every authenticated page has a
 * connection; unmounting disconnects cleanly.
 */
export function RealtimeProvider({
  currentUserId,
  activeConversationId,
  otherUserId,
}: RealtimeProviderProps) {
  const connect = useRealtimeStore((state) => state.connect);
  const disconnect = useRealtimeStore((state) => state.disconnect);
  const setActiveConversation = useRealtimeStore((state) => state.setActiveConversation);

  useEffect(() => {
    if (!currentUserId) return undefined;
    connect(currentUserId);
    return () => disconnect();
  }, [connect, currentUserId, disconnect]);

  useEffect(() => {
    setActiveConversation(activeConversationId, otherUserId);
  }, [activeConversationId, otherUserId, setActiveConversation]);

  return null;
}
