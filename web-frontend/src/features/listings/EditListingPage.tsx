import { useState } from 'react';
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom';
import { friendlyMessage } from '../../lib/ApiError';
import { Button } from '../../shared/components/Button';
import { ErrorMessage } from '../../shared/components/ErrorMessage';
import { Spinner } from '../../shared/components/Spinner';
import type { ListingInput } from '../../shared/types';
import { useCurrentUser } from '../auth/AuthProvider';
import { useListing } from '../browse/hooks';
import { MediaGallery } from '../media/MediaGallery';
import { MediaPicker } from '../media/MediaPicker';
import { UploadStatus } from '../media/UploadStatus';
import { useMediaUpload } from '../media/useMediaUpload';
import { ListingForm } from './ListingForm';
import { fetchPriceSuggestion } from './listingsApi';
import { useListingMutations } from './useListingMutations';

/** Change a listing's details and its photos and video. */
export function EditListingPage() {
  const { id = '' } = useParams();
  const me = useCurrentUser();
  const navigate = useNavigate();
  const location = useLocation();
  const listing = useListing(id);
  const { update } = useListingMutations();
  const { uploadAll, remove } = useMediaUpload();

  const [files, setFiles] = useState<File[]>([]);
  const [fractions, setFractions] = useState<number[]>([]);
  const [uploading, setUploading] = useState(false);
  const [saveError, setSaveError] = useState<unknown>(null);
  // Set by the sell page when some files failed to upload there.
  const [problems, setProblems] = useState<string[]>(
    (location.state as { uploadProblems?: string[] } | null)?.uploadProblems ?? [],
  );

  if (listing.isPending) return <Spinner />;
  if (listing.isError) return <ErrorMessage error={listing.error} onRetry={() => void listing.refetch()} />;

  const details = listing.data;
  if (details.owner.userId !== me.userId) {
    return <p className="error-message">You can only edit your own listings.</p>;
  }
  if (details.status !== 'ACTIVE') {
    return (
      <div className="page-narrow">
        <p className="error-message">A sold or removed listing cannot be edited. Relist it first.</p>
        <Link to={`/listings/${id}`}>Back to the listing</Link>
      </div>
    );
  }

  const existing = {
    IMAGE: details.media.filter((m) => m.type === 'IMAGE').length,
    VIDEO: details.media.filter((m) => m.type === 'VIDEO').length,
  };

  const uploadLabel = files.length === 0 ? 'Upload' : `Upload ${files.length} file${files.length === 1 ? '' : 's'}`;

  async function save(input: ListingInput) {
    setSaveError(null);
    try {
      await update.mutateAsync({ id, input });
      navigate(`/listings/${id}`);
    } catch (failure) {
      setSaveError(failure);
    }
  }

  async function uploadChosenFiles() {
    setUploading(true);
    setFractions(files.map(() => 0));
    const results = await uploadAll(id, files, (index, fraction) =>
      setFractions((current) => current.map((value, i) => (i === index ? fraction : value))),
    );
    setUploading(false);
    setProblems(results.filter((r) => r.error).map((r) => `${r.file.name}: ${r.error}`));
    setFiles(results.filter((r) => r.error).map((r) => r.file));   // keep the failed ones to retry
  }

  async function deleteFile(mediaId: string) {
    try {
      await remove(id, mediaId);
    } catch (failure) {
      setProblems([friendlyMessage(failure)]);
    }
  }

  return (
    <div className="page-narrow">
      <div className="page-head">
        <h1>Edit listing</h1>
      </div>
      <div className="form-card">
      <ListingForm
        initial={{
          title: details.title,
          description: details.description,
          price: details.price,
          category: details.category,
          condition: details.condition,
        }}
        submitLabel="Save changes"
        busy={update.isPending}
        error={saveError}
        onSubmit={save}
        onSuggestPrice={fetchPriceSuggestion}
      />
      </div>

      <section className="form-card" style={{ marginTop: '1.5rem' }}>
        <h2 style={{ marginBottom: '1rem' }}>Photos and video</h2>
        <MediaGallery media={details.media} onDelete={(mediaId) => void deleteFile(mediaId)} busy={uploading} />
        <MediaPicker files={files} onChange={setFiles} existing={existing} disabled={uploading} />
        {problems.length > 0 && (
          <ul className="problems" role="alert">
            {problems.map((problem) => (
              <li key={problem}>{problem}</li>
            ))}
          </ul>
        )}
        {uploading && <UploadStatus files={files} fractions={fractions} />}
        <Button variant="primary" disabled={files.length === 0 || uploading} onClick={() => void uploadChosenFiles()}>
          {uploading ? 'Uploading…' : uploadLabel}
        </Button>
      </section>
    </div>
  );
}
