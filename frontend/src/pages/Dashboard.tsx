import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { useEffect, useState } from 'react'
import { api, type Account, type Customer } from '../api/client'
import { date, money } from '../format'
import { TopBar } from '../TopBar'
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
      <TopBar me={me} />

      <main className="page">
        <h1>Your accounts</h1>
        {accounts.isPending && <p className="muted">Loading accounts…</p>}
        {accounts.isError && <p className="error">{accounts.error.message}</p>}
        {accounts.data?.length === 0 && <p className="muted">You have no accounts yet.</p>}

        <div className="accounts">
          {accounts.data?.map((a) => (
            <button key={a.accountNumber}
                    className={'card account' + (a === current ? ' selected' : '')}
                    onClick={() => setSelected(a.accountNumber)}>
              <span className="muted">
                {a.type.toLowerCase()} · {a.accountNumber}
                {a.status === 'CLOSED' && <span className="badge">closed</span>}
              </span>
              <span className="balance">{money(a.balance, a.currency)}</span>
            </button>
          ))}
        </div>

        {current?.status === 'OPEN' && (
          <TransferForm key={`transfer-${current.accountNumber}`} customerId={me.id}
                        accounts={accounts.data!} from={current.accountNumber} />
        )}
        {current && <Transactions key={current.accountNumber} account={current} />}
      </main>
    </>
  )
}

type SortField = 'createdAt' | 'amount' | 'balanceAfter'
type Sort = { field: SortField; dir: 'asc' | 'desc' }
const NEWEST_FIRST: Sort = { field: 'createdAt', dir: 'desc' }
/** Same limit as the backend's StatementService.MAX_SELECTED. */
const MAX_SELECTED = 500

/** Waits until {@code value} has stopped changing for {@code ms}, so typing does not send a request per key. */
function useDebounced<T>(value: T, ms: number): T {
  const [debounced, setDebounced] = useState(value)
  useEffect(() => {
    const t = setTimeout(() => setDebounced(value), ms)
    return () => clearTimeout(t)
  }, [value, ms])
  return debounced
}

function Transactions({ account }: { account: Account }) {
  const [search, setSearch] = useState('')
  const [sort, setSort] = useState<Sort>(NEWEST_FIRST)
  const q = useDebounced(search.trim(), 300)
  // the page belongs to one search and order: a new search or order starts again at the first page
  const view = `${q}|${sort.field},${sort.dir}`
  const [paging, setPaging] = useState({ view, page: 0 })
  const page = paging.view === view ? paging.page : 0
  const setPage = (p: number) => setPaging({ view, page: p })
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
    setSort((s) => (s.field === field ? { field, dir: s.dir === 'desc' ? 'asc' : 'desc' } : { field, dir: 'desc' }))
  }

  function sortHeader(field: SortField, label: string) {
    const active = sort.field === field
    return (
      <th className="num" aria-sort={active ? (sort.dir === 'asc' ? 'ascending' : 'descending') : 'none'}>
        <button type="button" className={'sort' + (active ? ' active' : '')} onClick={() => sortBy(field)}
                title={`Sort by ${label.toLowerCase()}`}>
          {label} <span aria-hidden="true">{active ? (sort.dir === 'asc' ? '▲' : '▼') : '↕'}</span>
        </button>
      </th>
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
      <h2>Transactions</h2>
      <div className="tx-tools">
        <input type="search" placeholder="Search descriptions…" aria-label="Search transactions by description"
               value={search} onChange={(e) => setSearch(e.target.value)} />
        {(q || sort !== NEWEST_FIRST) && (
          <button type="button" className="link" onClick={() => { setSearch(''); setSort(NEWEST_FIRST) }}>
            Reset
          </button>
        )}
        {selected.size > 0 && (
          <div className="selection">
            <span>{selected.size} selected</span>
            {tooMany
              ? <span className="error">At most {MAX_SELECTED} per PDF</span>
              : <a className="button" href={pdfHref} target="_blank" rel="noreferrer">PDF of selected</a>}
            <button type="button" className="link" onClick={() => setSelected(new Set())}>Clear</button>
          </div>
        )}
      </div>
      {txs.isPending && <p className="muted">Loading…</p>}
      {txs.isError && <p className="error">{txs.error.message}</p>}
      {txs.data && (
        <>
          <table>
            <thead>
              <tr>
                <th className="pick">
                  <input type="checkbox" aria-label="Select all transactions on this page"
                         disabled={pageIds.length === 0}
                         checked={pageIds.length > 0 && pageSelected === pageIds.length}
                         ref={(el) => {
                           if (el) el.indeterminate = pageSelected > 0 && pageSelected < pageIds.length
                         }}
                         onChange={(e) => toggle(pageIds, e.target.checked)} />
                </th>
                {sortHeader('createdAt', 'Date')}
                <th>Description</th>
                {sortHeader('amount', 'Amount')}
                {sortHeader('balanceAfter', 'Balance')}
              </tr>
            </thead>
            <tbody>
              {txs.data.content.length === 0 && (
                <tr><td colSpan={5} className="muted">
                  {q ? <>No transactions match “{q}”.</> : 'No transactions yet.'}
                </td></tr>
              )}
              {txs.data.content.map((t) => {
                const out = t.type === 'WITHDRAWAL' || t.type === 'TRANSFER_OUT'
                return (
                  <tr key={t.id} className={selected.has(t.id) ? 'picked' : undefined}>
                    <td className="pick">
                      <input type="checkbox" checked={selected.has(t.id)}
                             aria-label={`Select ${t.description || t.type.toLowerCase()} on ${date(t.createdAt)}`}
                             onChange={(e) => toggle([t.id], e.target.checked)} />
                    </td>
                    <td>{date(t.createdAt)}</td>
                    <td>{t.description || <span className="muted">{t.type.toLowerCase().replace('_', ' ')}</span>}</td>
                    <td className={'num ' + (out ? 'out' : 'in')}>
                      {money(out ? -t.amount : t.amount, account.currency)}
                    </td>
                    <td className="num">{money(t.balanceAfter, account.currency)}</td>
                  </tr>
                )
              })}
            </tbody>
          </table>
          {txs.data.totalPages > 1 && (
            <div className="pager">
              <button onClick={() => setPage(page - 1)} disabled={page === 0}>Newer</button>
              <span className="muted">Page {page + 1} of {txs.data.totalPages}</span>
              <button onClick={() => setPage(page + 1)} disabled={page + 1 >= txs.data.totalPages}>Older</button>
            </div>
          )}
        </>
      )}
    </section>
  )
}
