import { ActionIcon, Alert, Badge, Button, Container, Group, Loader, Modal, Paper, Stack, Table, Text, Title, Tooltip } from '@mantine/core'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { api, type Customer, type Payee } from '../api/client'
import { AddPayeeModal } from '../AddPayeeModal'
import { PAYEES_KEY, usePayees } from '../payees'
import { TopBar } from '../TopBar'

/** The people and accounts the customer pays often: add, see and remove them. */
export default function Payees({ me }: { me: Customer }) {
  const payees = usePayees()
  const [adding, setAdding] = useState(false)
  const [removing, setRemoving] = useState<Payee>()

  return (
    <>
      <TopBar me={me} />
      <Container size="md" py="xl">
        <Group justify="space-between" mb="lg">
          <Title order={1} size="h2">Saved payees</Title>
          <Button onClick={() => setAdding(true)}>Add payee</Button>
        </Group>
        <Text c="dimmed" size="sm" mb="md">
          Save the accounts you pay often under a name you'll recognise. They appear first when you send money.
        </Text>

        {payees.isPending && <Loader size="sm" />}
        {payees.isError && <Alert color="red" variant="light">{payees.error.message}</Alert>}
        {payees.data?.length === 0 && (
          <Paper withBorder radius="lg" p="xl">
            <Text c="dimmed" ta="center">No saved payees yet.</Text>
          </Paper>
        )}
        {!!payees.data?.length && (
          <Paper withBorder radius="lg" style={{ overflow: 'hidden' }}>
            <Table verticalSpacing="sm" highlightOnHover>
              <Table.Thead>
                <Table.Tr>
                  <Table.Th>Nickname</Table.Th>
                  <Table.Th>Account number</Table.Th>
                  <Table.Th>Currency</Table.Th>
                  <Table.Th w={60} />
                </Table.Tr>
              </Table.Thead>
              <Table.Tbody>
                {payees.data.map((p) => (
                  <Table.Tr key={p.id}>
                    <Table.Td fw={500}>
                      {p.nickname}
                      {!p.open && <Badge ml="xs" size="xs" variant="outline" color="gray">account closed</Badge>}
                    </Table.Td>
                    <Table.Td ff="monospace">{p.accountNumber}</Table.Td>
                    <Table.Td>{p.currency}</Table.Td>
                    <Table.Td ta="right">
                      <Tooltip label={`Remove ${p.nickname}`}>
                        <ActionIcon variant="subtle" color="red" aria-label={`Remove ${p.nickname}`}
                                    onClick={() => setRemoving(p)}>
                          ✕
                        </ActionIcon>
                      </Tooltip>
                    </Table.Td>
                  </Table.Tr>
                ))}
              </Table.Tbody>
            </Table>
          </Paper>
        )}
      </Container>

      <AddPayeeModal opened={adding} onClose={() => setAdding(false)} />
      <RemovePayeeModal payee={removing} onClose={() => setRemoving(undefined)} />
    </>
  )
}

function RemovePayeeModal({ payee, onClose }: { payee?: Payee; onClose: () => void }) {
  const queryClient = useQueryClient()
  const remove = useMutation({
    mutationFn: async (id: number) => {
      await api.DELETE('/api/payees/{id}', { params: { path: { id } } })
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: PAYEES_KEY })
      close()
    },
  })

  function close() {
    remove.reset()
    onClose()
  }

  return (
    <Modal opened={!!payee} onClose={close} title={<Text fw={600}>Remove payee?</Text>} centered>
      <Stack>
        <Text size="sm">
          <Text span fw={600}>{payee?.nickname}</Text> ({payee?.accountNumber}) will be removed from your saved payees.
          You can still send money to the account by its number.
        </Text>
        {remove.isError && <Alert color="red" variant="light">{remove.error.message}</Alert>}
        <Group justify="flex-end">
          <Button variant="default" onClick={close}>Cancel</Button>
          <Button color="red" loading={remove.isPending} onClick={() => payee && remove.mutate(payee.id)}>Remove</Button>
        </Group>
      </Stack>
    </Modal>
  )
}
