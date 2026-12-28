const DECIMAL_STRING_PATTERN = /^([+-]?)(\d+)(?:\.(\d*))?(?:[eE]([+-]?\d+))?$/;

export function normalizeDecimalString(value: string): string | null {
  const match = DECIMAL_STRING_PATTERN.exec(value);
  if (!match) return null;

  const [, sign, integer, fraction = "", exponentText] = match;
  const exponent = exponentText === undefined ? 0 : Number(exponentText);
  if (!Number.isSafeInteger(exponent) || Math.abs(exponent) > 1000) return null;

  const digits = `${integer}${fraction}`;
  const decimalPosition = integer.length + exponent;
  let whole: string;
  let normalizedFraction: string;

  if (decimalPosition <= 0) {
    whole = "0";
    normalizedFraction = `${"0".repeat(-decimalPosition)}${digits}`;
  } else if (decimalPosition >= digits.length) {
    whole = `${digits}${"0".repeat(decimalPosition - digits.length)}`;
    normalizedFraction = "";
  } else {
    whole = digits.slice(0, decimalPosition);
    normalizedFraction = digits.slice(decimalPosition);
  }

  whole = whole.replace(/^0+(?=\d)/, "");
  const normalizedSign = sign === "-" && /[1-9]/.test(`${whole}${normalizedFraction}`) ? "-" : "";
  return `${normalizedSign}${whole}${normalizedFraction ? `.${normalizedFraction}` : ""}`;
}
