import { Alert, Badge, Box, Container, Group, Loader, Paper, SimpleGrid, Stack, Text, Title, UnstyledButton } from '@mantine/core'
import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { api } from '../api/client'
import { Sparkline } from '../charts'
import { day, points, signed } from '../format'
import { type MarketSummary, REGIONS, trendColor } from '../markets'
import { MarketDetailModal } from './MarketDetailModal'

/** The major stock market indices by region, each with its latest close, the day's change and a trend line. */
export default function Markets() {
  const markets = useQuery({
    queryKey: ['markets'],
    queryFn: async () => (await api.GET('/api/markets')).data!,
    refetchInterval: 60_000, // keeps the open / closed badges current
  })
  const [chosen, setChosen] = useState<MarketSummary>()
  const asOf = markets.data?.map((m) => m.asOf).sort().at(-1)

  return (
    <Container size="md" py={{ base: 'lg', sm: 'xl' }}>
      <Title order={1} size="h2" mb={4}>Markets</Title>
      <Text c="dimmed" size="sm" mb="md">
        The major stock market indices{asOf && <> at the close of {day(asOf)}</>}. Values are in index points.
      </Text>
      <Alert variant="light" color="yellow" mb="lg" title="Sample data">
        These are made-up values for demonstration, not real market prices, and not investment advice.
      </Alert>

      {markets.isPending && <Loader size="sm" />}
      {markets.isError && <Alert color="red" variant="light">{markets.error.message}</Alert>}
      {markets.data?.length === 0 && (
        <Paper withBorder radius="lg" p="xl"><Text c="dimmed" ta="center">No market data yet.</Text></Paper>
      )}

      <Stack gap="xl">
        {REGIONS.map((region) => {
          const list = markets.data?.filter((m) => m.region === region.value) ?? []
          return list.length > 0 && (
            <section key={region.value}>
              <Title order={2} size="h4" mb="sm">{region.label}</Title>
              <SimpleGrid cols={{ base: 1, xs: 2, lg: 3 }} spacing="sm">
                {list.map((m) => <IndexCard key={m.symbol} market={m} onOpen={() => setChosen(m)} />)}
              </SimpleGrid>
            </section>
          )
        })}
      </Stack>

      {chosen && <MarketDetailModal key={chosen.symbol} market={chosen} onClose={() => setChosen(undefined)} />}
    </Container>
  )
}

function IndexCard({ market: m, onOpen }: { market: MarketSummary; onOpen: () => void }) {
  const color = trendColor(m.change)
  return (
    <UnstyledButton onClick={onOpen} className="account-card"
                    aria-label={`${m.name}: ${points(m.value)}, ${signed(m.changePercent, true)}. Show chart`}>
      <Paper withBorder radius="lg" p="md" h="100%" style={{ background: 'var(--mantine-color-default)' }}>
        <Group justify="space-between" wrap="nowrap" gap="xs" mb={6}>
          <Text fw={600} truncate>{m.name}</Text>
          <MarketStatus open={m.open} />
        </Group>
        <Group justify="space-between" align="flex-end" wrap="nowrap" gap="sm">
          <Box style={{ minWidth: 0 }}>
            <Text fz={22} fw={700} lh={1.2} style={{ fontVariantNumeric: 'tabular-nums' }}>{points(m.value)}</Text>
            <Text size="sm" fw={600} c={color} style={{ fontVariantNumeric: 'tabular-nums', whiteSpace: 'nowrap' }}>
              {signed(m.change)} ({signed(m.changePercent, true)})
            </Text>
            <Text size="xs" c="dimmed" mt={2} truncate>{m.symbol} · {m.exchange}</Text>
          </Box>
          <Sparkline values={m.recent} color={color} />
        </Group>
      </Paper>
    </UnstyledButton>
  )
}

/** A small "Open" / "Closed" badge, from the exchange's trading hours. */
export function MarketStatus({ open }: { open: boolean }) {
  return (
    <Badge size="sm" variant="light" color={open ? 'teal' : 'gray'} style={{ flex: 'none' }}
           leftSection={<Box w={6} h={6} style={{ borderRadius: '50%', background: 'currentColor' }} />}>
      {open ? 'Open' : 'Closed'}
    </Badge>
  )
}
