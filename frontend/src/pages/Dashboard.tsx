import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { api, type Account, type Customer } from '../api/client'
import { useLogout } from '../auth'
import { date, money } from '../format'
import TransferForm from './TransferForm'

const PAGE_SIZE = 10

export default function Dashboard({ me }: { me: Customer }) {
  const logout = useLogout()
  const accounts = useQuery({
    queryKey: ['customers', me.id, 'accounts'],
    queryFn: async () =>
      (await api.GET('/api/customers/{id}/accounts', { params: { path: { id: me.id } } })).data!,
  })
  const [selected, setSelected] = useState<string>()
  const current = accounts.data?.find((a) => a.accountNumber === selected) ?? accounts.data?.[0]

  return (
    <>
      <header className="topbar">
        <strong>Bank</strong>
        <span className="muted">
          {me.firstName} {me.lastName}
          {me.role === 'ADMIN' && <span className="badge">admin</span>}
        </span>
        <a href={`/api/customers/${me.id}/statement`} target="_blank" rel="noreferrer">
          PDF statement
        </a>
        <button className="link" onClick={() => logout.mutate()} disabled={logout.isPending}>
          Log out
        </button>
      </header>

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

function Transactions({ account }: { account: Account }) {
  const [page, setPage] = useState(0)
  const txs = useQuery({
    queryKey: ['accounts', account.accountNumber, 'transactions', page],
    queryFn: async () =>
      (await api.GET('/api/accounts/{accountNumber}/transactions', {
        params: {
          path: { accountNumber: account.accountNumber },
          query: { page, size: PAGE_SIZE, sort: ['createdAt,desc'] },
        },
      })).data!,
    placeholderData: keepPreviousData,
  })

  return (
    <section>
      <h2>Transactions</h2>
      {txs.isPending && <p className="muted">Loading…</p>}
      {txs.isError && <p className="error">{txs.error.message}</p>}
      {txs.data && (
        <>
          <table>
            <thead>
              <tr><th>Date</th><th>Description</th><th className="num">Amount</th><th className="num">Balance</th></tr>
            </thead>
            <tbody>
              {txs.data.content.map((t) => {
                const out = t.type === 'WITHDRAWAL' || t.type === 'TRANSFER_OUT'
                return (
                  <tr key={t.id}>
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
