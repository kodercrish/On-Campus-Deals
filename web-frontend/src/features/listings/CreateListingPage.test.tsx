import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { Route, Routes, useLocation } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ApiError } from '../../lib/ApiError';
import { renderWithProviders } from '../../test/render';
import * as mediaApi from '../media/mediaApi';
import { uploadToStorage } from '../media/uploadToStorage';
import { CreateListingPage } from './CreateListingPage';
import * as listingsApi from './listingsApi';

vi.mock('./listingsApi');
vi.mock('../media/mediaApi');
vi.mock('../media/uploadToStorage');

function Landing({ name }: { name: string }) {
  const state = useLocation().state as { uploadProblems?: string[] } | null;
  return (
    <div>
      <p>{name}</p>
      {state?.uploadProblems?.map((problem) => <p key={problem}>{problem}</p>)}
    </div>
  );
}

function renderSellPage() {
  return renderWithProviders(
    <Routes>
      <Route path="/sell" element={<CreateListingPage />} />
      <Route path="/listings/:id" element={<Landing name="details page" />} />
      <Route path="/listings/:id/edit" element={<Landing name="edit page" />} />
    </Routes>,
    { route: '/sell' },
  );
}

async function fillInAndPost() {
  await userEvent.type(screen.getByLabelText('Title'), 'Hero cycle');
  await userEvent.type(screen.getByLabelText('Description'), 'Barely used');
  await userEvent.type(screen.getByLabelText('Price (₹)'), '3500');
  await userEvent.selectOptions(screen.getByLabelText('Category'), 'CYCLES');
  await userEvent.selectOptions(screen.getByLabelText('Condition'), 'LIKE_NEW');
  await userEvent.click(screen.getByRole('button', { name: 'Post listing' }));
}

async function choosePhoto(name = 'cycle.png') {
  const file = new File(['x'], name, { type: 'image/png' });
  await userEvent.upload(document.querySelector('input[type=file]') as HTMLInputElement, file);
}

describe('CreateListingPage', () => {
  beforeEach(() => {
    vi.resetAllMocks();
    vi.mocked(listingsApi.createListing).mockResolvedValue({ id: 'new-1' } as never);
    vi.mocked(mediaApi.requestUpload).mockResolvedValue({
      mediaId: 'm1',
      uploadUrl: 'https://storage/put',
      method: 'PUT',
      expiresInSeconds: 600,
    });
    vi.mocked(uploadToStorage).mockResolvedValue();
    vi.mocked(mediaApi.confirmUpload).mockResolvedValue({ id: 'm1', type: 'IMAGE', url: 'u', position: 0 });
  });

  it('posts a listing without photos and opens it', async () => {
    renderSellPage();

    await fillInAndPost();

    expect(listingsApi.createListing).toHaveBeenCalledWith({
      title: 'Hero cycle',
      description: 'Barely used',
      price: 3500,
      category: 'CYCLES',
      condition: 'LIKE_NEW',
    });
    expect(await screen.findByText('details page')).toBeInTheDocument();
    expect(mediaApi.requestUpload).not.toHaveBeenCalled();
  });

  it('uploads the chosen photos to the new listing, then opens it', async () => {
    renderSellPage();
    await choosePhoto();

    await fillInAndPost();

    expect(await screen.findByText('details page')).toBeInTheDocument();
    expect(mediaApi.requestUpload).toHaveBeenCalledWith('new-1', expect.objectContaining({ type: 'IMAGE' }));
    expect(mediaApi.confirmUpload).toHaveBeenCalledWith('new-1', 'm1');
  });

  it('sends the seller to the edit page to retry when a photo did not upload', async () => {
    vi.mocked(mediaApi.requestUpload).mockRejectedValue(new ApiError(503, 'STORAGE_UNAVAILABLE', 'down'));
    renderSellPage();
    await choosePhoto('cycle.png');

    await fillInAndPost();

    expect(await screen.findByText('edit page')).toBeInTheDocument();
    expect(screen.getByText(/cycle\.png: File storage is busy/)).toBeInTheDocument();
  });

  it('stays on the form and shows the reason when the listing could not be created', async () => {
    vi.mocked(listingsApi.createListing).mockRejectedValue(new ApiError(503, 'SERVICE_UNAVAILABLE', 'down'));
    renderSellPage();

    await fillInAndPost();

    expect(await screen.findByRole('alert')).toHaveTextContent('busy');
    expect(screen.queryByText('details page')).not.toBeInTheDocument();
  });

  it('turns away a photo that breaks the rules before anything is sent', async () => {
    renderSellPage();

    // The file dialog hides other types, but "all files" can still be picked: do not let the test filter either.
    await userEvent.setup({ applyAccept: false }).upload(
      document.querySelector('input[type=file]') as HTMLInputElement,
      new File(['x'], 'cycle.gif', { type: 'image/gif' }),
    );

    expect(await screen.findByRole('alert')).toHaveTextContent('not a supported photo format');
  });
});
