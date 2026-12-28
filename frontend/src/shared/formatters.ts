import { normalizeDecimalString } from "./decimal";

const financialNumberFormat = new Intl.NumberFormat("es-ES", {
  maximumFractionDigits: 3,
});

export function formatFinancialNumber(value: number): string {
  return financialNumberFormat.format(value);
}

export function formatFinancialDecimal(value: string): string {
  const plainValue = normalizeDecimalString(value);
  if (plainValue === null) throw new RangeError("Invalid financial decimal");
  const [whole, fraction = ""] = plainValue.split(".");
  const roundedFraction = fraction.padEnd(4, "0").slice(0, 4);
  const shouldRound = fraction.length > 3 && fraction[3] >= "5";
  let scaled = BigInt(whole) * 1000n + BigInt(roundedFraction.slice(0, 3) || "0");
  if (shouldRound) scaled += 1n;
  const integer = scaled / 1000n;
  const decimals = (scaled % 1000n).toString().padStart(3, "0").replace(/0+$/, "");
  return `${integer.toLocaleString("es-ES")}${decimals ? `,${decimals}` : ""}`;
}
