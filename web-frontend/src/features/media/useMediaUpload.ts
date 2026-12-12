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

/** Uploading and deleting the files of a listing. The listing id is given per call, since a new listing has none yet. */
export function useMediaUpload() {
  const queryClient = useQueryClient();

  const refresh = useCallback(
    (listingId: string) => {
      void queryClient.invalidateQueries({ queryKey: ['listing', listingId] });
      void queryClient.invalidateQueries({ queryKey: ['my-listings'] });
    },
    [queryClient],
  );

  /** The three steps for one file: permit, send to storage, confirm. */
  const upload = useCallback(
    async (listingId: string, file: File, onProgress?: (fraction: number) => void): Promise<void> => {
      const rule = ruleFor(file);
      if (!rule) {
        throw new Error(`"${file.name}" is not a photo or a video.`);
      }
      const permit = await requestUpload(listingId, { type: rule.type, contentType: file.type, sizeBytes: file.size });
      await uploadToStorage(permit.uploadUrl, file, onProgress);
      await confirmUpload(listingId, permit.mediaId);
    },
    [],
  );

  /** One after the other, so a failure of one file does not stop the rest. */
  const uploadAll = useCallback(
    async (
      listingId: string,
      files: File[],
      onProgress?: (index: number, fraction: number) => void,
    ): Promise<UploadResult[]> => {
      const results: UploadResult[] = [];
      for (const [index, file] of files.entries()) {
        try {
          await upload(listingId, file, (fraction) => onProgress?.(index, fraction));
          results.push({ file });
        } catch (error) {
          results.push({ file, error: friendlyMessage(error) });
        }
      }
      refresh(listingId);
      return results;
    },
    [upload, refresh],
  );

  const remove = useCallback(
    async (listingId: string, mediaId: string): Promise<void> => {
      await deleteMedia(listingId, mediaId);
      refresh(listingId);
    },
    [refresh],
  );

  return { uploadAll, remove };
}
