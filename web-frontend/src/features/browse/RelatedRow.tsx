import type { Category } from '../../shared/types';
import { ListingGrid } from './ListingGrid';
import { useRelated } from './hooks';

const SHOWN = 8;

interface RelatedRowProps {
  q: string;
  category: Category | '';
  /** Listings already on the page as search results: not repeated here. */
  shownIds: string[];
}

/** "Related to your search": what the search did not find by its words, like a cycle lock for "hero cycle". */
export function RelatedRow({ q, category, shownIds }: RelatedRowProps) {
  const related = useRelated(q, category);
  const items = (related.data ?? []).filter((item) => !shownIds.includes(item.id)).slice(0, SHOWN);
  if (items.length === 0) return null;

  return (
    <section className="related" aria-labelledby="related-title">
      <div className="shelf-head">
        <h2 id="related-title">Related to your search</h2>
        <span className="muted">Picked by comparing titles and descriptions</span>
      </div>
      <ListingGrid listings={items} className="deals-row" />
    </section>
  );
}
