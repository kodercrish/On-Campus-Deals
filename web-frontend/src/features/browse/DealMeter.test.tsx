import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import { DealBadge, DealMeter, percentFromFair } from './DealMeter';

describe('percentFromFair', () => {
  it('is how far the price is from the fair price, whichever way', () => {
    expect(percentFromFair(3000, 4000)).toBe(25);
    expect(percentFromFair(6000, 4000)).toBe(50);
    expect(percentFromFair(4000, 4000)).toBe(0);
  });
});

describe('DealBadge', () => {
  it('shows the good news on a card', () => {
    render(<DealBadge price={3000} deal={{ rating: 'GREAT', fairPrice: 4000 }} />);

    expect(screen.getByText('-25%')).toBeInTheDocument();
    expect(screen.getByLabelText('Great deal, 25% below what similar items sell for')).toBeInTheDocument();
  });

  it('says nothing for a fair or high price, or when there is no rating', () => {
    const { container, rerender } = render(<DealBadge price={4000} deal={{ rating: 'FAIR', fairPrice: 4000 }} />);
    expect(container).toBeEmptyDOMElement();

    rerender(<DealBadge price={9000} deal={{ rating: 'HIGH', fairPrice: 4000 }} />);
    expect(container).toBeEmptyDOMElement();

    rerender(<DealBadge price={900} deal={null} />);
    expect(container).toBeEmptyDOMElement();
  });
});

describe('DealMeter', () => {
  it('explains a great deal in rupees and percent', () => {
    render(<DealMeter price={3000} deal={{ rating: 'GREAT', fairPrice: 4000 }} />);

    expect(screen.getByText('Great deal')).toBeInTheDocument();
    expect(screen.getByText(/25% below what similar items sell for \(about ₹4,000\)/)).toBeInTheDocument();
  });

  it('calls a fair price fair', () => {
    render(<DealMeter price={4100} deal={{ rating: 'FAIR', fairPrice: 4000 }} />);

    expect(screen.getByText('Fair price')).toBeInTheDocument();
    expect(screen.getByText(/In line with what similar items sell for/)).toBeInTheDocument();
  });

  it('suggests asking for less when the price is high', () => {
    render(<DealMeter price={6000} deal={{ rating: 'HIGH', fairPrice: 4000 }} />);

    expect(screen.getByText('Priced above similar items')).toBeInTheDocument();
    expect(screen.getByText(/50% above/)).toBeInTheDocument();
  });

  it('keeps the marker on the bar however far off the price is', () => {
    const { container } = render(<DealMeter price={90000} deal={{ rating: 'HIGH', fairPrice: 1000 }} />);

    expect(container.querySelector<HTMLElement>('.deal-marker')!.style.left).toBe('96%');
  });
});
