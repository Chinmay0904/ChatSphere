import { Download, FileText } from 'lucide-react';
import type { MessageAttachment } from '@/types';

function formatBytes(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(0)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}

function formatDuration(ms: number | null): string {
  if (!ms) return '';
  const totalSeconds = Math.round(ms / 1000);
  const minutes = Math.floor(totalSeconds / 60);
  const seconds = totalSeconds % 60;
  return `${minutes}:${String(seconds).padStart(2, '0')}`;
}

interface AttachmentListProps {
  attachments: MessageAttachment[];
  isMine: boolean;
}

export function AttachmentList({ attachments, isMine }: AttachmentListProps) {
  if (attachments.length === 0) return null;

  return (
    <div className="mb-1.5 flex flex-col gap-1.5">
      {attachments.map((attachment) => {
        const isImage = attachment.mimeType.startsWith('image/');
        const isAudio = attachment.mimeType.startsWith('audio/');

        if (isImage) {
          return (
            <a
              key={attachment.id}
              href={attachment.downloadUrl}
              target="_blank"
              rel="noreferrer"
              className="block overflow-hidden rounded-xl border border-white/10"
              aria-label={`Open image ${attachment.originalFilename}`}
            >
              <img
                src={attachment.downloadUrl}
                alt={attachment.originalFilename}
                loading="lazy"
                className="max-h-64 w-full max-w-xs object-cover"
              />
            </a>
          );
        }

        if (isAudio) {
          return (
            <div key={attachment.id} className="flex flex-col gap-1">
              <audio
                controls
                preload="metadata"
                src={attachment.downloadUrl}
                className="h-9 w-56 max-w-full"
              />
              <span
                className={
                  isMine ? 'text-[10px] text-white/60' : 'text-[10px] text-mist-500'
                }
              >
                Voice message
                {attachment.durationMs ? ` · ${formatDuration(attachment.durationMs)}` : ''}
              </span>
            </div>
          );
        }

        return (
          <a
            key={attachment.id}
            href={attachment.downloadUrl}
            download={attachment.originalFilename}
            className={
              isMine
                ? 'flex items-center gap-2 rounded-xl border border-white/15 bg-white/10 px-2.5 py-2 transition-colors hover:bg-white/15'
                : 'flex items-center gap-2 rounded-xl border border-white/[0.08] bg-white/[0.03] px-2.5 py-2 transition-colors hover:bg-white/[0.06]'
            }
          >
            <span className="flex h-8 w-8 shrink-0 items-center justify-center rounded-lg bg-white/10">
              <FileText className="h-4 w-4" aria-hidden="true" />
            </span>
            <span className="min-w-0 flex-1">
              <span className="block max-w-[190px] truncate text-[12px] font-medium">
                {attachment.originalFilename}
              </span>
              <span className={isMine ? 'text-[10px] text-white/60' : 'text-[10px] text-mist-500'}>
                {formatBytes(attachment.sizeBytes)}
              </span>
            </span>
            <Download className="h-3.5 w-3.5 shrink-0 opacity-70" aria-hidden="true" />
          </a>
        );
      })}
    </div>
  );
}
