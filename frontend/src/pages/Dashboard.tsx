import {
  Alert, Anchor, Badge, Box, Button, Checkbox, Container, Group, Loader, Pagination, Paper, Select, SimpleGrid,
  Stack, Table, Text, TextInput, Title, UnstyledButton,
} from '@mantine/core'
import { useDebouncedValue } from '@mantine/hooks'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { api, type Account, type Customer } from '../api/client'
import { date, money } from '../format'
import { CloseAccount, OpenAccountCard } from './AccountActions'
import TransferForm from './TransferForm'

const PAGE_SIZE = 10

export default function Dashboard({ me }: { me: Customer }) {
  const accounts = useQuery({
    queryKey: ['customers', me.id, 'accounts'],
    queryFn: async () =>
      (await api.GET('/api/customers/{id}/accounts', { params: { path: { id: me.id } } })).data!,
  })
  const [selected, setSelected] = useState<string>()
  const current = accounts.data?.find((a) => a.accountNumber === selected) ?? accounts.data?.[0]

  return (
    <>

      <Container size="md" py={{ base: 'lg', sm: 'xl' }}>
        <Title order={1} size="h2" mb="lg">Your accounts</Title>
        {accounts.isPending && <Loader size="sm" />}
        {accounts.isError && <Alert color="red" variant="light">{accounts.error.message}</Alert>}
        {accounts.data?.length === 0 && (
          <Text c="dimmed" mb="md">You have no accounts yet. Open one to get started.</Text>
        )}

        {accounts.data && (
          <SimpleGrid cols={{ base: 1, xs: 2, sm: 3 }}>
            {accounts.data.map((a) => (
              <AccountCard key={a.accountNumber} account={a} selected={a === current}
                           onSelect={() => setSelected(a.accountNumber)} />
            ))}
            <OpenAccountCard customerId={me.id} onOpened={(a) => setSelected(a.accountNumber)} />
          </SimpleGrid>
        )}

        {current?.status === 'OPEN' && (
          <CloseAccount key={`close-${current.accountNumber}`} customerId={me.id} account={current} />
        )}

        {current?.status === 'OPEN' && (
          <TransferForm key={`transfer-${current.accountNumber}`} customerId={me.id}
                        accounts={accounts.data!} from={current.accountNumber} />
        )}
        {current && <Transactions key={current.accountNumber} account={current} />}
      </Container>
    </>
  )
}

function AccountCard({ account: a, selected, onSelect }: { account: Account; selected: boolean; onSelect: () => void }) {
  return (
    <UnstyledButton onClick={onSelect} aria-pressed={selected} className="account-card">
      <Paper withBorder radius="lg" p="md" h="100%"
             style={{
               background: 'var(--mantine-color-default)',
               ...(selected && {
                 borderColor: 'var(--mantine-primary-color-filled)',
                 boxShadow: '0 0 0 1px var(--mantine-primary-color-filled)',
               }),
             }}>
        <Group gap="xs" wrap="nowrap">
          <Text size="sm" c="dimmed" tt="capitalize">{a.type.toLowerCase()}</Text>
          <Text size="sm" c="dimmed" ff="monospace">{a.accountNumber}</Text>
          {a.status === 'CLOSED' && <Badge size="xs" variant="outline" color="gray">closed</Badge>}
        </Group>
        <Text fz={24} fw={700} mt={4} style={{ fontVariantNumeric: 'tabular-nums' }}
              c={a.status === 'CLOSED' ? 'dimmed' : undefined}>
          {money(a.balance, a.currency)}
        </Text>
      </Paper>
    </UnstyledButton>
  )
}

type SortField = 'createdAt' | 'amount' | 'balanceAfter'
type Sort = { field: SortField; dir: 'asc' | 'desc' }
const NEWEST_FIRST: Sort = { field: 'createdAt', dir: 'desc' }
/** Same limit as the backend's StatementService.MAX_SELECTED. */
const MAX_SELECTED = 500
const NUM = { textAlign: 'right', fontVariantNumeric: 'tabular-nums', whiteSpace: 'nowrap' } as const

/** On phones there are no column headers to tap, so the orders are offered in a menu. */
const SORTS: { value: string; label: string }[] = [
  { value: 'createdAt,desc', label: 'Newest first' },
  { value: 'createdAt,asc', label: 'Oldest first' },
  { value: 'amount,desc', label: 'Largest amount' },
  { value: 'amount,asc', label: 'Smallest amount' },
  { value: 'balanceAfter,desc', label: 'Highest balance' },
  { value: 'balanceAfter,asc', label: 'Lowest balance' },
]

function Transactions({ account }: { account: Account }) {
  const [search, setSearch] = useState('')
  const [sort, setSort] = useState<Sort>(NEWEST_FIRST)
  // waits until typing stops, so there is not a request per key
  const [debounced] = useDebouncedValue(search.trim(), 300)
  const q = debounced
  // the page belongs to one search and order: a new search or order starts again at the first page
  const view = `${q}|${sort.field},${sort.dir}`
  const [paging, setPaging] = useState({ view, page: 0 })
  const page = paging.view === view ? paging.page : 0
  const setPage = (p: number) => setPaging({ view, page: p })
  // forget the page when the search or order changes, so coming back to an earlier view starts at page 1 too
  const firstPage = () => setPaging({ view: '', page: 0 })
  // ticked transaction ids; kept across pages, searches and sort orders of this account
  const [selected, setSelected] = useState<ReadonlySet<number>>(new Set())
  const txs = useQuery({
    queryKey: ['accounts', account.accountNumber, 'transactions', { page, q, sort }],
    queryFn: async () =>
      (await api.GET('/api/accounts/{accountNumber}/transactions', {
        params: {
          path: { accountNumber: account.accountNumber },
          query: { page, size: PAGE_SIZE, sort: [`${sort.field},${sort.dir}`], q: q || undefined },
        },
      })).data!,
    placeholderData: keepPreviousData,
  })

  /** Same column: flip the direction. New column: start with newest / largest / highest first. */
  function sortBy(field: SortField) {
    firstPage()
    setSort((s) => (s.field === field ? { field, dir: s.dir === 'desc' ? 'asc' : 'desc' } : { field, dir: 'desc' }))
  }

  function sortHeader(field: SortField, label: string, numeric: boolean) {
    const active = sort.field === field
    return (
      <Table.Th style={numeric ? NUM : undefined}
                aria-sort={active ? (sort.dir === 'asc' ? 'ascending' : 'descending') : 'none'}>
        <UnstyledButton onClick={() => sortBy(field)} title={`Sort by ${label.toLowerCase()}`}
                        fz="sm" fw={active ? 700 : 500} c={active ? undefined : 'dimmed'}>
          {label}{' '}
          <Text span fz={10} opacity={0.7} aria-hidden="true">
            {active ? (sort.dir === 'asc' ? '▲' : '▼') : '↕'}
          </Text>
        </UnstyledButton>
      </Table.Th>
    )
  }

  function toggle(ids: number[], on: boolean) {
    setSelected((prev) => {
      const next = new Set(prev)
      for (const id of ids) {
        if (on) next.add(id)
        else next.delete(id)
      }
      return next
    })
  }

  const pageIds = txs.data?.content.map((t) => t.id) ?? []
  const pageSelected = pageIds.filter((id) => selected.has(id)).length
  const tooMany = selected.size > MAX_SELECTED
  // ids in date order make the link stable whatever order they were ticked in
  const pdfHref = `/api/accounts/${account.accountNumber}/statement?ids=${[...selected].sort((a, b) => a - b).join(',')}`

  return (
    <section>
      <Title order={2} size="h4" mt="xl" mb="sm">Transactions</Title>
      <Group mb="sm" justify="space-between" wrap="wrap">
        <Group gap="sm" w={{ base: '100%', sm: 'auto' }}>
          <TextInput type="search" placeholder="Search descriptions…" aria-label="Search transactions by description"
                     w={{ base: 'auto', sm: 300 }} style={{ flex: '1 1 150px' }} value={search} onChange={(e) => { firstPage(); setSearch(e.currentTarget.value) }}
                     rightSection={txs.isFetching && q ? <Loader size={14} /> : null} />
          <Select hiddenFrom="sm" aria-label="Order" data={SORTS} value={`${sort.field},${sort.dir}`} w={170} style={{ flex: 'none' }}
                  allowDeselect={false} comboboxProps={{ position: 'bottom-end', width: 180 }}
                  onChange={(v) => {
                    if (!v) return
                    const [field, dir] = v.split(',') as [SortField, Sort['dir']]
                    firstPage()
                    setSort({ field, dir })
                  }} />
          {(search || sort.field !== NEWEST_FIRST.field || sort.dir !== NEWEST_FIRST.dir) && (
            <Button variant="subtle" size="compact-sm" onClick={() => { firstPage(); setSearch(''); setSort(NEWEST_FIRST) }}>
              Reset
            </Button>
          )}
        </Group>
        {selected.size > 0 && (
          <Group gap="sm">
            <Text size="sm" fw={500}>{selected.size} selected</Text>
            {tooMany
              ? <Text size="sm" c="red">At most {MAX_SELECTED} per PDF</Text>
              : <Button component="a" href={pdfHref} target="_blank" rel="noreferrer" size="xs">PDF of selected</Button>}
            <Anchor component="button" type="button" size="sm" onClick={() => setSelected(new Set())}>Clear</Anchor>
          </Group>
        )}
      </Group>

      {txs.isPending && <Loader size="sm" />}
      {txs.isError && <Alert color="red" variant="light">{txs.error.message}</Alert>}
      {txs.data && (
        <Stack gap="md">
          {/* phones: a list, each row ticks the transaction for the PDF */}
          <Paper withBorder radius="lg" hiddenFrom="sm" style={{ overflow: 'hidden' }}>
            {txs.data.content.length === 0 && (
              <Text c="dimmed" size="sm" ta="center" py="lg">
                {q ? <>No transactions match “{q}”.</> : 'No transactions yet.'}
              </Text>
            )}
            {txs.data.content.map((t) => {
              const out = t.type === 'WITHDRAWAL' || t.type === 'TRANSFER_OUT'
              const picked = selected.has(t.id)
              return (
                <label key={t.id} className="tx-row" data-picked={picked || undefined}>
                  <Checkbox checked={picked} onChange={(e) => toggle([t.id], e.currentTarget.checked)}
                            aria-label={`Select ${t.description || t.type.toLowerCase()} on ${date(t.createdAt)}`} />
                  <Box style={{ flex: 1, minWidth: 0 }}>
                    <Text fw={500} truncate>
                      {t.description || <Text span tt="capitalize" inherit>{t.type.toLowerCase().replace('_', ' ')}</Text>}
                    </Text>
                    <Text size="xs" c="dimmed">{date(t.createdAt)}</Text>
                  </Box>
                  <Box ta="right" style={{ flex: 'none' }}>
                    <Text fw={600} c={out ? 'red' : 'teal'} style={NUM}>{money(out ? -t.amount : t.amount, account.currency)}</Text>
                    <Text size="xs" c="dimmed" style={NUM}>{money(t.balanceAfter, account.currency)}</Text>
                  </Box>
                </label>
              )
            })}
          </Paper>

          <Paper withBorder radius="lg" visibleFrom="sm" style={{ overflow: 'hidden' }}>
            <Table.ScrollContainer minWidth={560}>
              <Table verticalSpacing="sm" highlightOnHover>
                <Table.Thead>
                  <Table.Tr>
                    <Table.Th w={40}>
                      <Checkbox aria-label="Select all transactions on this page" size="xs"
                                disabled={pageIds.length === 0}
                                checked={pageIds.length > 0 && pageSelected === pageIds.length}
                                indeterminate={pageSelected > 0 && pageSelected < pageIds.length}
                                onChange={(e) => toggle(pageIds, e.currentTarget.checked)} />
                    </Table.Th>
                    {sortHeader('createdAt', 'Date', false)}
                    <Table.Th><Text fz="sm" fw={500} c="dimmed">Description</Text></Table.Th>
                    {sortHeader('amount', 'Amount', true)}
                    {sortHeader('balanceAfter', 'Balance', true)}
                  </Table.Tr>
                </Table.Thead>
                <Table.Tbody>
                  {txs.data.content.length === 0 && (
                    <Table.Tr>
                      <Table.Td colSpan={5}>
                        <Text c="dimmed" size="sm" ta="center" py="md">
                          {q ? <>No transactions match “{q}”.</> : 'No transactions yet.'}
                        </Text>
                      </Table.Td>
                    </Table.Tr>
                  )}
                  {txs.data.content.map((t) => {
                    const out = t.type === 'WITHDRAWAL' || t.type === 'TRANSFER_OUT'
                    const picked = selected.has(t.id)
                    return (
                      <Table.Tr key={t.id} bg={picked ? 'var(--mantine-primary-color-light)' : undefined}>
                        <Table.Td>
                          <Checkbox size="xs" checked={picked}
                                    aria-label={`Select ${t.description || t.type.toLowerCase()} on ${date(t.createdAt)}`}
                                    onChange={(e) => toggle([t.id], e.currentTarget.checked)} />
                        </Table.Td>
                        <Table.Td style={{ whiteSpace: 'nowrap' }}>{date(t.createdAt)}</Table.Td>
                        <Table.Td>
                          {t.description || <Text span c="dimmed" tt="capitalize">{t.type.toLowerCase().replace('_', ' ')}</Text>}
                        </Table.Td>
                        <Table.Td style={NUM} c={out ? 'red' : 'teal'} fw={500}>
                          {money(out ? -t.amount : t.amount, account.currency)}
                        </Table.Td>
                        <Table.Td style={NUM}>{money(t.balanceAfter, account.currency)}</Table.Td>
                      </Table.Tr>
                    )
                  })}
                </Table.Tbody>
              </Table>
            </Table.ScrollContainer>
          </Paper>
          {txs.data.totalPages > 1 && (
            <Group justify="center">
              <Pagination total={txs.data.totalPages} value={page + 1} onChange={(p) => setPage(p - 1)}
                          size="sm" siblings={0} boundaries={1} getControlProps={(c) => ({
                            'aria-label': c === 'previous' ? 'Newer' : c === 'next' ? 'Older' : undefined,
                          })} />
            </Group>
          )}
        </Stack>
      )}
    </section>
  )
}
