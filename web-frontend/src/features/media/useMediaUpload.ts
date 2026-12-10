import { useQueryClient } from '@tanstack/react-query';
import { useCallback } from 'react';
import { friendlyMessage } from '../../lib/ApiError';
import { confirmUpload, deleteMedia, requestUpload } from './mediaApi';
import { ruleFor } from './mediaRules';
import { uploadToStorage } from './uploadToStorage';

export interface UploadResult {
  file: File;
  /** A message if this file did not make it. */
  error?: string;
}

/** Uploading and deleting the files of one listing. */
export function useMediaUpload(listingId: string) {
  const queryClient = useQueryClient();

  const refresh = useCallback(() => {
    void queryClient.invalidateQueries({ queryKey: ['listing', listingId] });
    void queryClient.invalidateQueries({ queryKey: ['my-listings'] });
  }, [queryClient, listingId]);

  /** The three steps for one file: permit, send to storage, confirm. */
  const upload = useCallback(
    async (file: File, onProgress?: (fraction: number) => void): Promise<void> => {
      const rule = ruleFor(file);
      if (!rule) {
        throw new Error(`"${file.name}" is not a photo or a video.`);
      }
      const permit = await requestUpload(listingId, { type: rule.type, contentType: file.type, sizeBytes: file.size });
      await uploadToStorage(permit.uploadUrl, file, onProgress);
      await confirmUpload(listingId, permit.mediaId);
    },
    [listingId],
  );

  /** One after the other, so a failure of one file does not stop the rest. */
  const uploadAll = useCallback(
    async (files: File[], onProgress?: (index: number, fraction: number) => void): Promise<UploadResult[]> => {
      const results: UploadResult[] = [];
      for (const [index, file] of files.entries()) {
        try {
          await upload(file, (fraction) => onProgress?.(index, fraction));
          results.push({ file });
        } catch (error) {
          results.push({ file, error: friendlyMessage(error) });
        }
      }
      refresh();
      return results;
    },
    [upload, refresh],
  );

  const remove = useCallback(
    async (mediaId: string): Promise<void> => {
      await deleteMedia(listingId, mediaId);
      refresh();
    },
    [listingId, refresh],
  );

  return { uploadAll, remove };
}
