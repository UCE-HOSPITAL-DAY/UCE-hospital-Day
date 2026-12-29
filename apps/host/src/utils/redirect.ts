/** Sends the whole window to another address, such as the Stripe page where the patient pays. */
export function redirectTo(url: string): void {
  window.location.assign(url)
}
