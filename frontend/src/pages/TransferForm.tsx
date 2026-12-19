import { Alert, Button, Group, NumberInput, Paper, Select, SimpleGrid, Stack, TextInput, Title } from '@mantine/core'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { type FormEvent, useState } from 'react'
import { api, ApiError, type Account } from '../api/client'
import { money } from '../format'

/** Value of the "To" option that switches to typing an account number by hand. */
const MANUAL = 'manual'

const label = (a: Account) => `${a.type.toLowerCase()} · ${a.accountNumber}`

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
  const [amount, setAmount] = useState<string | number>('')
  const [description, setDescription] = useState('')
  const [missingTo, setMissingTo] = useState(false)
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

  const errors = transfer.error instanceof ApiError ? transfer.error.problem.errors ?? {} : {}
  // only accounts in the source's currency: the backend refuses the others anyway
  const ownTargets = open.filter((a) => a.accountNumber !== source.accountNumber && a.currency === source.currency)
  const others = recipients.data?.filter((r) => r.currency === source.currency) ?? []
  const toOptions = [
    ...(ownTargets.length ? [{ group: 'Your accounts', items: ownTargets.map((a) => ({ value: a.accountNumber, label: label(a) })) }] : []),
    ...(others.length ? [{
      group: 'Other customers',
      items: others.map((r) => ({
        value: r.accountNumber,
        label: `${r.firstName} ${r.lastName} · ${r.type.toLowerCase()} · ${r.accountNumber}`,
      })),
    }] : []),
    { group: 'Anyone else', items: [{ value: MANUAL, label: 'Other account number…' }] },
  ]
  const sentTo = (n: string) => {
    const r = recipients.data?.find((x) => x.accountNumber === n)
    return r ? `${r.firstName} ${r.lastName} (${n})` : n
  }

  /** Any edit after a transfer clears its "Sent" message. */
  function edited() {
    if (transfer.isSuccess) transfer.reset()
  }

  function pick(value: string | null) {
    edited()
    setMissingTo(false)
    setManual(value === MANUAL)
    setTo(value === MANUAL || value === null ? '' : value)
  }

  function submit(e: FormEvent) {
    e.preventDefault()
    // Mantine's Select is not a native select, so the browser does not check "required" for it
    if (!to.trim()) {
      setMissingTo(true)
      return
    }
    transfer.mutate()
  }

  return (
    <section>
      <Title order={2} size="h4" mt="xl" mb="sm">Transfer money</Title>
      <Paper withBorder radius="lg" p="lg">
        <form onSubmit={submit}>
          <Stack>
            <SimpleGrid cols={{ base: 1, sm: 2, md: 4 }}>
              <Select label="From" allowDeselect={false} value={source.accountNumber}
                      data={open.map((a) => ({ value: a.accountNumber, label: label(a) }))}
                      onChange={(v) => { edited(); if (v) setFrom(v) }} />
              <Select label="To" placeholder="Choose a recipient…" searchable nothingFoundMessage="No match"
                      withAsterisk data={toOptions} value={manual ? MANUAL : to || null} onChange={pick}
                      error={(missingTo && !manual && 'Choose who to send to')
                        || (recipients.isError && `Could not load recipients: ${recipients.error.message}`)
                        || (!manual && errors.toAccountNumber)} />
              <NumberInput label={`Amount (${source.currency})`} required min={0.01} max={source.balance}
                           decimalScale={2} fixedDecimalScale hideControls thousandSeparator
                           value={amount} onChange={(v) => { edited(); setAmount(v) }} error={errors.amount} />
              <TextInput label="Reference" placeholder="optional" maxLength={255}
                         value={description} onChange={(e) => { edited(); setDescription(e.currentTarget.value) }} />
            </SimpleGrid>
            {manual && (
              <TextInput label="Account number" required inputMode="numeric" autoComplete="off" autoFocus
                         placeholder="e.g. 0123456789" maw={320}
                         value={to} onChange={(e) => { edited(); setTo(e.currentTarget.value) }}
                         error={(missingTo && 'Enter an account number') || errors.toAccountNumber} />
            )}
            {transfer.isError && Object.keys(errors).length === 0 && (
              <Alert color="red" variant="light">{transfer.error.message}</Alert>
            )}
            {transfer.isSuccess && (
              <Alert color="teal" variant="light">
                Sent {money(transfer.data.outgoing.amount, source.currency)} to {sentTo(transfer.data.toAccountNumber)}.
              </Alert>
            )}
            <Group>
              <Button type="submit" loading={transfer.isPending}>Send</Button>
            </Group>
          </Stack>
        </form>
      </Paper>
    </section>
  )
}
