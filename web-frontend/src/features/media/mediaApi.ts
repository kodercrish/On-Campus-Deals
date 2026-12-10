import { http } from '../../lib/httpClient';
import type { MediaType, MediaView, UploadPermit } from '../../shared/types';

export interface MediaRequest {
  type: MediaType;
  contentType: string;
  sizeBytes: number;
}

/** Step 1: ask for permission to upload one file. */
export function requestUpload(listingId: string, request: MediaRequest): Promise<UploadPermit> {
  return http.post<UploadPermit>(`/api/listings/${listingId}/media`, request);
}

/** Step 3: tell the server the file was sent, so it can check it. */
export function confirmUpload(listingId: string, mediaId: string): Promise<MediaView> {
  return http.post<MediaView>(`/api/listings/${listingId}/media/${mediaId}/confirm`);
}

export function deleteMedia(listingId: string, mediaId: string): Promise<void> {
  return http.delete<void>(`/api/listings/${listingId}/media/${mediaId}`);
}
