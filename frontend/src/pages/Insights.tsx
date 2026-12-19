import {
  Alert, Badge, Box, Container, Group, Loader, Paper, Progress, SegmentedControl, Select, SimpleGrid, Stack, Text, Title,
} from '@mantine/core'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { useState, type ReactNode } from 'react'
import { api, type Insights as InsightsData } from '../api/client'
import { GroupedBarChart, LegendItem, StepLineChart } from '../charts'
import { money } from '../format'

const IN = 'var(--mantine-color-teal-6)'
const OUT = 'var(--mantine-color-red-6)'
const ACCOUNT_COLORS = ['blue', 'violet', 'orange', 'cyan', 'pink', 'lime'].map((c) => `var(--mantine-color-${c}-6)`)
const PERIODS = [{ value: '3', label: '3 months' }, { value: '6', label: '6 months' }, { value: '12', label: '12 months' }]

/** Where the customer's money came from and went: per month, per account and per payee. */
export default function Insights() {
  const [months, setMonths] = useState('6')
  const [currency, setCurrency] = useState<string>()
  const insights = useQuery({
    queryKey: ['insights', months, currency],
    queryFn: async () =>
      (await api.GET('/api/insights', { params: { query: { months: Number(months), currency } } })).data!,
    placeholderData: keepPreviousData,
  })
  const data = insights.data

  return (
    <Container size="md" py={{ base: 'lg', sm: 'xl' }}>
      <Group justify="space-between" mb="xs" wrap="wrap">
        <Title order={1} size="h2">Insights</Title>
        <Group gap="sm" w={{ base: '100%', xs: 'auto' }} wrap="nowrap">
          {data && data.currencies.length > 1 && (
            <Select aria-label="Currency" size="xs" w={90} data={data.currencies} value={data.currency}
                    onChange={(c) => c && setCurrency(c)} allowDeselect={false} />
          )}
          <SegmentedControl size="xs" data={PERIODS} value={months} onChange={setMonths} aria-label="Period"
                            style={{ flex: '1 1 auto' }} />
        </Group>
      </Group>
      <Text c="dimmed" size="sm" mb="lg">
        Moving money between your own accounts is not counted as money in or out.
      </Text>

      {insights.isPending && <Loader size="sm" />}
      {insights.isError && <Alert color="red" variant="light">{insights.error.message}</Alert>}
      {data && !data.currency && (
        <Paper withBorder radius="lg" p="xl">
          <Text c="dimmed" ta="center">Open an account to see insights about your money.</Text>
        </Paper>
      )}
      {data?.currency && (
        <Stack gap="lg" style={{ opacity: insights.isPlaceholderData ? 0.6 : 1, transition: 'opacity 150ms' }}>
          <Totals data={data} />
          <MoneyInOut data={data} />
          <Balances data={data} />
          <TopPayees data={data} />
        </Stack>
      )}
    </Container>
  )
}

function monthLabel(month: string, style: 'short' | 'long') {
  return new Intl.DateTimeFormat(undefined, { month: style, year: style === 'long' ? 'numeric' : undefined, timeZone: 'UTC' })
    .format(new Date(month + '-01T00:00:00Z'))
}

function Totals({ data }: { data: InsightsData }) {
  const moneyIn = data.months.reduce((s, m) => s + m.moneyIn, 0)
  const moneyOut = data.months.reduce((s, m) => s + m.moneyOut, 0)
  const net = moneyIn - moneyOut
  const tiles = [
    { label: 'Money in', value: money(moneyIn, data.currency), color: undefined },
    { label: 'Money out', value: money(moneyOut, data.currency), color: undefined },
    { label: 'Net', value: (net > 0 ? '+' : '') + money(net, data.currency), color: net < 0 ? 'red' : net > 0 ? 'teal' : undefined },
  ]
  return (
    <SimpleGrid cols={{ base: 1, xs: 3 }}>
      {tiles.map((t) => (
        <Paper key={t.label} withBorder radius="lg" p="md">
          <Text size="xs" c="dimmed" tt="uppercase" fw={700}>{t.label}</Text>
          <Text size="xl" fw={700} c={t.color} style={{ whiteSpace: 'nowrap' }}>{t.value}</Text>
        </Paper>
      ))}
    </SimpleGrid>
  )
}

function Section({ title, legend, children }: { title: string; legend?: ReactNode; children: ReactNode }) {
  return (
    <Paper withBorder radius="lg" p="md">
      <Group justify="space-between" mb="sm" wrap="wrap">
        <Title order={2} size="h4">{title}</Title>
        {legend && <Group gap="md">{legend}</Group>}
      </Group>
      {children}
    </Paper>
  )
}

function MoneyInOut({ data }: { data: InsightsData }) {
  const c = data.currency
  const groups = data.months.map((m) => ({
    label: monthLabel(m.month, 'short'),
    title: `${monthLabel(m.month, 'long')}: net ${money(m.net, c)}`,
    values: [
      { value: m.moneyIn, color: IN, title: `${monthLabel(m.month, 'long')}: ${money(m.moneyIn, c)} in` },
      { value: m.moneyOut, color: OUT, title: `${monthLabel(m.month, 'long')}: ${money(m.moneyOut, c)} out` },
    ],
  }))
  return (
    <Section title="Money in vs. out"
             legend={<><LegendItem color={IN}>Money in</LegendItem><LegendItem color={OUT}>Money out</LegendItem></>}>
      <GroupedBarChart groups={groups} currency={c}
                       label={`Money in and out per month, ${data.months.map((m) =>
                         `${monthLabel(m.month, 'long')}: ${money(m.moneyIn, c)} in, ${money(m.moneyOut, c)} out`).join('; ')}`} />
    </Section>
  )
}

function accountName(type: string, accountNumber: string) {
  return `${type === 'SAVINGS' ? 'Savings' : 'Checking'} ·${accountNumber.slice(-4)}`
}

function Balances({ data }: { data: InsightsData }) {
  const series = data.balances.map((b, i) => ({
    key: b.accountNumber,
    color: ACCOUNT_COLORS[i % ACCOUNT_COLORS.length],
    points: b.points.map((p) => ({ date: p.date, value: p.balance })),
  }))
  const current = data.balances.map((b) => b.points.at(-1)?.balance ?? 0)
  return (
    <Section title="Balance over time"
             legend={data.balances.map((b, i) => (
               <LegendItem key={b.accountNumber} color={series[i].color}>
                 {accountName(b.type, b.accountNumber)} {money(current[i], data.currency)}
                 {!b.open && ' (closed)'}
               </LegendItem>
             ))}>
      {series.length === 0
        ? <Text c="dimmed" size="sm">No accounts in {data.currency}.</Text>
        : <StepLineChart series={series} from={data.from} to={data.to} currency={data.currency}
                         label={`Balance over time. Now: ${data.balances.map((b, i) =>
                           `${accountName(b.type, b.accountNumber)} ${money(current[i], data.currency)}`).join(', ')}`} />}
    </Section>
  )
}

function TopPayees({ data }: { data: InsightsData }) {
  const max = Math.max(0, ...data.topPayees.map((p) => p.total))
  return (
    <Section title="Top payees">
      {data.topPayees.length === 0 && (
        <Text c="dimmed" size="sm">You haven't sent money to anyone in this period.</Text>
      )}
      <Stack gap="md">
        {data.topPayees.map((p) => (
          <Box key={p.accountNumber}>
            <Group justify="space-between" mb={4} wrap="nowrap">
              <Group gap="xs" wrap="nowrap" style={{ minWidth: 0 }}>
                <Text fw={500} truncate>{p.name}</Text>
                {p.saved && <Badge size="xs" variant="light">saved</Badge>}
              </Group>
              <Text size="sm" style={{ whiteSpace: 'nowrap' }}>
                <Text span fw={600}>{money(p.total, data.currency)}</Text>
                <Text span c="dimmed"> · {p.count} {p.count === 1 ? 'transfer' : 'transfers'}</Text>
              </Text>
            </Group>
            <Progress value={max ? (p.total / max) * 100 : 0} color="red" size="sm" radius="xl"
                      aria-label={`${p.name}: ${money(p.total, data.currency)}`} />
          </Box>
        ))}
      </Stack>
    </Section>
  )
}
