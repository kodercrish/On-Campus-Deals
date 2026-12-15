/**
 * The OnCampus Deals logo: a price tag and the name, with a small arrow-smile under it
 * (from "on campus" to "deals"). Colours come from the theme through CSS classes.
 */
export function LogoMark({ size = 28 }: { size?: number }) {
  return (
    <svg className="logo-mark" width={size} height={size} viewBox="0 0 32 32" aria-hidden="true">
      {/* the tag */}
      <path className="logo-tag" d="M4 6.5A2.5 2.5 0 0 1 6.5 4h10.3a2.5 2.5 0 0 1 1.77.73l9.2 9.2a2.5 2.5 0 0 1 0 3.54l-10.3 10.3a2.5 2.5 0 0 1-3.54 0l-9.2-9.2A2.5 2.5 0 0 1 4 16.8Z" />
      {/* the hole for the string */}
      <circle className="logo-hole" cx="10.5" cy="10.5" r="2.6" />
      {/* a little graduation cap on the tag */}
      <path className="logo-hole" d="M13.5 17.2 18 15l4.5 2.2-4.5 2.2Zm1.6 1.3v2.1c0 .7 1.3 1.4 2.9 1.4s2.9-.7 2.9-1.4v-2.1L18 20Z" />
    </svg>
  );
}

export function Logo({ size = 28 }: { size?: number }) {
  return (
    <span className="logo">
      <LogoMark size={size} />
      <span className="logo-words">
        <span className="logo-name">
          oncampus<span className="logo-accent">.deals</span>
        </span>
        <svg className="logo-smile" viewBox="0 0 100 10" preserveAspectRatio="none" aria-hidden="true">
          <path d="M3 3 Q50 11 92 3" />
          <path d="M86 1.5 L94 2.6 L89 8" />
        </svg>
      </span>
    </span>
  );
}
