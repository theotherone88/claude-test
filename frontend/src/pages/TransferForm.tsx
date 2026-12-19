import { Alert, Button, Group, Modal, NumberInput, Paper, Select, SimpleGrid, Stack, Table, Text, TextInput, Title } from '@mantine/core'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { type FormEvent, useState } from 'react'
import { api, ApiError, type Account } from '../api/client'
import { money } from '../format'
import { AddPayeeModal } from '../AddPayeeModal'
import { usePayees } from '../payees'

/** Value of the "To" option that switches to typing an account number by hand. */
const MANUAL = 'manual'

const label = (a: Account) => `${a.type.toLowerCase()} · ${a.accountNumber}`

/**
 * Sends money from one of the customer's open accounts to one of their saved payees, another of
 * their own accounts, another customer picked by name, or any account number typed in. Every transfer
 * is confirmed in a dialog first. Payments to others count towards a daily limit; the backend checks
 * that limit, ownership of the source account, the balance and that both accounts use the same currency.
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
  const [overLimit, setOverLimit] = useState(false)
  const [confirming, setConfirming] = useState(false)
  const [savingPayee, setSavingPayee] = useState(false)
  const source = open.find((a) => a.accountNumber === from) ?? open[0]
  const recipients = useQuery({
    queryKey: ['transfers', 'recipients'],
    queryFn: async () => (await api.GET('/api/transfers/recipients')).data!,
  })
  const payees = usePayees()
  const currency = source?.currency ?? 'EUR'
  const limit = useQuery({
    queryKey: ['transfers', 'limit', currency],
    queryFn: async () => (await api.GET('/api/transfers/limit', { params: { query: { currency } } })).data!,
    enabled: !!source,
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
      setConfirming(false)
      setTo('')
      setManual(false)
      setAmount('')
      setDescription('')
      // balances, statements and today's allowance changed
      queryClient.invalidateQueries({ queryKey: ['customers', customerId, 'accounts'] })
      queryClient.invalidateQueries({ queryKey: ['accounts'] })
      queryClient.invalidateQueries({ queryKey: ['transfers', 'limit'] })
    },
  })

  if (!source) return null

  const errors = transfer.error instanceof ApiError ? transfer.error.problem.errors ?? {} : {}
  const isOwn = (n: string) => accounts.some((a) => a.accountNumber === n)
  // only accounts in the source's currency: the backend refuses the others anyway
  const ownTargets = open.filter((a) => a.accountNumber !== source.accountNumber && a.currency === source.currency)
  const savedTargets = payees.data?.filter((p) => p.open && p.currency === source.currency && !isOwn(p.accountNumber)) ?? []
  const saved = new Set(payees.data?.map((p) => p.accountNumber))
  // a saved payee is listed once, under its nickname, not again under the owner's name
  const others = recipients.data?.filter((r) => r.currency === source.currency && !saved.has(r.accountNumber)) ?? []
  const toOptions = [
    ...(savedTargets.length ? [{
      group: 'Saved payees',
      items: savedTargets.map((p) => ({ value: p.accountNumber, label: `${p.nickname} · ${p.accountNumber}` })),
    }] : []),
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

  /** Who an account number belongs to, as far as this customer knows: payee nickname, own account or name. */
  function recipientName(n: string) {
    const payee = payees.data?.find((p) => p.accountNumber === n)
    if (payee) return payee.nickname
    const own = accounts.find((a) => a.accountNumber === n)
    if (own) return `your ${own.type.toLowerCase()} account`
    const r = recipients.data?.find((x) => x.accountNumber === n)
    return r ? `${r.firstName} ${r.lastName}` : `account ${n}`
  }

  const target = to.trim()
  const toOthers = target !== '' && !isOwn(target)
  const remaining = limit.data?.remainingToday

  /** Any edit after a transfer clears its "Sent" message and old errors. */
  function edited() {
    if (transfer.isSuccess || transfer.isError) transfer.reset()
    setOverLimit(false)
  }

  function pick(value: string | null) {
    edited()
    setMissingTo(false)
    setManual(value === MANUAL)
    setTo(value === MANUAL || value === null ? '' : value)
  }

  /** Checks what can be checked here, then asks for confirmation; nothing is sent yet. */
  function submit(e: FormEvent) {
    e.preventDefault()
    // Mantine's Select is not a native select, so the browser does not check "required" for it
    if (!target) {
      setMissingTo(true)
      return
    }
    if (toOthers && remaining !== undefined && Number(amount) > remaining) {
      setOverLimit(true)
      return
    }
    transfer.reset()
    setConfirming(true)
  }

  const sent = transfer.data
  const canSavePayee = sent && !isOwn(sent.toAccountNumber) && !saved.has(sent.toAccountNumber)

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
                           value={amount} onChange={(v) => { edited(); setAmount(v) }}
                           description={toOthers && remaining !== undefined
                             ? `${money(remaining, currency)} left today for payments to others` : undefined}
                           error={(overLimit && remaining !== undefined
                             && `More than today's remaining limit of ${money(remaining, currency)}`) || errors.amount} />
              <TextInput label="Reference" placeholder="optional" maxLength={255}
                         value={description} onChange={(e) => { edited(); setDescription(e.currentTarget.value) }} />
            </SimpleGrid>
            {manual && (
              <TextInput label="Account number" required inputMode="numeric" autoComplete="off" autoFocus
                         placeholder="e.g. 0123456789" maw={320}
                         value={to} onChange={(e) => { edited(); setTo(e.currentTarget.value) }}
                         error={(missingTo && 'Enter an account number') || errors.toAccountNumber} />
            )}
            {transfer.isSuccess && sent && (
              <Alert color="teal" variant="light">
                <Group justify="space-between" gap="xs">
                  <span>
                    Sent {money(sent.outgoing.amount, source.currency)} to {recipientName(sent.toAccountNumber)}
                    {' '}({sent.toAccountNumber}).
                  </span>
                  {canSavePayee && (
                    <Button size="compact-sm" variant="light" onClick={() => setSavingPayee(true)}>Save as payee</Button>
                  )}
                </Group>
              </Alert>
            )}
            <Group>
              <Button type="submit">Review transfer</Button>
              {limit.data && (
                <Text size="xs" c="dimmed">
                  Daily limit for payments to others: {money(limit.data.dailyLimit, currency)}
                </Text>
              )}
            </Group>
          </Stack>
        </form>
      </Paper>

      <Modal opened={confirming} onClose={() => !transfer.isPending && setConfirming(false)} centered
             title={<Text fw={600}>Confirm transfer</Text>}>
        <Stack>
          <Text size="lg" fw={600}>
            Send {money(Number(amount) || 0, currency)} to {recipientName(target)}?
          </Text>
          <Table withRowBorders={false} verticalSpacing={4} fz="sm">
            <Table.Tbody>
              <Table.Tr><Table.Td c="dimmed" w={110}>From</Table.Td><Table.Td>{label(source)}</Table.Td></Table.Tr>
              <Table.Tr><Table.Td c="dimmed">To</Table.Td><Table.Td>{recipientName(target)} · <Text span ff="monospace" inherit>{target}</Text></Table.Td></Table.Tr>
              <Table.Tr><Table.Td c="dimmed">Amount</Table.Td><Table.Td>{money(Number(amount) || 0, currency)}</Table.Td></Table.Tr>
              {description.trim() && (
                <Table.Tr><Table.Td c="dimmed">Reference</Table.Td><Table.Td>{description.trim()}</Table.Td></Table.Tr>
              )}
            </Table.Tbody>
          </Table>
          {/* field errors (e.g. unknown account) belong in the form, so close the dialog for those */}
          {transfer.isError && (
            <Alert color="red" variant="light">
              {Object.keys(errors).length ? Object.values(errors).join(' ') : transfer.error.message}
            </Alert>
          )}
          <Group justify="flex-end">
            <Button variant="default" onClick={() => setConfirming(false)} disabled={transfer.isPending}>Cancel</Button>
            <Button loading={transfer.isPending} onClick={() => transfer.mutate()}>
              Send {money(Number(amount) || 0, currency)}
            </Button>
          </Group>
        </Stack>
      </Modal>

      {sent && (
        <AddPayeeModal opened={savingPayee} onClose={() => setSavingPayee(false)} accountNumber={sent.toAccountNumber} />
      )}
    </section>
  )
}
