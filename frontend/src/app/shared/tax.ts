/** Florida sales tax 6% + county 0.5% + tourist development tax 5%, as in the API's billing.tax-rate. */
export const TAX_RATE = 0.115;

/** Tax on an amount the way the folio works it out: to the cent, halves rounded up. */
export function taxOn(amount: number): number {
  return Math.round(Math.round(amount * 100) * TAX_RATE) / 100;
}
