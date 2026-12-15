import { Link } from 'react-router-dom';
import { CATEGORIES } from '../../shared/constants';
import type { Category } from '../../shared/types';
import { useCategoryPreview } from './hooks';

/** One card on the front page: a category with four of its newest listings. */
function HomeCard({ category, label }: { category: Category; label: string }) {
  const preview = useCategoryPreview(category);
  // Listings with a photo first: the card is mostly pictures.
  const all = preview.data?.items ?? [];
  const ordered = [...all.filter((i) => i.thumbnailUrl), ...all.filter((i) => !i.thumbnailUrl)];
  // One of each kind of thing, so the card does not show the same item twice.
  const kinds = new Set<string>();
  const items = ordered.filter((i) => {
    const kind = i.title.split(' - ')[0].split(' (')[0].toLowerCase();
    if (kinds.has(kind)) return false;
    kinds.add(kind);
    return true;
  }).slice(0, 4);
  if (preview.isSuccess && items.length === 0) return null;

  return (
    <section className="home-card" aria-label={label}>
      <h2>{label}</h2>
      <ul className="home-card-grid">
        {items.map((item) => (
          <li key={item.id}>
            <Link to={`/listings/${item.id}`}>
              {item.thumbnailUrl ? <img src={item.thumbnailUrl} alt="" loading="lazy" /> : <span className="no-photo">No photo</span>}
              <span>{item.title}</span>
            </Link>
          </li>
        ))}
      </ul>
      <Link className="see-more" to={`/?category=${category}`}>
        See more
      </Link>
    </section>
  );
}

/** The front page's grid of category cards, laid over the bottom of the hero. */
export function HomeCards() {
  return (
    <div className="home-cards">
      {CATEGORIES.map((c) => (
        <HomeCard key={c.value} category={c.value} label={c.label} />
      ))}
    </div>
  );
}
