import { Client, type IMessage, type StompSubscription } from '@stomp/stompjs';
import type { ConnectionStatus, RealtimeEvent } from '@/types';

export interface RealtimeHandlers {
  onStatus: (status: ConnectionStatus, attempt: number) => void;
  onEvent: (event: RealtimeEvent) => void;
  onConnected: () => void;
}

const MAX_ATTEMPTS_BEFORE_FAILED = 6;
const MAX_BACKOFF_MS = 30_000;
const BASE_BACKOFF_MS = 500;
const HEARTBEAT_MS = 20_000;

function websocketUrl(): string {
  const configured = import.meta.env.VITE_WS_URL as string | undefined;
  if (configured) return configured;

  const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
  return `${protocol}//${window.location.host}/ws`;
}

/**
 * Single STOMP connection for the app. Authentication rides on the existing HttpOnly session
 * cookie, so no token is ever stored in JavaScript.
 *
 * On every successful CONNECT the conversation subscriptions are recreated and the store is
 * told to resync missed messages through the REST sequence cursor. STOMP itself is not treated
 * as a replay log.
 */
export class RealtimeClient {
  private client: Client | null = null;
  private handlers: RealtimeHandlers | null = null;
  private attempt = 0;
  private started = false;
  private manuallyStopped = false;
  private reconnectTimer: number | null = null;
  private heartbeatTimer: number | null = null;
  private baseSubscriptions: StompSubscription[] = [];
  private conversationSubscriptions: StompSubscription[] = [];
  private conversationId: string | null = null;
  private otherUserId: string | null = null;

  start(handlers: RealtimeHandlers): void {
    this.handlers = handlers;
    this.manuallyStopped = false;

    if (this.started) return;
    this.started = true;
    this.attempt = 0;
    this.connect(true);
  }

  stop(): void {
    this.manuallyStopped = true;
    this.started = false;

    this.clearTimers();
    this.unsubscribeAll();

    const client = this.client;
    this.client = null;
    if (client) void client.deactivate();
  }

  retryNow(): void {
    if (this.manuallyStopped) return;
    this.clearReconnectTimer();
    this.attempt = 0;
    this.disconnectSocket();
    this.connect(true);
  }

  setConversation(conversationId: string | null, otherUserId: string | null): void {
    if (this.conversationId === conversationId && this.otherUserId === otherUserId) return;

    this.conversationId = conversationId;
    this.otherUserId = otherUserId;
    this.subscribeConversation();
  }

  publish(destination: string, payload: unknown): boolean {
    if (!this.client?.connected) return false;

    this.client.publish({ destination, body: JSON.stringify(payload) });
    return true;
  }

  isConnected(): boolean {
    return this.client?.connected === true;
  }

  private connect(firstAttempt: boolean): void {
    if (this.manuallyStopped) return;

    const attempt = this.attempt;
    this.handlers?.onStatus(
      firstAttempt ? 'CONNECTING' : attempt >= MAX_ATTEMPTS_BEFORE_FAILED ? 'FAILED' : 'RECONNECTING',
      attempt,
    );

    const client = new Client({
      brokerURL: websocketUrl(),
      reconnectDelay: 0,
      heartbeatIncoming: 10_000,
      heartbeatOutgoing: 10_000,
      connectionTimeout: 8_000,
      debug: () => undefined,
    });

    this.client = client;

    client.onConnect = () => {
      if (this.client !== client) return;
      this.attempt = 0;
      this.handlers?.onStatus('CONNECTED', 0);
      this.subscribeBase();
      this.subscribeConversation();
      this.startHeartbeat();
      this.handlers?.onConnected();
    };

    client.onWebSocketClose = () => {
      if (this.client !== client) return;
      this.stopHeartbeat();
      this.baseSubscriptions = [];
      this.conversationSubscriptions = [];
      this.scheduleReconnect();
    };

    client.onStompError = () => {
      // A rejected CONNECT/SUBSCRIBE closes the socket; the close handler owns retry scheduling.
    };

    void client.activate();
  }

  private disconnectSocket(): void {
    this.unsubscribeAll();
    this.stopHeartbeat();

    const client = this.client;
    this.client = null;
    if (client) void client.deactivate();
  }

  private scheduleReconnect(): void {
    if (this.manuallyStopped || this.reconnectTimer !== null) return;

    this.attempt += 1;
    const exponent = Math.min(this.attempt, 6);
    const base = Math.min(MAX_BACKOFF_MS, BASE_BACKOFF_MS * 2 ** exponent);
    const jittered = Math.round(base * (0.75 + Math.random() * 0.5));
    const failed = this.attempt >= MAX_ATTEMPTS_BEFORE_FAILED;

    this.handlers?.onStatus(failed ? 'FAILED' : 'RECONNECTING', this.attempt);

    this.reconnectTimer = window.setTimeout(() => {
      this.reconnectTimer = null;
      this.connect(false);
    }, jittered);
  }

  private subscribeBase(): void {
    this.baseSubscriptions.forEach((subscription) => subscription.unsubscribe());
    this.baseSubscriptions = [
      this.subscribe('/user/queue/messages'),
      this.subscribe('/user/queue/receipts'),
      this.subscribe('/user/queue/typing'),
      this.subscribe('/user/queue/group'),
      this.subscribe('/user/queue/presence'),
      this.subscribe('/user/queue/errors'),
    ];
  }

  private subscribeConversation(): void {
    this.conversationSubscriptions.forEach((subscription) => subscription.unsubscribe());
    this.conversationSubscriptions = [];

    if (!this.client?.connected || !this.conversationId) return;

    if (this.otherUserId) {
      this.conversationSubscriptions.push(
        this.subscribe(`/topic/presence/${this.otherUserId}`),
      );
      // The topic only carries transitions, so ask for the current snapshot explicitly.
      this.publish('/app/presence.status', { userId: this.otherUserId });
    }
  }

  private subscribe(destination: string): StompSubscription {
    return this.client!.subscribe(destination, (frame: IMessage) => {
      try {
        this.handlers?.onEvent(JSON.parse(frame.body) as RealtimeEvent);
      } catch {
        // Ignore malformed frames; the REST sync path remains authoritative.
      }
    });
  }

  private startHeartbeat(): void {
    this.stopHeartbeat();
    this.publish('/app/presence.heartbeat', {});
    this.heartbeatTimer = window.setInterval(() => {
      this.publish('/app/presence.heartbeat', {});
    }, HEARTBEAT_MS);
  }

  private stopHeartbeat(): void {
    if (this.heartbeatTimer !== null) {
      window.clearInterval(this.heartbeatTimer);
      this.heartbeatTimer = null;
    }
  }

  private unsubscribeAll(): void {
    this.baseSubscriptions.forEach((subscription) => subscription.unsubscribe());
    this.conversationSubscriptions.forEach((subscription) => subscription.unsubscribe());
    this.baseSubscriptions = [];
    this.conversationSubscriptions = [];
  }

  private clearReconnectTimer(): void {
    if (this.reconnectTimer !== null) {
      window.clearTimeout(this.reconnectTimer);
      this.reconnectTimer = null;
    }
  }

  private clearTimers(): void {
    this.clearReconnectTimer();
    this.stopHeartbeat();
  }
}

/** Shared instance; the realtime store wires its handlers once. */
export const realtimeClient = new RealtimeClient();
