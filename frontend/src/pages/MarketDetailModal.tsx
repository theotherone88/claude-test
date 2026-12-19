import { Alert, Box, Group, Loader, Modal, SegmentedControl, SimpleGrid, Stack, Text } from '@mantine/core'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { api } from '../api/client'
import { LineChart } from '../charts'
import { day, points, signed } from '../format'
import { type MarketRange, type MarketSummary, RANGES, trendColor, zoneCity } from '../markets'
import { MarketStatus } from './Markets'

/** One index: its chart over a chosen range and the key figures. Opens as a sheet on phones. */
export function MarketDetailModal({ market: m, onClose }: { market: MarketSummary; onClose: () => void }) {
  const [range, setRange] = useState<MarketRange>('3M')
  const [hover, setHover] = useState<number | null>(null)
  const history = useQuery({
    queryKey: ['markets', m.symbol, range],
    queryFn: async () =>
      (await api.GET('/api/markets/{symbol}', { params: { path: { symbol: m.symbol }, query: { range } } })).data!,
    placeholderData: keepPreviousData,
  })
  const data = history.data
  const chart = data?.points.map((p) => ({ date: p.date, value: p.close })) ?? []
  const shown = hover !== null ? chart[hover] : undefined
  const color = trendColor(data?.change ?? 0)

  return (
    <Modal opened onClose={onClose} centered size="lg"
           title={<Group gap="xs"><Text fw={600}>{m.name}</Text><MarketStatus open={m.open} /></Group>}>
      <Stack gap="md">
        {/* the latest close, or the day under the finger / mouse while moving over the chart */}
        <Box>
          <Text fz={28} fw={700} lh={1.2} style={{ fontVariantNumeric: 'tabular-nums' }}>
            {points(shown?.value ?? m.value)}
          </Text>
          {shown
            ? <Text size="sm" c="dimmed">Close on {day(shown.date)}</Text>
            : data?.change != null && (
              <Text size="sm" fw={600} c={color} style={{ fontVariantNumeric: 'tabular-nums' }}>
                {signed(data.change)} ({signed(data.changePercent ?? 0, true)}){' '}
                <Text span c="dimmed" fw={400} inherit>over {range === '1Y' ? 'the past year' : `${range[0]} month${range[0] === '1' ? '' : 's'}`}</Text>
              </Text>
            )}
        </Box>

        <SegmentedControl fullWidth data={RANGES} value={range} onChange={(v) => setRange(v as MarketRange)}
                          aria-label="Time range" />

        {history.isPending && <Loader size="sm" />}
        {history.isError && <Alert color="red" variant="light">{history.error.message}</Alert>}
        {chart.length > 0 && (
          <Box style={{ opacity: history.isPlaceholderData ? 0.5 : 1, transition: 'opacity 150ms' }}>
            <LineChart points={chart} color={color} height={220} onHover={setHover}
                       label={`${m.name} closing values over ${range}`} />
          </Box>
        )}

        <SimpleGrid cols={{ base: 2, xs: 4 }} spacing="sm" verticalSpacing="sm">
          <Figure label="Previous close" value={points(m.previousClose)} />
          <Figure label="Day's change" value={signed(m.changePercent, true)} color={trendColor(m.change)} />
          <Figure label="52-week high" value={points(m.high52Weeks)} />
          <Figure label="52-week low" value={points(m.low52Weeks)} />
        </SimpleGrid>

        <Text size="xs" c="dimmed">
          {m.exchange} · trades {m.opensAt}–{m.closesAt} {zoneCity(m.timeZone)} time, Monday to Friday · last close{' '}
          {day(m.asOf)}. Sample data, not real market prices.
        </Text>
      </Stack>
    </Modal>
  )
}

function Figure({ label, value, color }: { label: string; value: string; color?: string }) {
  return (
    <Box>
      <Text size="xs" c="dimmed">{label}</Text>
      <Text fw={600} c={color} style={{ fontVariantNumeric: 'tabular-nums' }}>{value}</Text>
    </Box>
  )
}
