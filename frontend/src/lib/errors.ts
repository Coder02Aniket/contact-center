import { ApiError } from "../api/http";

/** One readable sentence for any failure, preferring the server's own message. */
export function describeError(error: unknown): string {
  if (error instanceof ApiError) {
    if (error.fieldErrors.length > 0) {
      return error.fieldErrors.map((violation) => violation.message).join(" ");
    }
    return error.message;
  }
  return "The request could not be completed.";
}
