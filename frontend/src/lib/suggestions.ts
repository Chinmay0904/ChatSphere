import type { ChatMessage } from '@/types';

const STARTERS = [
  "Hey! 👋 How's your day going?",
  'What are you up to this week?',
  'Long time no chat — how have you been?',
];

const AFTER_QUESTION = [
  'Good question — let me think for a sec 🤔',
  'Yes, that works for me!',
  "Not sure yet — what do you think?",
];

const AFTER_GREETING = [
  'Hey! Good to hear from you 😊',
  'All good here — what about you?',
  'Hey! Been a while, how are things?',
];

const AFTER_MESSAGE = [
  'That sounds great!',
  'Tell me more 👀',
  'Haha, love that.',
  'Nice — how did that go?',
  'Thanks for sharing that 🙌',
];

const AFTER_MY_MESSAGE = [
  'Just checking in — how are things?',
  'Let me know what you think!',
  'Talk soon 😊',
];

function pick(list: string[], count: number, seed: number): string[] {
  const start = Math.abs(seed) % list.length;
  const picked: string[] = [];
  for (let index = 0; index < count && index < list.length; index += 1) {
    picked.push(list[(start + index) % list.length]!);
  }
  return picked;
}

/**
 * Lightweight, on-device conversation starters. They are derived only from the thread the user
 * is already looking at, so nothing is sent to a model to produce them.
 */
export function buildSuggestions(
  lastMessage: ChatMessage | null | undefined,
  isGroup: boolean,
  currentUserId: string,
): string[] {
  if (!lastMessage || lastMessage.deletedAt) {
    return pick(STARTERS, 3, 0);
  }

  const seed = lastMessage.content?.length ?? 0;
  const text = (lastMessage.content ?? '').trim();
  const isMine = lastMessage.sender?.id === currentUserId;

  if (isMine) return pick(AFTER_MY_MESSAGE, 3, seed);
  if (text.endsWith('?')) return pick(AFTER_QUESTION, 3, seed);
  if (/^(hi|hey|hello|yo|good morning|good evening)\b/i.test(text)) {
    return pick(AFTER_GREETING, 3, seed);
  }
  if (isGroup && lastMessage.sender?.displayName) {
    return [`@${lastMessage.sender.displayName} that's a good point!`, ...pick(AFTER_MESSAGE, 2, seed)];
  }
  return pick(AFTER_MESSAGE, 3, seed);
}
