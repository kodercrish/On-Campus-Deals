/** Grey placeholders shaped like listing cards, shown while a page loads. */
export function ListingSkeletons({ count = 8 }: { count?: number }) {
  return (
    <ul className="listing-grid" role="status" aria-label="Loading listings">
      {Array.from({ length: count }, (_, index) => (
        <li key={index} className="skeleton-card" aria-hidden="true">
          <div className="skeleton" />
          <div className="skeleton-lines">
            <div className="skeleton" style={{ width: '85%' }} />
            <div className="skeleton" style={{ width: '45%', height: '1.1rem' }} />
            <div className="skeleton" style={{ width: '65%' }} />
          </div>
        </li>
      ))}
    </ul>
  );
}
