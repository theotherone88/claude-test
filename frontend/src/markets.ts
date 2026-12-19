import type { components } from './api/schema'

export type MarketSummary = components['schemas']['MarketSummary']
export type MarketHistory = components['schemas']['MarketHistory']
export type MarketRegion = MarketSummary['region']
export type MarketRange = '1M' | '3M' | '6M' | '1Y'

export const REGIONS: { value: MarketRegion; label: string }[] = [
  { value: 'AMERICAS', label: 'Americas' },
  { value: 'EUROPE', label: 'Europe' },
  { value: 'ASIA_PACIFIC', label: 'Asia-Pacific' },
]

export const RANGES: MarketRange[] = ['1M', '3M', '6M', '1Y']

/** Rising green, falling red, unchanged grey: the theme's colours, so dark mode works too. */
export function trendColor(change: number) {
  if (change > 0) return 'var(--mantine-color-teal-6)'
  if (change < 0) return 'var(--mantine-color-red-6)'
  return 'var(--mantine-color-dimmed)'
}

/** The city part of a time zone, e.g. "Europe/Berlin" → "Berlin", "America/New_York" → "New York". */
export function zoneCity(timeZone: string) {
  return timeZone.split('/').at(-1)!.replaceAll('_', ' ')
}
