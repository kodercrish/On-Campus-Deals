import { useState, type FormEvent, type ReactNode } from 'react';
import { Button } from '../../shared/components/Button';
import { ErrorMessage } from '../../shared/components/ErrorMessage';
import { Field } from '../../shared/components/Field';
import { CATEGORIES, CONDITIONS } from '../../shared/constants';
import type { Category, Condition, ListingInput, PriceSuggestion, PriceSuggestionInput } from '../../shared/types';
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
  /** Extra content placed above the submit button (the photo picker, on the sell page). */
  children?: ReactNode;
}

export function ListingForm({ initial, submitLabel, busy, error, onSubmit, onSuggestPrice, children }: ListingFormProps) {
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
      <Field label="Title" error={errors.title}>
        {(props) => (
          <input {...props} value={values.title} maxLength={TITLE_MAX + 20} onChange={(e) => change('title', e.target.value)} />
        )}
      </Field>

      <Field label="Description" error={errors.description}>
        {(props) => (
          <textarea
            {...props}
            rows={5}
            value={values.description}
            maxLength={DESCRIPTION_MAX + 100}
            onChange={(e) => change('description', e.target.value)}
          />
        )}
      </Field>

      <Field label="Price (₹)" error={errors.price}>
        {(props) => (
          <input {...props} inputMode="decimal" value={values.price} onChange={(e) => change('price', e.target.value)} />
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

      {onSuggestPrice && (
        <PriceHint
          input={hintInput}
          onSuggest={onSuggestPrice}
          onUse={(price) => change('price', String(price))}
        />
      )}

      {children}

      {error != null && <ErrorMessage error={error} />}
      <Button type="submit" variant="primary" disabled={busy}>
        {busy ? 'Saving…' : submitLabel}
      </Button>
    </form>
  );
}
