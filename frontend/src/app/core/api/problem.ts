import { HttpErrorResponse } from '@angular/common/http';
import { ProblemDetail } from './models';

/** A short, human message for a failed API call. */
export function problemMessage(error: HttpErrorResponse): string {
  if (error.status === 0) {
    return "Can't reach the Gulfshore server. Is it running?";
  }
  const problem = (error.error ?? {}) as ProblemDetail;
  const firstField = problem.fieldErrors ? Object.entries(problem.fieldErrors)[0] : undefined;
  if (firstField) {
    return `${firstField[0]}: ${firstField[1]}`;
  }
  return problem.detail ?? problem.title ?? `Request failed (${error.status})`;
}
