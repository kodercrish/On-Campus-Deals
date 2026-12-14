import { useState, type FormEvent, type ReactNode } from 'react';
import { Button } from '../../shared/components/Button';
import { ErrorMessage } from '../../shared/components/ErrorMessage';
import { Field } from '../../shared/components/Field';
import { CATEGORIES, CONDITIONS } from '../../shared/constants';
import type {
  Category,
  CategorySuggestion,
  Condition,
  ListingInput,
  PriceSuggestion,
  PriceSuggestionInput,
} from '../../shared/types';
import { CategoryHint } from './CategoryHint';
import { PriceHint } from './PriceHint';
import {
  DESCRIPTION_MAX,
  TITLE_MAX,
  toFormValues,
  toListingInput,
  validateListing,
  type ListingFormErrors,
  type ListingFormValues,
} from './listingValidation';

interface ListingFormProps {
  initial?: ListingInput;
  submitLabel: string;
  busy?: boolean;
  /** An error from the server after submitting, e.g. a failed save. */
  error?: unknown;
  onSubmit: (input: ListingInput) => void;
  /** If given, the form offers "Suggest a price". */
  onSuggestPrice?: (input: PriceSuggestionInput) => Promise<PriceSuggestion>;
  /** If given, the form guesses the category from the title. */
  onSuggestCategory?: (title: string, description: string) => Promise<CategorySuggestion>;
  /** Extra content placed above the submit button (the photo picker, on the sell page). */
  children?: ReactNode;
}

export function ListingForm({
  initial,
  submitLabel,
  busy,
  error,
  onSubmit,
  onSuggestPrice,
  onSuggestCategory,
  children,
}: ListingFormProps) {
  const [values, setValues] = useState<ListingFormValues>(() => toFormValues(initial));
  const [errors, setErrors] = useState<ListingFormErrors>({});
  const [submitted, setSubmitted] = useState(false);

  function change(field: keyof ListingFormValues, value: string) {
    const next = { ...values, [field]: value };
    setValues(next);
    // After a first try, show the effect of each change straight away.
    if (submitted) setErrors(validateListing(next));
  }

  // The hint needs to know what is being sold.
  const hintInput: PriceSuggestionInput | null =
    values.title.trim() && values.category && values.condition
      ? {
          title: values.title.trim(),
          description: values.description.trim(),
          category: values.category,
          condition: values.condition,
        }
      : null;

  function submit(event: FormEvent) {
    event.preventDefault();
    const found = validateListing(values);
    setSubmitted(true);
    setErrors(found);
    if (Object.keys(found).length === 0) {
      onSubmit(toListingInput(values));
    }
  }

  return (
    <form className="listing-form" onSubmit={submit} noValidate>
      <section className="form-section">
        <h2>What are you selling?</h2>
        <Field label="Title" error={errors.title}>
          {(props) => (
            <input
              {...props}
              placeholder="e.g. Hero Sprint cycle, 21 gears"
              value={values.title}
              maxLength={TITLE_MAX + 20}
              onChange={(e) => change('title', e.target.value)}
            />
          )}
        </Field>

        <Field label="Description" error={errors.description}>
          {(props) => (
            <textarea
              {...props}
              rows={5}
              placeholder="How old is it, what shape is it in, where can the buyer pick it up?"
              value={values.description}
              maxLength={DESCRIPTION_MAX + 100}
              onChange={(e) => change('description', e.target.value)}
            />
          )}
        </Field>

        <div className="form-row">
          <Field label="Category" error={errors.category}>
            {(props) => (
              <select {...props} value={values.category} onChange={(e) => change('category', e.target.value as Category | '')}>
                <option value="">Choose…</option>
                {CATEGORIES.map((c) => (
                  <option key={c.value} value={c.value}>
                    {c.label}
                  </option>
                ))}
              </select>
            )}
          </Field>

          <Field label="Condition" error={errors.condition}>
            {(props) => (
              <select {...props} value={values.condition} onChange={(e) => change('condition', e.target.value as Condition | '')}>
                <option value="">Choose…</option>
                {CONDITIONS.map((c) => (
                  <option key={c.value} value={c.value}>
                    {c.label}
                  </option>
                ))}
              </select>
            )}
          </Field>
        </div>

        {onSuggestCategory && (
          <CategoryHint
            title={values.title}
            description={values.description}
            current={values.category}
            onSuggest={onSuggestCategory}
            onUse={(category) => change('category', category)}
          />
        )}
      </section>

      <section className="form-section">
        <h2>Price</h2>
        <Field label="Price (₹)" error={errors.price}>
          {(props) => (
            <div className="price-input">
              <span aria-hidden="true">₹</span>
              <input {...props} inputMode="decimal" value={values.price} onChange={(e) => change('price', e.target.value)} />
            </div>
          )}
        </Field>

        {onSuggestPrice && (
          <PriceHint input={hintInput} onSuggest={onSuggestPrice} onUse={(price) => change('price', String(price))} />
        )}
      </section>

      {children && <section className="form-section">{children}</section>}

      {error != null && <ErrorMessage error={error} />}
      <div className="form-actions">
        <Button type="submit" variant="primary" className="btn-large" disabled={busy}>
          {busy ? 'Saving…' : submitLabel}
        </Button>
      </div>
    </form>
  );
}
