/** How long a video is, read from the file in the browser. Rejects if the browser cannot read it. */
export function readVideoDuration(file: File): Promise<number> {
  return new Promise((resolve, reject) => {
    const url = URL.createObjectURL(file);
    const video = document.createElement('video');
    const finish = () => URL.revokeObjectURL(url);

    video.preload = 'metadata';
    video.onloadedmetadata = () => {
      finish();
      resolve(video.duration);
    };
    video.onerror = () => {
      finish();
      reject(new Error(`"${file.name}" could not be read as a video.`));
    };
    video.src = url;
  });
}
