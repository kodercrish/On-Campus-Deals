import type { Category, Condition, ListingInput } from '../../shared/types';

/** What is typed in the form: everything is text until it is checked. */
export interface ListingFormValues {
  title: string;
  description: string;
  price: string;
  category: Category | '';
  condition: Condition | '';
}

export type ListingFormErrors = Partial<Record<keyof ListingFormValues, string>>;

export const TITLE_MAX = 120;
export const DESCRIPTION_MAX = 4000;
const MAX_PRICE = 99_999_999.99;

/** The same rules as the server, for quick feedback. The server checks them again. */
export function validateListing(values: ListingFormValues): ListingFormErrors {
  const errors: ListingFormErrors = {};

  if (!values.title.trim()) errors.title = 'Give your listing a title.';
  else if (values.title.trim().length > TITLE_MAX) errors.title = `The title can be at most ${TITLE_MAX} characters.`;

  if (!values.description.trim()) errors.description = 'Describe what you are selling.';
  else if (values.description.trim().length > DESCRIPTION_MAX) {
    errors.description = `The description can be at most ${DESCRIPTION_MAX} characters.`;
  }

  const price = Number(values.price);
  if (values.price.trim() === '' || !Number.isFinite(price)) errors.price = 'Enter a price.';
  else if (price < 0) errors.price = 'The price cannot be negative.';
  else if (price > MAX_PRICE) errors.price = 'That price is too high.';
  else if (!/^\d+(\.\d{1,2})?$/.test(values.price.trim())) errors.price = 'Use at most two decimal places.';

  if (!values.category) errors.category = 'Choose a category.';
  if (!values.condition) errors.condition = 'Choose the condition.';

  return errors;
}

/** The values as the API wants them. Call only when validateListing found no errors. */
export function toListingInput(values: ListingFormValues): ListingInput {
  return {
    title: values.title.trim(),
    description: values.description.trim(),
    price: Number(values.price),
    category: values.category as Category,
    condition: values.condition as Condition,
  };
}

export function toFormValues(input?: ListingInput): ListingFormValues {
  return {
    title: input?.title ?? '',
    description: input?.description ?? '',
    price: input ? String(input.price) : '',
    category: input?.category ?? '',
    condition: input?.condition ?? '',
  };
}
