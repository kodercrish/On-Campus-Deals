interface UploadStatusProps {
  files: File[];
  /** 0 to 1, one per file. */
  fractions: number[];
}

export function UploadStatus({ files, fractions }: UploadStatusProps) {
  return (
    <ul className="upload-status" aria-label="Upload progress">
      {files.map((file, index) => (
        <li key={`${file.name}-${index}`}>
          <span>{file.name}</span>
          <progress max={1} value={fractions[index] ?? 0} />
        </li>
      ))}
    </ul>
  );
}
