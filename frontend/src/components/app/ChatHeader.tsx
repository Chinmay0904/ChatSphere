import { ArrowLeft, Info, Phone, Search, Video } from 'lucide-react';
import { ProfileAvatar } from '@/components/ui/ProfileAvatar';
import { IconButton } from '@/components/ui/IconButton';
import { Badge } from '@/components/ui/Badge';
import { useToast } from '@/components/ui/toastStore';
import { cn } from '@/lib/utils';
import { useRealtimeStore } from '@/stores/useRealtimeStore';
import type { Conversation } from '@/types';

interface ChatHeaderProps {
  conversation: Conversation;
  onBack: () => void;
  onToggleDetails?: () => void;
  onSearch?: () => void;
  detailsOpen: boolean;
}

export function ChatHeader({
  conversation,
  onBack,
  onToggleDetails,
  onSearch,
  detailsOpen,
}: ChatHeaderProps) {
  const { toast } = useToast();
  const presence = useRealtimeStore((state) =>
    conversation.otherUser ? state.presence[conversation.otherUser.id] : undefined,
  );

  const online = presence === 'ONLINE';
  const offline = presence === 'OFFLINE';

  const comingSoon = (feature: string) =>
    toast({
      title: `${feature} is not part of this phase`,
      description: 'The interface is ready; the backend capability lands in a later phase.',
      tone: 'info',
    });

  return (
    <header className="flex h-16 shrink-0 items-center gap-2 border-b border-white/[0.06] bg-ink-900/90 px-3 backdrop-blur sm:px-5">
      <IconButton label="Back to conversations" onClick={onBack} className="md:hidden">
        <ArrowLeft className="h-[18px] w-[18px]" />
      </IconButton>

      <ProfileAvatar
        name={conversation.title}
        src={conversation.type === 'GROUP' ? conversation.avatarUrl : conversation.otherUser?.avatarUrl}
        size="md"
      />

      <div className="ml-1 min-w-0 flex-1">
        <div className="flex items-center gap-2">
          <h2 className="truncate text-[14.5px] font-semibold text-white">{conversation.title}</h2>
          {conversation.type === 'GROUP' ? (
            <span className="hidden sm:block">
              <Badge tone="muted">{conversation.participants.length} members</Badge>
            </span>
          ) : null}
        </div>
        {conversation.type === 'DIRECT' ? (
          <p className="flex items-center gap-1.5 truncate text-[11px] text-mist-400">
            <span
              className={cn(
                'h-1.5 w-1.5 shrink-0 rounded-full',
                online ? 'bg-online-400' : offline ? 'bg-mist-600' : 'bg-mist-600/60',
              )}
              aria-hidden="true"
            />
            {online ? 'Online' : offline ? 'Offline' : 'Direct message'}
          </p>
        ) : (
          <p className="truncate text-[11px] text-mist-400">
            {conversation.participants.length} members
          </p>
        )}
      </div>

      <div className="flex items-center gap-0.5">
        <IconButton
          label="Search in conversation"
          onClick={() => (onSearch ? onSearch() : comingSoon('Message search'))}
        >
          <Search className="h-[17px] w-[17px]" />
        </IconButton>
        <span className="hidden sm:block">
          <IconButton
            label="Start a voice call (out of scope)"
            onClick={() => comingSoon('Voice calls')}
          >
            <Phone className="h-[17px] w-[17px]" />
          </IconButton>
        </span>
        <span className="hidden sm:block">
          <IconButton
            label="Start a video call (out of scope)"
            onClick={() => comingSoon('Video calls')}
          >
            <Video className="h-[17px] w-[17px]" />
          </IconButton>
        </span>
        {onToggleDetails ? (
          <IconButton
            label={detailsOpen ? 'Hide conversation details' : 'Show conversation details'}
            onClick={onToggleDetails}
            active={detailsOpen}
          >
            <Info className="h-[18px] w-[18px]" />
          </IconButton>
        ) : null}
      </div>
    </header>
  );
}
