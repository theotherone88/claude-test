import { Box, Group, Text } from '@mantine/core'
import { useElementSize } from '@mantine/hooks'
import type { ReactNode } from 'react'

/**
 * Small hand-drawn SVG charts for the insights page. They size themselves to their container, so text
 * stays at its real size, and colours come from the Mantine theme, so they follow light and dark mode.
 */

const AXIS = 'var(--mantine-color-dimmed)'
const GRID = 'var(--mantine-color-default-border)'
const MARGIN = { top: 12, right: 12, bottom: 28, left: 64 }

/** A round number at or above {@code max}, and the step between gridlines, aiming for about 4 lines. */
function niceScale(min: number, max: number) {
  const span = Math.max(max - min, 1)
  const raw = span / 4
  const magnitude = 10 ** Math.floor(Math.log10(raw))
  const step = [1, 2, 2.5, 5, 10].map((m) => m * magnitude).find((s) => s >= raw)!
  const lo = Math.floor(min / step) * step
  const hi = Math.ceil(max / step) * step
  const ticks: number[] = []
  for (let v = lo; v <= hi + step / 2; v += step) ticks.push(v)
  return { lo, hi: hi === lo ? lo + step : hi, ticks }
}

function compact(value: number, currency: string) {
  return new Intl.NumberFormat(undefined, { style: 'currency', currency, notation: 'compact', maximumFractionDigits: 1 })
    .format(value)
}

export function LegendItem({ color, children }: { color: string; children: ReactNode }) {
  return (
    <Group gap={6} wrap="nowrap">
      <Box w={10} h={10} style={{ borderRadius: 3, background: color, flex: 'none' }} />
      <Text size="xs" c="dimmed">{children}</Text>
    </Group>
  )
}

function YAxis({ ticks, y, width, currency }: { ticks: number[]; y: (v: number) => number; width: number; currency: string }) {
  return (
    <g>
      {ticks.map((t) => (
        <g key={t}>
          <line x1={MARGIN.left} x2={width - MARGIN.right} y1={y(t)} y2={y(t)}
                stroke={GRID} strokeDasharray={t === 0 ? undefined : '3 3'} />
          <text x={MARGIN.left - 8} y={y(t)} dy="0.32em" textAnchor="end" fontSize={11} fill={AXIS}>
            {compact(t, currency)}
          </text>
        </g>
      ))}
    </g>
  )
}

export type BarGroup = { label: string; title: string; values: { value: number; color: string; title: string }[] }

/** Bars side by side for each group, e.g. money in and money out for each month. */
export function GroupedBarChart({ groups, currency, height = 240, label }: {
  groups: BarGroup[]; currency: string; height?: number; label: string
}) {
  const { ref, width } = useElementSize()
  const max = Math.max(0, ...groups.flatMap((g) => g.values.map((v) => v.value)))
  const { hi, ticks } = niceScale(0, max)
  const plotW = Math.max(width - MARGIN.left - MARGIN.right, 0)
  const plotH = height - MARGIN.top - MARGIN.bottom
  const y = (v: number) => MARGIN.top + plotH - (v / hi) * plotH
  const band = groups.length ? plotW / groups.length : 0
  const perGroup = groups[0]?.values.length ?? 1
  const barW = Math.min(28, (band * 0.7) / perGroup)

  return (
    <Box ref={ref} h={height}>
      {width > 0 && (
        <svg width={width} height={height} role="img" aria-label={label}>
          <YAxis ticks={ticks} y={y} width={width} currency={currency} />
          {groups.map((g, i) => {
            const center = MARGIN.left + band * i + band / 2
            const start = center - (barW * perGroup) / 2
            return (
              <g key={g.label}>
                <title>{g.title}</title>
                {g.values.map((v, j) => (
                  <rect key={j} x={start + j * barW + 1} width={Math.max(barW - 2, 1)}
                        y={y(v.value)} height={Math.max(y(0) - y(v.value), v.value > 0 ? 1 : 0)}
                        rx={3} fill={v.color}>
                    <title>{v.title}</title>
                  </rect>
                ))}
                <text x={center} y={height - 8} textAnchor="middle" fontSize={11} fill={AXIS}>{g.label}</text>
              </g>
            )
          })}
        </svg>
      )}
    </Box>
  )
}

export type LineSeries = { key: string; color: string; points: { date: string; value: number }[] }

/**
 * Balances over time as step lines: a balance holds until the next change, so the line stays flat and
 * then jumps. Dates are yyyy-MM-dd; the x axis runs from {@code from} to {@code to}.
 */
export function StepLineChart({ series, from, to, currency, height = 240, label }: {
  series: LineSeries[]; from: string; to: string; currency: string; height?: number; label: string
}) {
  const { ref, width } = useElementSize()
  const values = series.flatMap((s) => s.points.map((p) => p.value))
  const { lo, hi, ticks } = niceScale(Math.min(0, ...values), Math.max(0, ...values))
  const plotW = Math.max(width - MARGIN.left - MARGIN.right, 0)
  const plotH = height - MARGIN.top - MARGIN.bottom
  const t0 = Date.parse(from)
  const t1 = Math.max(Date.parse(to), t0 + 86_400_000)
  const x = (d: string) => MARGIN.left + ((Math.min(Math.max(Date.parse(d), t0), t1) - t0) / (t1 - t0)) * plotW
  const y = (v: number) => MARGIN.top + plotH - ((v - lo) / (hi - lo)) * plotH

  // one label at the start of each month
  const monthTicks: string[] = []
  const cursor = new Date(from + 'T00:00:00Z')
  cursor.setUTCDate(1)
  if (cursor.getTime() < t0) cursor.setUTCMonth(cursor.getUTCMonth() + 1)
  while (cursor.getTime() <= t1) {
    monthTicks.push(cursor.toISOString().slice(0, 10))
    cursor.setUTCMonth(cursor.getUTCMonth() + 1)
  }
  const monthFmt = new Intl.DateTimeFormat(undefined, { month: 'short', timeZone: 'UTC' })

  function path(points: LineSeries['points']) {
    let d = ''
    points.forEach((p, i) => {
      d += i === 0 ? `M${x(p.date)},${y(p.value)}` : `H${x(p.date)}V${y(p.value)}`
    })
    return points.length ? d + `H${x(to)}` : ''
  }

  return (
    <Box ref={ref} h={height}>
      {width > 0 && (
        <svg width={width} height={height} role="img" aria-label={label}>
          <YAxis ticks={ticks} y={y} width={width} currency={currency} />
          {monthTicks.map((m) => (
            <text key={m} x={x(m)} y={height - 8} textAnchor="middle" fontSize={11} fill={AXIS}>
              {monthFmt.format(new Date(m + 'T00:00:00Z'))}
            </text>
          ))}
          {series.map((s) => (
            <path key={s.key} d={path(s.points)} fill="none" stroke={s.color} strokeWidth={2}
                  strokeLinejoin="round" />
          ))}
          {series.map((s) => {
            const last = s.points.at(-1)
            return last && <circle key={s.key} cx={x(to)} cy={y(last.value)} r={3.5} fill={s.color} />
          })}
        </svg>
      )}
    </Box>
  )
}
