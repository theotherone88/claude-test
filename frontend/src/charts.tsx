import { Box, Group, Text } from '@mantine/core'
import { useElementSize } from '@mantine/hooks'
import { type ReactNode, useState } from 'react'

/**
 * Small hand-drawn SVG charts for the insights and markets pages. They size themselves to their container, so text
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

function YAxis({ ticks, y, width, format }: { ticks: number[]; y: (v: number) => number; width: number; format: (v: number) => string }) {
  return (
    <g>
      {ticks.map((t) => (
        <g key={t}>
          <line x1={MARGIN.left} x2={width - MARGIN.right} y1={y(t)} y2={y(t)}
                stroke={GRID} strokeDasharray={t === 0 ? undefined : '3 3'} />
          <text x={MARGIN.left - 8} y={y(t)} dy="0.32em" textAnchor="end" fontSize={11} fill={AXIS}>
            {format(t)}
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
          <YAxis ticks={ticks} y={y} width={width} format={(v) => compact(v, currency)} />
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
          <YAxis ticks={ticks} y={y} width={width} format={(v) => compact(v, currency)} />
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

const WHOLE = new Intl.NumberFormat(undefined, { maximumFractionDigits: 0 })

/**
 * Daily values as a line over evenly spaced trading days (weekends leave no gaps). Moving a finger or
 * the mouse over it reports the nearest day through {@code onHover}, and null when it leaves.
 */
export function LineChart({ points, color, height = 240, label, onHover }: {
  points: { date: string; value: number }[]; color: string; height?: number; label: string
  onHover?: (index: number | null) => void
}) {
  const { ref, width } = useElementSize()
  const [hover, setHover] = useState<number | null>(null)
  const values = points.map((p) => p.value)
  const { lo, hi, ticks } = niceScale(Math.min(...values), Math.max(...values))
  const margin = { ...MARGIN, left: 56 }
  const plotW = Math.max(width - margin.left - margin.right, 0)
  const plotH = height - margin.top - margin.bottom
  const x = (i: number) => margin.left + (points.length > 1 ? (i / (points.length - 1)) * plotW : plotW / 2)
  const y = (v: number) => margin.top + plotH - ((v - lo) / (hi - lo)) * plotH
  const line = points.map((p, i) => `${i ? 'L' : 'M'}${x(i).toFixed(1)},${y(p.value).toFixed(1)}`).join('')
  const area = points.length ? `${line}L${x(points.length - 1)},${y(lo)}L${x(0)},${y(lo)}Z` : ''
  // about five date labels, spread evenly
  const labelEvery = Math.max(1, Math.ceil(points.length / 5))
  // short ranges label days (Dec 4); long ones months (Mar), with the year on the first label and in January
  const long = points.length > 70
  const dayFmt = new Intl.DateTimeFormat(undefined, { day: 'numeric', month: 'short', timeZone: 'UTC' })
  const monthFmt = new Intl.DateTimeFormat(undefined, { month: 'short', timeZone: 'UTC' })
  const monthYearFmt = new Intl.DateTimeFormat(undefined, { month: 'short', year: 'numeric', timeZone: 'UTC' })
  function dateLabel(iso: string, i: number) {
    const d = new Date(iso + 'T00:00:00Z')
    if (!long) return dayFmt.format(d)
    return (i === 0 || d.getUTCMonth() === 0 ? monthYearFmt : monthFmt).format(d)
  }
  // every labelEvery-th day, but none so close to the right edge that it would be cut off
  const showLabel = (i: number) => i % labelEvery === 0 && (i === 0 || points.length - 1 - i >= labelEvery / 2)

  function track(clientX: number, target: SVGSVGElement) {
    const left = target.getBoundingClientRect().left
    const i = Math.round(((clientX - left - margin.left) / plotW) * (points.length - 1))
    const clamped = Math.min(Math.max(i, 0), points.length - 1)
    setHover(clamped)
    onHover?.(clamped)
  }
  function leave() {
    setHover(null)
    onHover?.(null)
  }

  return (
    <Box ref={ref} h={height} style={{ touchAction: 'pan-y' }}>
      {width > 0 && points.length > 0 && (
        <svg width={width} height={height} role="img" aria-label={label}
             onPointerMove={(e) => track(e.clientX, e.currentTarget)} onPointerDown={(e) => track(e.clientX, e.currentTarget)}
             onPointerLeave={leave} onPointerCancel={leave}
             // a finger lifted ends the reading; a mouse keeps it while it stays over the chart
             onPointerUp={(e) => e.pointerType !== 'mouse' && leave()}>
          <YAxis ticks={ticks} y={y} width={width} format={(v) => WHOLE.format(v)} />
          {points.map((p, i) => showLabel(i) ? (
            <text key={p.date} x={x(i)} y={height - 8} textAnchor={i === 0 ? 'start' : 'middle'} fontSize={11} fill={AXIS}>
              {dateLabel(p.date, i)}
            </text>
          ) : null)}
          <path d={area} fill={color} opacity={0.12} />
          <path d={line} fill="none" stroke={color} strokeWidth={2} strokeLinejoin="round" />
          {hover !== null && (
            <g>
              <line x1={x(hover)} x2={x(hover)} y1={margin.top} y2={margin.top + plotH} stroke={AXIS} strokeDasharray="3 3" />
              <circle cx={x(hover)} cy={y(points[hover].value)} r={4} fill={color} />
            </g>
          )}
        </svg>
      )}
    </Box>
  )
}

/** A tiny trend line without axes, e.g. the last 30 days on an overview card. */
export function Sparkline({ values, color, width = 96, height = 36 }: {
  values: number[]; color: string; width?: number; height?: number
}) {
  if (values.length < 2) return null
  const min = Math.min(...values)
  const span = Math.max(...values) - min || 1
  const d = values.map((v, i) =>
    `${i ? 'L' : 'M'}${((i / (values.length - 1)) * (width - 2) + 1).toFixed(1)},${(height - 2 - ((v - min) / span) * (height - 4)).toFixed(1)}`,
  ).join('')
  return (
    <svg width={width} height={height} aria-hidden="true" style={{ display: 'block', flex: 'none' }}>
      <path d={d} fill="none" stroke={color} strokeWidth={1.75} strokeLinejoin="round" strokeLinecap="round" />
    </svg>
  )
}
