import { QueryClientProvider } from '@tanstack/react-query';
import { renderHook } from '@testing-library/react';
import type { ReactNode } from 'react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ApiError } from '../../lib/ApiError';
import { testQueryClient } from '../../test/render';
import * as mediaApi from './mediaApi';
import { uploadToStorage } from './uploadToStorage';
import { useMediaUpload } from './useMediaUpload';

vi.mock('./mediaApi');
vi.mock('./uploadToStorage');

function setUp() {
  const client = testQueryClient();
  const wrapper = ({ children }: { children: ReactNode }) => (
    <QueryClientProvider client={client}>{children}</QueryClientProvider>
  );
  return { client, ...renderHook(() => useMediaUpload(), { wrapper }) };
}

const photo = new File(['x'], 'cycle.png', { type: 'image/png' });
const clip = new File(['x'], 'tour.mp4', { type: 'video/mp4' });

describe('useMediaUpload', () => {
  beforeEach(() => {
    vi.resetAllMocks();
    vi.mocked(mediaApi.requestUpload).mockResolvedValue({
      mediaId: 'media-1',
      uploadUrl: 'https://storage/put',
      method: 'PUT',
      expiresInSeconds: 600,
    });
    vi.mocked(uploadToStorage).mockResolvedValue();
    vi.mocked(mediaApi.confirmUpload).mockResolvedValue({ id: 'media-1', type: 'IMAGE', url: 'u', position: 0 });
  });

  it('asks for a permit, sends the file to storage, then confirms', async () => {
    const { result } = setUp();

    const results = await result.current.uploadAll('listing-1', [photo]);

    expect(results).toEqual([{ file: photo }]);
    expect(mediaApi.requestUpload).toHaveBeenCalledWith('listing-1', {
      type: 'IMAGE',
      contentType: 'image/png',
      sizeBytes: photo.size,
    });
    expect(uploadToStorage).toHaveBeenCalledWith('https://storage/put', photo, expect.any(Function));
    expect(mediaApi.confirmUpload).toHaveBeenCalledWith('listing-1', 'media-1');
  });

  it('sends the right type for a video', async () => {
    const { result } = setUp();

    await result.current.uploadAll('listing-1', [clip]);

    expect(mediaApi.requestUpload).toHaveBeenCalledWith('listing-1', expect.objectContaining({ type: 'VIDEO' }));
  });

  it('keeps going when one file fails and reports which one', async () => {
    vi.mocked(mediaApi.requestUpload)
      .mockRejectedValueOnce(new ApiError(409, 'MEDIA_LIMIT_REACHED', 'limit'))
      .mockResolvedValueOnce({ mediaId: 'media-2', uploadUrl: 'https://storage/put2', method: 'PUT', expiresInSeconds: 600 });
    const { result } = setUp();

    const results = await result.current.uploadAll('listing-1', [photo, clip]);

    expect(results[0].error).toContain('limit of files');
    expect(results[1].error).toBeUndefined();
    expect(mediaApi.confirmUpload).toHaveBeenCalledTimes(1);
  });

  it('reports a failed transfer to storage and does not confirm it', async () => {
    vi.mocked(uploadToStorage).mockRejectedValue(new Error('The upload failed. Check your connection and try again.'));
    const { result } = setUp();

    const results = await result.current.uploadAll('listing-1', [photo]);

    expect(results[0].error).toContain('upload failed');
    expect(mediaApi.confirmUpload).not.toHaveBeenCalled();
  });

  it('passes progress on with the position of the file in the list', async () => {
    vi.mocked(uploadToStorage).mockImplementation(async (_url, _file, onProgress) => onProgress?.(0.5));
    const onProgress = vi.fn();
    const { result } = setUp();

    await result.current.uploadAll('listing-1', [photo, clip], onProgress);

    expect(onProgress).toHaveBeenCalledWith(0, 0.5);
    expect(onProgress).toHaveBeenCalledWith(1, 0.5);
  });

  it('refreshes the listing afterwards so the new files show up', async () => {
    const { result, client } = setUp();
    const invalidate = vi.spyOn(client, 'invalidateQueries');

    await result.current.uploadAll('listing-1', [photo]);

    expect(invalidate).toHaveBeenCalledWith({ queryKey: ['listing', 'listing-1'] });
  });

  it('deletes a file and refreshes', async () => {
    vi.mocked(mediaApi.deleteMedia).mockResolvedValue();
    const { result, client } = setUp();
    const invalidate = vi.spyOn(client, 'invalidateQueries');

    await result.current.remove('listing-1', 'media-9');

    expect(mediaApi.deleteMedia).toHaveBeenCalledWith('listing-1', 'media-9');
    expect(invalidate).toHaveBeenCalledWith({ queryKey: ['listing', 'listing-1'] });
  });
});
