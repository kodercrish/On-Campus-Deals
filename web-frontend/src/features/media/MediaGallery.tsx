import { useState } from 'react';
import type { MediaView } from '../../shared/types';
import { Button } from '../../shared/components/Button';
import { Icon } from '../../shared/components/Icon';

interface MediaGalleryProps {
  media: MediaView[];
  /** If given, every file is listed with a delete button (the edit page). Otherwise it is a viewer. */
  onDelete?: (mediaId: string) => void;
  busy?: boolean;
}

export function MediaGallery({ media, onDelete, busy }: MediaGalleryProps) {
  const [selected, setSelected] = useState(0);

  if (media.length === 0) {
    return onDelete ? (
      <p className="muted">No photos or video yet.</p>
    ) : (
      <div className="gallery-main gallery-empty">
        <span>
          <Icon name="image" size={28} /> No photos or video yet.
        </span>
      </div>
    );
  }

  if (onDelete) {
    return (
      <ul className="gallery">
        {media.map((item) => (
          <li key={item.id}>
            {item.type === 'IMAGE' ? (
              <img src={item.url} alt="" loading="lazy" />
            ) : (
              <video src={item.url} controls preload="metadata" />
            )}
            <Button variant="danger" disabled={busy} onClick={() => onDelete(item.id)}>
              Delete
            </Button>
          </li>
        ))}
      </ul>
    );
  }

  const current = media[Math.min(selected, media.length - 1)];
  return (
    <div className={`gallery-viewer ${media.length > 1 ? '' : 'single'}`.trim()}>
      {media.length > 1 && (
        <ul className="gallery-thumbs" aria-label="Photos and video">
          {media.map((item, index) => (
            <li key={item.id}>
              <button
                type="button"
                aria-label={`Show ${item.type === 'IMAGE' ? 'photo' : 'video'} ${index + 1}`}
                aria-current={index === selected}
                onClick={() => setSelected(index)}
                onMouseEnter={() => setSelected(index)}
              >
                {item.type === 'IMAGE' ? (
                  <img src={item.url} alt="" loading="lazy" />
                ) : (
                  <>
                    <video src={item.url} preload="metadata" muted />
                    <span className="thumb-play">
                      <Icon name="play" size={16} />
                    </span>
                  </>
                )}
              </button>
            </li>
          ))}
        </ul>
      )}
      <div className="gallery-main">
        {current.type === 'IMAGE' ? (
          <img src={current.url} alt="" />
        ) : (
          <video key={current.id} src={current.url} controls preload="metadata" />
        )}
      </div>
    </div>
  );
}
