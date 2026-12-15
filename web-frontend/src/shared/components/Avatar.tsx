// The colours themselves are --avatar-1 to --avatar-8 in the theme.
const AVATAR_COLOURS = 8;

/** "Asha Rao" becomes "AR". */
export function initials(name: string): string {
  const parts = name.trim().split(/\s+/).filter(Boolean);
  if (parts.length === 0) return '?';
  const letters = parts.length === 1 ? parts[0].slice(0, 2) : parts[0][0] + parts[parts.length - 1][0];
  return letters.toUpperCase();
}

/** The same name always gets the same colour, 1 to 8. */
function colourFor(name: string): number {
  let hash = 0;
  for (const char of name) hash = (hash * 31 + char.charCodeAt(0)) >>> 0;
  return (hash % AVATAR_COLOURS) + 1;
}

export function Avatar({ name, large }: { name: string; large?: boolean }) {
  return (
    <span className={`avatar avatar-${colourFor(name)} ${large ? 'avatar-large' : ''}`.trim()} aria-hidden="true">
      {initials(name)}
    </span>
  );
}
