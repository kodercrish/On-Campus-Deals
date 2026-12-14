import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import type { ListingInput } from '../../shared/types';
import { MediaPicker } from '../media/MediaPicker';
import { UploadStatus } from '../media/UploadStatus';
import { useMediaUpload } from '../media/useMediaUpload';
import { ListingForm } from './ListingForm';
import { fetchCategorySuggestion, fetchPriceSuggestion } from './listingsApi';
import { useListingMutations } from './useListingMutations';

/** "Sell something": the form first, then the photos and video are uploaded to the new listing. */
export function CreateListingPage() {
  const navigate = useNavigate();
  const { create } = useListingMutations();
  const { uploadAll } = useMediaUpload();
  const [files, setFiles] = useState<File[]>([]);
  const [fractions, setFractions] = useState<number[]>([]);
  const [uploading, setUploading] = useState(false);
  const [error, setError] = useState<unknown>(null);

  async function handleSubmit(input: ListingInput) {
    setError(null);
    let listingId: string;
    try {
      listingId = (await create.mutateAsync(input)).id;
    } catch (failure) {
      setError(failure);
      return;
    }

    if (files.length === 0) {
      navigate(`/listings/${listingId}`);
      return;
    }

    setUploading(true);
    setFractions(files.map(() => 0));
    const results = await uploadAll(listingId, files, (index, fraction) =>
      setFractions((current) => current.map((value, i) => (i === index ? fraction : value))),
    );
    setUploading(false);

    const failed = results.filter((result) => result.error);
    if (failed.length === 0) {
      navigate(`/listings/${listingId}`);
    } else {
      // The listing exists; the edit page lets the seller retry the files that did not make it.
      navigate(`/listings/${listingId}/edit`, {
        state: { uploadProblems: failed.map((result) => `${result.file.name}: ${result.error}`) },
      });
    }
  }

  return (
    <div className="page-narrow">
      <div className="page-head">
        <div>
          <h1>Sell something</h1>
          <p>Good photos and an honest description sell things fastest.</p>
        </div>
      </div>
      <div className="form-card">
        <ListingForm
          submitLabel="Post listing"
          busy={create.isPending || uploading}
          error={error}
          onSubmit={handleSubmit}
          onSuggestPrice={fetchPriceSuggestion}
          onSuggestCategory={fetchCategorySuggestion}
        >
          <fieldset className="field">
            <legend>Photos and video</legend>
            <MediaPicker files={files} onChange={setFiles} disabled={create.isPending || uploading} />
            {uploading && <UploadStatus files={files} fractions={fractions} />}
          </fieldset>
        </ListingForm>
      </div>
    </div>
  );
}
