const COLOURS = ['#3b6fd8', '#d1603d', '#2a9d8f', '#8d5fd3', '#c2437a', '#4f8a3c', '#b8791a', '#2f7fa8'];

/** "Asha Rao" becomes "AR". */
export function initials(name: string): string {
  const parts = name.trim().split(/\s+/).filter(Boolean);
  if (parts.length === 0) return '?';
  const letters = parts.length === 1 ? parts[0].slice(0, 2) : parts[0][0] + parts[parts.length - 1][0];
  return letters.toUpperCase();
}

/** The same name always gets the same colour. */
function colourFor(name: string): string {
  let hash = 0;
  for (const char of name) hash = (hash * 31 + char.charCodeAt(0)) >>> 0;
  return COLOURS[hash % COLOURS.length];
}

export function Avatar({ name, large }: { name: string; large?: boolean }) {
  return (
    <span className={`avatar ${large ? 'avatar-large' : ''}`.trim()} style={{ background: colourFor(name) }} aria-hidden="true">
      {initials(name)}
    </span>
  );
}
