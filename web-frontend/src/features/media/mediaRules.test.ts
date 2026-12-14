import { describe, expect, it } from 'vitest';
import { ACCEPT, checkFile, imageRule, ruleFor, videoRule } from './mediaRules';

const MB = 1024 * 1024;

function file(name: string, type: string, size = 1000): File {
  const f = new File(['x'], name, { type });
  Object.defineProperty(f, 'size', { value: size });
  return f;
}

const none = { IMAGE: 0, VIDEO: 0 };

describe('mediaRules', () => {
  it('picks the rule by the kind of file', () => {
    expect(ruleFor(file('a.png', 'image/png'))).toBe(imageRule);
    expect(ruleFor(file('a.mp4', 'video/mp4'))).toBe(videoRule);
    expect(ruleFor(file('a.pdf', 'application/pdf'))).toBeUndefined();
  });

  it('accepts photos and videos that follow the rules', () => {
    expect(checkFile(file('a.jpg', 'image/jpeg', 5 * MB), none)).toBeNull();
    expect(checkFile(file('a.webp', 'image/webp'), none)).toBeNull();
    expect(checkFile(file('a.webm', 'video/webm', 50 * MB), none)).toBeNull();
  });

  it('refuses things that are neither photo nor video', () => {
    expect(checkFile(file('notes.pdf', 'application/pdf'), none)).toContain('not a photo or a video');
  });

  it('refuses photo and video formats the server does not take', () => {
    expect(checkFile(file('a.gif', 'image/gif'), none)).toContain('JPEG, PNG, WEBP');
    expect(checkFile(file('a.mov', 'video/quicktime'), none)).toContain('MP4, WEBM');
  });

  it('refuses files that are too big', () => {
    expect(checkFile(file('big.png', 'image/png', 5 * MB + 1), none)).toContain('at most 5 MB');
    expect(checkFile(file('big.mp4', 'video/mp4', 50 * MB + 1), none)).toContain('at most 50 MB');
  });

  it('refuses empty files', () => {
    expect(checkFile(file('empty.png', 'image/png', 0), none)).toContain('empty');
  });

  it('allows five photos but not a sixth', () => {
    expect(checkFile(file('a.png', 'image/png'), { IMAGE: 4, VIDEO: 0 })).toBeNull();
    expect(checkFile(file('a.png', 'image/png'), { IMAGE: 5, VIDEO: 0 })).toContain('at most 5 photos');
  });

  it('allows one video but not a second, and counts photos and videos separately', () => {
    expect(checkFile(file('a.mp4', 'video/mp4'), { IMAGE: 5, VIDEO: 0 })).toBeNull();
    expect(checkFile(file('a.mp4', 'video/mp4'), { IMAGE: 0, VIDEO: 1 })).toContain('only one video');
  });

  it('lists every supported type for the file picker', () => {
    expect(ACCEPT.split(',')).toEqual(
      expect.arrayContaining(['image/jpeg', 'image/png', 'image/webp', 'video/mp4', 'video/webm']),
    );
  });
});
