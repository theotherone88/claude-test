export function money(amount: number, currency: string) {
  return new Intl.NumberFormat(undefined, { style: 'currency', currency }).format(amount)
}

export function date(iso: string) {
  return new Intl.DateTimeFormat(undefined, { dateStyle: 'medium' }).format(new Date(iso))
}

const POINTS = new Intl.NumberFormat(undefined, { minimumFractionDigits: 2, maximumFractionDigits: 2 })

/** An index value, in points: 24,103.50. */
export function points(value: number) {
  return POINTS.format(value)
}

/** A change with its sign, always: +12.40 or −3.10; with `percent`, +0.52 %. */
export function signed(value: number, percent = false) {
  const text = new Intl.NumberFormat(undefined, {
    minimumFractionDigits: 2, maximumFractionDigits: 2, signDisplay: 'exceptZero',
    ...(percent && { style: 'percent' }),
  }).format(percent ? value / 100 : value)
  return text
}

/** A calendar date without a time (yyyy-MM-dd), shown as that same day wherever the browser is. */
export function day(isoDate: string, style: 'medium' | 'short' = 'medium') {
  const options: Intl.DateTimeFormatOptions = style === 'medium'
    ? { dateStyle: 'medium', timeZone: 'UTC' }
    : { day: 'numeric', month: 'short', timeZone: 'UTC' }
  return new Intl.DateTimeFormat(undefined, options).format(new Date(isoDate + 'T00:00:00Z'))
}
