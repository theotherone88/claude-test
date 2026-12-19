import { Alert, Button, Group, Modal, Stack, Text, TextInput } from '@mantine/core'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { type FormEvent, useState } from 'react'
import { api, ApiError, type Payee } from './api/client'
import { PAYEES_KEY } from './payees'

/**
 * A dialog for saving a payee: a nickname and an account number. Opens with {@code accountNumber}
 * filled in (and fixed) when saving someone just paid.
 */
export function AddPayeeModal({ opened, onClose, accountNumber: fixedNumber, onSaved }: {
  opened: boolean
  onClose: () => void
  accountNumber?: string
  onSaved?: (payee: Payee) => void
}) {
  const queryClient = useQueryClient()
  const [nickname, setNickname] = useState('')
  const [number, setNumber] = useState('')
  const accountNumber = fixedNumber ?? number

  const save = useMutation({
    mutationFn: async () =>
      (await api.POST('/api/payees', { body: { nickname: nickname.trim(), accountNumber: accountNumber.trim() } })).data!,
    onSuccess: (payee) => {
      queryClient.invalidateQueries({ queryKey: PAYEES_KEY })
      close()
      onSaved?.(payee)
    },
  })
  const errors = save.error instanceof ApiError ? save.error.problem.errors ?? {} : {}

  function close() {
    setNickname('')
    setNumber('')
    save.reset()
    onClose()
  }

  function submit(e: FormEvent) {
    e.preventDefault()
    save.mutate()
  }

  return (
    <Modal opened={opened} onClose={close} title={<Text fw={600}>Save a payee</Text>} centered>
      <form onSubmit={submit}>
        <Stack>
          <TextInput label="Nickname" placeholder="e.g. Landlord, Mum" required maxLength={100} data-autofocus
                     value={nickname} onChange={(e) => setNickname(e.currentTarget.value)} error={errors.nickname} />
          {fixedNumber
            ? <Text size="sm">Account number <Text span ff="monospace" fw={600}>{fixedNumber}</Text></Text>
            : <TextInput label="Account number" required maxLength={34} inputMode="numeric" autoComplete="off"
                         placeholder="e.g. 0123456789" value={number} onChange={(e) => setNumber(e.currentTarget.value)}
                         error={errors.accountNumber} />}
          {save.isError && Object.keys(errors).length === 0 && (
            <Alert color="red" variant="light">{save.error.message}</Alert>
          )}
          <Group justify="flex-end">
            <Button variant="default" onClick={close}>Cancel</Button>
            <Button type="submit" loading={save.isPending}>Save payee</Button>
          </Group>
        </Stack>
      </form>
    </Modal>
  )
}
