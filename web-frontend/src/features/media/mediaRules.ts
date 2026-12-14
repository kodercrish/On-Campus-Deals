import type { MediaType } from '../../shared/types';

const MB = 1024 * 1024;

/**
 * The upload rules for one kind of file. They copy the server's ImagePolicy and VideoPolicy,
 * but only to give a quick, friendly message: the server check is the real one.
 */
export interface MediaRule {
  type: MediaType;
  name: string;
  mimeTypes: string[];
  maxBytes: number;
  maxCount: number;
  /** Does this rule handle this file? */
  accepts: (file: File) => boolean;
}

export const imageRule: MediaRule = {
  type: 'IMAGE',
  name: 'photo',
  mimeTypes: ['image/jpeg', 'image/png', 'image/webp'],
  maxBytes: 5 * MB,
  maxCount: 5,
  accepts: (file) => file.type.startsWith('image/'),
};

export const videoRule: MediaRule = {
  type: 'VIDEO',
  name: 'video',
  mimeTypes: ['video/mp4', 'video/webm'],
  maxBytes: 50 * MB,
  maxCount: 1,
  accepts: (file) => file.type.startsWith('video/'),
};

/** About one minute. Read from the file itself, since the server does not check it. */
export const MAX_VIDEO_SECONDS = 60;

export const RULES: MediaRule[] = [imageRule, videoRule];

/** Value for <input accept="...">. */
export const ACCEPT = RULES.flatMap((rule) => rule.mimeTypes).join(',');

export function ruleFor(file: File): MediaRule | undefined {
  return RULES.find((rule) => rule.accepts(file));
}

export interface MediaCounts {
  IMAGE: number;
  VIDEO: number;
}

/** A message if the file breaks a rule, or null if it is fine to add. */
export function checkFile(file: File, counts: MediaCounts): string | null {
  const rule = ruleFor(file);
  if (!rule) {
    return `"${file.name}" is not a photo or a video. Use JPG, PNG or WebP photos, or an MP4 or WebM video.`;
  }
  if (!rule.mimeTypes.includes(file.type)) {
    const allowed = rule.mimeTypes.map((type) => type.split('/')[1].toUpperCase()).join(', ');
    return `"${file.name}" is not a supported ${rule.name} format. Use ${allowed}.`;
  }
  if (file.size > rule.maxBytes) {
    return `"${file.name}" is too big. A ${rule.name} can be at most ${rule.maxBytes / MB} MB.`;
  }
  if (file.size === 0) {
    return `"${file.name}" is empty.`;
  }
  if (counts[rule.type] >= rule.maxCount) {
    return rule.maxCount === 1
      ? `You can add only one ${rule.name}.`
      : `You can add at most ${rule.maxCount} ${rule.name}s.`;
  }
  return null;
}
