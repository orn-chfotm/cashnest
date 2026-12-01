import type { FormErrors } from '@/shared/lib/formErrors';
import { notify } from '@/shared/lib/notify';
import { isFieldError } from './errors';
import { handleRequestError } from './handleRequestError';

export function handleFormError<T>(
  error: unknown,
  fields: readonly (keyof T & string)[],
  setErrors: (errors: FormErrors<T>) => void,
) {
  if (!isFieldError(error)) {
    handleRequestError(error);
    return;
  }

  const errors: FormErrors<T> = {};
  const unmatched: string[] = [];
  error.response.data.details.forEach(({ field, reason }) => {
    const target = fields.find((name) => name === field);
    if (target) {
      errors[target] = reason;
    } else {
      unmatched.push(reason); // 예: dateRangeValid
    }
  });

  setErrors(errors);
  if (unmatched.length > 0) {
    notify(unmatched.join('\n'));
  }
}
