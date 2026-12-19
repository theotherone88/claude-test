import { Alert, Button, Group, Modal, Paper, SegmentedControl, Select, Stack, Text, UnstyledButton } from '@mantine/core'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { type FormEvent, useState } from 'react'
import { api, type Account } from '../api/client'
import { money } from '../format'

type AccountType = Account['type']

/** Currencies offered when opening an account. Transfers only work between accounts in the same currency. */
const CURRENCIES = ['EUR', 'USD', 'GBP', 'CHF']

/** The last card in the account grid: opens a small dialog for opening an account. */
export function OpenAccountCard({ customerId, onOpened }: {
  customerId: number
  onOpened: (account: Account) => void
}) {
  const queryClient = useQueryClient()
  const [editing, setEditing] = useState(false)
  const [type, setType] = useState<AccountType>('CHECKING')
  const [currency, setCurrency] = useState('EUR')

  const open = useMutation({
    mutationFn: async () =>
      (await api.POST('/api/customers/{id}/accounts', {
        params: { path: { id: customerId } },
        body: { type, currency },
      })).data!,
    onSuccess: async (account) => {
      await queryClient.invalidateQueries({ queryKey: ['customers', customerId, 'accounts'] })
      setEditing(false)
      onOpened(account)
    },
  })

  function cancel() {
    setEditing(false)
    open.reset()
  }

  function submit(e: FormEvent) {
    e.preventDefault()
    open.mutate()
  }

  return (
    <>
      <UnstyledButton onClick={() => setEditing(true)} h="100%" className="open-account">
        {/* colours live in index.css (.open-account) because inline styles cannot react to hover */}
        <Paper h="100%" mih={92} p="md" radius="lg"
               style={{ display: 'grid', placeContent: 'center', textAlign: 'center' }}>
          <Text fz={24} lh={1}>+</Text>
          <Text size="sm">Open an account</Text>
        </Paper>
      </UnstyledButton>

      <Modal opened={editing} onClose={cancel} title={<Text fw={600}>Open an account</Text>} centered>
        <form onSubmit={submit}>
          <Stack>
            <div>
              <Text size="sm" fw={500} mb={4}>Type</Text>
              <SegmentedControl fullWidth value={type} onChange={(v) => setType(v as AccountType)}
                                data={[{ value: 'CHECKING', label: 'Checking' }, { value: 'SAVINGS', label: 'Savings' }]} />
            </div>
            <Select label="Currency" data={CURRENCIES} value={currency} allowDeselect={false}
                    onChange={(v) => v && setCurrency(v)}
                    description="Transfers only work between accounts in the same currency." />
            {open.isError && <Alert color="red" variant="light">{open.error.message}</Alert>}
            <Group justify="flex-end">
              <Button variant="default" onClick={cancel}>Cancel</Button>
              <Button type="submit" loading={open.isPending}>Open account</Button>
            </Group>
          </Stack>
        </form>
      </Modal>
    </>
  )
}

/**
 * Closing an account. Only possible at a zero balance (the backend enforces this too), and final:
 * there is no reopening, but the history stays and still shows on statements.
 */
export function CloseAccount({ customerId, account }: { customerId: number; account: Account }) {
  const queryClient = useQueryClient()
  const [confirming, setConfirming] = useState(false)
  const close = useMutation({
    mutationFn: async () =>
      (await api.DELETE('/api/accounts/{accountNumber}', {
        params: { path: { accountNumber: account.accountNumber } },
      })).data!,
    onSuccess: () => {
      setConfirming(false)
      queryClient.invalidateQueries({ queryKey: ['customers', customerId, 'accounts'] })
      // a closed account can no longer receive transfers
      queryClient.invalidateQueries({ queryKey: ['transfers', 'recipients'] })
    },
  })

  if (account.balance !== 0) {
    return (
      <Text size="sm" c="dimmed" mt="sm">
        To close this account, first move its {money(account.balance, account.currency)} to another account.
      </Text>
    )
  }

  function cancel() {
    setConfirming(false)
    close.reset()
  }

  return (
    <>
      <Button variant="subtle" color="red" size="compact-sm" mt="sm" onClick={() => setConfirming(true)}>
        Close this account
      </Button>
      <Modal opened={confirming} onClose={cancel} title={<Text fw={600}>Close this account?</Text>} centered>
        <Stack>
          <Text size="sm">
            <Text span fw={600}>{account.type.toLowerCase()} · {account.accountNumber}</Text> will be closed.
            It can't be reopened; its history is kept and still appears on statements.
          </Text>
          {close.isError && <Alert color="red" variant="light">{close.error.message}</Alert>}
          <Group justify="flex-end">
            <Button variant="default" onClick={cancel}>Cancel</Button>
            <Button color="red" loading={close.isPending} onClick={() => close.mutate()}>Close account</Button>
          </Group>
        </Stack>
      </Modal>
    </>
  )
}
