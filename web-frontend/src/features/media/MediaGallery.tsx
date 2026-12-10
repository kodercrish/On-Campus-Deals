import type { MediaView } from '../../shared/types';
import { Button } from '../../shared/components/Button';

interface MediaGalleryProps {
  media: MediaView[];
  /** If given, each file gets a delete button. */
  onDelete?: (mediaId: string) => void;
  busy?: boolean;
}

export function MediaGallery({ media, onDelete, busy }: MediaGalleryProps) {
  if (media.length === 0) {
    return <p className="muted">No photos or video yet.</p>;
  }
  return (
    <ul className="gallery">
      {media.map((item) => (
        <li key={item.id}>
          {item.type === 'IMAGE' ? (
            <img src={item.url} alt="" loading="lazy" />
          ) : (
            <video src={item.url} controls preload="metadata" />
          )}
          {onDelete && (
            <Button variant="danger" disabled={busy} onClick={() => onDelete(item.id)}>
              Delete
            </Button>
          )}
        </li>
      ))}
    </ul>
  );
}
