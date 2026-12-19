import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { type FormEvent, useState } from 'react'
import { api, ApiError, type Account } from '../api/client'
import { money } from '../format'

/** Value of the "To" option that switches to typing an account number by hand. */
const MANUAL = 'manual'

/**
 * Sends money from one of the customer's open accounts to another of their own accounts,
 * to another customer picked by name, or to any account number typed in. The backend checks
 * ownership of the source account, the balance and that both accounts use the same currency.
 */
export default function TransferForm({ customerId, accounts, from: initialFrom }: {
  customerId: number
  accounts: Account[]
  from: string
}) {
  const queryClient = useQueryClient()
  const open = accounts.filter((a) => a.status === 'OPEN')
  const [from, setFrom] = useState(initialFrom)
  const [to, setTo] = useState('')
  const [manual, setManual] = useState(false)
  const [amount, setAmount] = useState('')
  const [description, setDescription] = useState('')
  const source = open.find((a) => a.accountNumber === from) ?? open[0]
  const recipients = useQuery({
    queryKey: ['transfers', 'recipients'],
    queryFn: async () => (await api.GET('/api/transfers/recipients')).data!,
  })

  const transfer = useMutation({
    mutationFn: async () =>
      (await api.POST('/api/transfers', {
        body: {
          fromAccountNumber: source.accountNumber,
          toAccountNumber: to.trim(),
          amount: Number(amount),
          description: description.trim() || undefined,
        },
      })).data!,
    onSuccess: () => {
      setTo('')
      setManual(false)
      setAmount('')
      setDescription('')
      // balances and statements changed on the source and, if it is ours, the target
      queryClient.invalidateQueries({ queryKey: ['customers', customerId, 'accounts'] })
      queryClient.invalidateQueries({ queryKey: ['accounts'] })
    },
  })

  if (!source) return null

  const fieldErrors = transfer.error instanceof ApiError ? transfer.error.problem.errors ?? {} : {}
  // only accounts in the source's currency: the backend refuses the others anyway
  const ownTargets = open.filter((a) => a.accountNumber !== source.accountNumber && a.currency === source.currency)
  const others = recipients.data?.filter((r) => r.currency === source.currency) ?? []
  const sentTo = (n: string) => {
    const r = recipients.data?.find((x) => x.accountNumber === n)
    return r ? `${r.firstName} ${r.lastName} (${n})` : n
  }

  function pick(value: string) {
    setManual(value === MANUAL)
    setTo(value === MANUAL ? '' : value)
  }

  function submit(e: FormEvent) {
    e.preventDefault()
    transfer.mutate()
  }

  return (
    <section>
      <h2>Transfer money</h2>
      <form className="card transfer" onSubmit={submit} onChange={() => transfer.isSuccess && transfer.reset()}>
        <label>
          From
          <select value={source.accountNumber} onChange={(e) => setFrom(e.target.value)}>
            {open.map((a) => (
              <option key={a.accountNumber} value={a.accountNumber}>
                {a.type.toLowerCase()} · {a.accountNumber}
              </option>
            ))}
          </select>
        </label>
        <label>
          To
          <select required value={manual ? MANUAL : to} onChange={(e) => pick(e.target.value)}>
            <option value="" disabled>Choose a recipient…</option>
            {ownTargets.length > 0 && (
              <optgroup label="Your accounts">
                {ownTargets.map((a) => (
                  <option key={a.accountNumber} value={a.accountNumber}>
                    {a.type.toLowerCase()} · {a.accountNumber}
                  </option>
                ))}
              </optgroup>
            )}
            {others.length > 0 && (
              <optgroup label="Other customers">
                {others.map((r) => (
                  <option key={r.accountNumber} value={r.accountNumber}>
                    {r.firstName} {r.lastName} · {r.type.toLowerCase()} · {r.accountNumber}
                  </option>
                ))}
              </optgroup>
            )}
            <option value={MANUAL}>Other account number…</option>
          </select>
          {manual && (
            <input required inputMode="numeric" autoComplete="off" autoFocus aria-label="Account number"
                   placeholder="e.g. 0123456789" value={to} onChange={(e) => setTo(e.target.value)} />
          )}
          {recipients.isError && <span className="error">Could not load recipients: {recipients.error.message}</span>}
          {fieldErrors.toAccountNumber && <span className="error">{fieldErrors.toAccountNumber}</span>}
        </label>
        <label>
          Amount ({source.currency})
          <input required type="number" min="0.01" step="0.01" max={source.balance}
                 value={amount} onChange={(e) => setAmount(e.target.value)} />
          {fieldErrors.amount && <span className="error">{fieldErrors.amount}</span>}
        </label>
        <label>
          Reference
          <input maxLength={255} placeholder="optional" value={description} onChange={(e) => setDescription(e.target.value)} />
        </label>
        <div className="actions">
          <button type="submit" disabled={transfer.isPending}>
            {transfer.isPending ? 'Sending…' : 'Send'}
          </button>
          {transfer.isError && <span className="error">{transfer.error.message}</span>}
          {transfer.isSuccess && (
            <span className="success">
              Sent {money(transfer.data.outgoing.amount, source.currency)} to {sentTo(transfer.data.toAccountNumber)}.
            </span>
          )}
        </div>
      </form>
    </section>
  )
}
