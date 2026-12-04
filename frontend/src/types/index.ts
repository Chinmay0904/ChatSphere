export type Presence = 'online' | 'away' | 'offline';

export type AccountStatus = 'ACTIVE' | 'SUSPENDED' | 'DELETED';

/** Public profile returned by /auth/login, /auth/register and /users/me. Never a password hash. */
export interface AuthUser {
  id: string;
  username: string;
  email: string;
  displayName: string;
  avatarUrl: string | null;
  bio: string | null;
  role: 'USER' | 'ADMIN';
  status: 'ONLINE' | 'AWAY' | 'OFFLINE';
  accountStatus: AccountStatus;
  lastSeenAt: string | null;
  createdAt: string;
  updatedAt: string;
}

/** Compact result row from /users/search. */
export interface DirectoryUser {
  id: string;
  username: string;
  displayName: string;
  avatarUrl: string | null;
}

/** A persisted message returned by the conversation endpoints. */
export interface ChatMessage {
  id: string;
  conversationId: string;
  sender: DirectoryUser | null;
  clientMessageId: string | null;
  sequenceNumber: number;
  type: 'TEXT' | 'IMAGE' | 'FILE' | 'SYSTEM';
  content: string | null;
  editedAt: string | null;
  deletedAt: string | null;
  createdAt: string;
  status: 'SENDING' | 'SENT' | 'DELIVERED' | 'READ' | 'FAILED';
  deliveredCount?: number;
  readCount?: number;
  recipientCount?: number;
}

/** A file, image or voice note uploaded against a message. */
export interface MessageAttachment {
  id: string;
  messageId: string;
  originalFilename: string;
  mimeType: string;
  sizeBytes: number;
  downloadUrl: string;
  durationMs: number | null;
  createdAt: string;
  createdBy: string;
}

/** One emoji reaction left by one user on one message. */
export interface MessageReaction {
  id: string;
  messageId: string;
  userId: string;
  emoji: string;
  createdAt: string;
}

/** The quoted link between a reply and the message it answers. */
export interface MessageReply {
  id: string;
  messageId: string;
  originalMessageId: string;
  quotedPreview: string;
  createdAt: string;
}

/** One signed-in device from GET /sessions/active. */
export interface ActiveSession {
  id: string;
  deviceName: string | null;
  ipAddress: string | null;
  createdAt: string;
  lastActivityAt: string;
  expiresAt: string;
  current?: boolean;
}

/** Live connection state shown in the UI. */
export type ConnectionStatus = 'CONNECTING' | 'CONNECTED' | 'RECONNECTING' | 'FAILED';

export interface TypingEvent {
  conversationId: string;
  userId: string;
  username: string;
  displayName: string;
  typing: boolean;
  expiresAt: string;
}

export interface ReceiptEvent {
  conversationId: string;
  messageId: string | null;
  userId: string;
  upToSequence: number;
  status: 'DELIVERED' | 'READ';
  deliveredCount: number;
  readCount: number;
  recipientCount: number;
  updatedAt: string;
}

export interface PresenceEvent {
  userId: string;
  status: 'ONLINE' | 'OFFLINE';
  lastSeenAt: string;
  sessionCount: number;
}

export interface GroupEvent {
  conversationId: string;
  action: 'CREATED' | 'UPDATED' | 'MEMBERS_ADDED' | 'REMOVED' | 'LEFT' | 'ROLE_CHANGED';
  actorId: string;
  targetUserId: string | null;
  message: string;
}

/** One envelope for every server event. Message events are deduplicated by message.id. */
export interface RealtimeEvent {
  eventId: string;
  type:
    | 'MESSAGE_CREATED'
    | 'TYPING_STARTED'
    | 'TYPING_STOPPED'
    | 'RECEIPT'
    | 'PRESENCE'
    | 'GROUP_UPDATED'
    | 'ERROR';
  timestamp: string;
  message?: ChatMessage;
  typing?: TypingEvent;
  receipt?: ReceiptEvent;
  presence?: PresenceEvent;
  group?: GroupEvent;
  error?: { code: string; message: string };
}

export interface ConversationMember extends DirectoryUser {
  role: 'OWNER' | 'ADMIN' | 'MEMBER';
  joinedAt: string;
}

export interface Conversation {
  id: string;
  type: 'DIRECT' | 'GROUP';
  title: string;
  otherUser: DirectoryUser | null;
  participants: DirectoryUser[];
  lastMessage: ChatMessage | null;
  unreadCount: number;
  lastMessageAt: string | null;
  createdAt: string;
  updatedAt: string;
  description: string | null;
  avatarUrl: string | null;
  members: ConversationMember[];
  currentUserRole: 'OWNER' | 'ADMIN' | 'MEMBER' | null;
}

export interface MessagePage {
  items: ChatMessage[];
  nextCursor: string | null;
  hasMore: boolean;
}

export interface HealthResponse {
  status: 'UP' | 'DEGRADED';
  service: string;
  version: string;
  timestamp: string;
  database: 'UP' | 'DOWN';
  uptimeSeconds: number;
}
