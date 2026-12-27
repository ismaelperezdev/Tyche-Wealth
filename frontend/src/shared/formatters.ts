const financialNumberFormat = new Intl.NumberFormat("es-ES", {
  maximumFractionDigits: 3,
});

export function formatFinancialNumber(value: number): string {
  return financialNumberFormat.format(value);
}