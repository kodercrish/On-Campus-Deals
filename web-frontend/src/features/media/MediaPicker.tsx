import { useEffect, useId, useState, type ChangeEvent } from 'react';
import { Button } from '../../shared/components/Button';
import { Icon } from '../../shared/components/Icon';
import { ACCEPT, MAX_VIDEO_SECONDS, checkFile, ruleFor, type MediaCounts } from './mediaRules';
import { readVideoDuration } from './videoDuration';

interface MediaPickerProps {
  /** The files chosen so far (not uploaded yet). */
  files: File[];
  onChange: (files: File[]) => void;
  /** Files the listing already has, which count towards the limits. */
  existing?: MediaCounts;
  disabled?: boolean;
}

/** Lets the user choose photos and a video, checking each one before it is added. */
export function MediaPicker({ files, onChange, existing = { IMAGE: 0, VIDEO: 0 }, disabled }: MediaPickerProps) {
  const inputId = useId();
  const [problems, setProblems] = useState<string[]>([]);

  async function handleChoose(event: ChangeEvent<HTMLInputElement>) {
    const chosen = Array.from(event.target.files ?? []);
    event.target.value = '';   // so choosing the same file again still counts

    const accepted = [...files];
    const found: string[] = [];
    for (const file of chosen) {
      const counts: MediaCounts = {
        IMAGE: existing.IMAGE + accepted.filter((f) => ruleFor(f)?.type === 'IMAGE').length,
        VIDEO: existing.VIDEO + accepted.filter((f) => ruleFor(f)?.type === 'VIDEO').length,
      };
      const problem = checkFile(file, counts) ?? (await checkVideoLength(file));
      if (problem) {
        found.push(problem);
      } else {
        accepted.push(file);
      }
    }
    setProblems(found);
    onChange(accepted);
  }

  return (
    <div className="media-picker">
      <label htmlFor={inputId} className="dropzone">
        <Icon name="image" size={26} />
        <strong>Add photos or a video</strong>
        <span className="small">Click to choose files</span>
      </label>
      <input
        id={inputId}
        className="visually-hidden"
        type="file"
        accept={ACCEPT}
        multiple
        disabled={disabled}
        onChange={(event) => void handleChoose(event)}
      />
      <p className="muted small" style={{ marginTop: '0.6rem' }}>
        Up to 5 photos (5 MB each) and 1 video (50 MB, about a minute).
      </p>

      {problems.length > 0 && (
        <ul className="problems" role="alert">
          {problems.map((problem) => (
            <li key={problem}>{problem}</li>
          ))}
        </ul>
      )}

      {files.length > 0 && (
        <ul className="staged-files">
          {files.map((file) => (
            <li key={`${file.name}-${file.size}-${file.lastModified}`}>
              <StagedThumb file={file} />
              <span>{file.name}</span>
              <Button
                variant="link"
                disabled={disabled}
                onClick={() => onChange(files.filter((other) => other !== file))}
              >
                Remove
              </Button>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}

/** A small preview of a chosen photo. Videos and unreadable files just get a grey box. */
function StagedThumb({ file }: { file: File }) {
  const [url, setUrl] = useState<string | null>(null);

  useEffect(() => {
    if (!file.type.startsWith('image/') || typeof FileReader === 'undefined') return;
    const reader = new FileReader();
    reader.onload = () => setUrl(typeof reader.result === 'string' ? reader.result : null);
    reader.readAsDataURL(file);
    return () => reader.abort();
  }, [file]);

  return url ? <img className="staged-thumb" src={url} alt="" /> : <div className="staged-thumb" />;
}

/** Only videos are checked: they must be about a minute or shorter. */
async function checkVideoLength(file: File): Promise<string | null> {
  if (ruleFor(file)?.type !== 'VIDEO') {
    return null;
  }
  try {
    const seconds = await readVideoDuration(file);
    return seconds > MAX_VIDEO_SECONDS + 1
      ? `"${file.name}" is too long. A video can be about a minute at most.`
      : null;
  } catch (error) {
    return error instanceof Error ? error.message : `"${file.name}" could not be read.`;
  }
}
