import { Alert, Badge, Box, Button, Container, Group, Loader, Modal, Paper, SimpleGrid, Stack, Text, Title } from '@mantine/core'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { api, type Card } from '../api/client'
import { date } from '../format'

const CARDS_KEY = ['cards'] as const

type Action = 'freeze' | 'unfreeze' | 'report-lost' | 'replacement'

/** The customer's debit cards: see them, freeze and unfreeze them, report them lost and order new ones. */
export default function Cards() {
  const cards = useQuery({
    queryKey: CARDS_KEY,
    queryFn: async () => (await api.GET('/api/cards')).data!,
  })
  const [confirming, setConfirming] = useState<{ card: Card; action: 'report-lost' | 'replacement' }>()
  const [ordered, setOrdered] = useState<Card>()

  const usable = cards.data?.filter((c) => c.status === 'ACTIVE' || c.status === 'FROZEN') ?? []
  const blocked = cards.data?.filter((c) => c.status === 'LOST' || c.status === 'CANCELLED') ?? []

  return (
    <>
      <Container size="md" py={{ base: 'lg', sm: 'xl' }}>
        <Title order={1} size="h2" mb="xs">Cards</Title>
        <Text c="dimmed" size="sm" mb="lg">
          Every checking account comes with a debit card. Freeze a card you've misplaced; if it's gone for good,
          report it lost and order a new one.
        </Text>

        {ordered && (
          <Alert color="teal" variant="light" mb="lg" withCloseButton onClose={() => setOrdered(undefined)}>
            Your new card ending in {ordered.last4} is on its way. It's ready to use as soon as it arrives.
          </Alert>
        )}
        {cards.isPending && <Loader size="sm" />}
        {cards.isError && <Alert color="red" variant="light">{cards.error.message}</Alert>}
        {cards.data?.length === 0 && (
          <Paper withBorder radius="lg" p="xl">
            <Text c="dimmed" ta="center">You have no cards yet. Open a checking account to get one.</Text>
          </Paper>
        )}

        {usable.length > 0 && (
          <SimpleGrid cols={{ base: 1, sm: 2 }} spacing="lg">
            {usable.map((c) => (
              <CardTile key={c.id} card={c} onConfirm={(action) => setConfirming({ card: c, action })} />
            ))}
          </SimpleGrid>
        )}

        {blocked.length > 0 && (
          <>
            <Title order={2} size="h4" mt="xl" mb="md">Lost and cancelled</Title>
            <SimpleGrid cols={{ base: 1, sm: 2 }} spacing="lg">
              {blocked.map((c) => (
                <CardTile key={c.id} card={c} replacement={cards.data!.find((n) => n.replacesLast4 === c.last4
                            && n.accountNumber === c.accountNumber && n.issuedAt > c.issuedAt)}
                          onConfirm={(action) => setConfirming({ card: c, action })} />
              ))}
            </SimpleGrid>
          </>
        )}
      </Container>

      <ConfirmModal confirming={confirming} onClose={() => setConfirming(undefined)}
                    onOrdered={(c) => setOrdered(c)} />
    </>
  )
}

function useCardAction() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async ({ id, action }: { id: number; action: Action }) => {
      const path = {
        'freeze': '/api/cards/{id}/freeze',
        'unfreeze': '/api/cards/{id}/unfreeze',
        'report-lost': '/api/cards/{id}/report-lost',
        'replacement': '/api/cards/{id}/replacement',
      } as const
      return (await api.POST(path[action], { params: { path: { id } } })).data!
    },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: CARDS_KEY }),
  })
}

const STATUS: Record<Card['status'], { label: string; color: string }> = {
  ACTIVE: { label: 'Active', color: 'teal' },
  FROZEN: { label: 'Frozen', color: 'blue' },
  LOST: { label: 'Lost', color: 'red' },
  CANCELLED: { label: 'Cancelled', color: 'gray' },
}

function CardTile({ card: c, replacement, onConfirm }: {
  card: Card
  /** For a lost card, the card ordered in its place, if any. */
  replacement?: Card
  onConfirm: (action: 'report-lost' | 'replacement') => void
}) {
  const toggle = useCardAction()
  const usable = c.status === 'ACTIVE' || c.status === 'FROZEN'
  const expiry = `${String(c.expiryMonth).padStart(2, '0')}/${String(c.expiryYear).slice(-2)}`

  return (
    <Stack gap="sm">
      <CardFace card={c} expiry={expiry} />
      <Group justify="space-between" align="center" wrap="nowrap">
        <Box style={{ minWidth: 0 }}>
          <Group gap="xs">
            <Badge color={STATUS[c.status].color} variant="light">{STATUS[c.status].label}</Badge>
            {c.replacesLast4 && <Text size="xs" c="dimmed">replaces ·{c.replacesLast4}</Text>}
          </Group>
          <Text size="xs" c="dimmed" mt={4}>
            {c.status === 'LOST' && c.lostAt ? `Reported lost on ${date(c.lostAt)}`
              : c.status === 'CANCELLED' ? 'Its account was closed'
              : `Checking ${c.accountNumber}`}
          </Text>
        </Box>
      </Group>

      {toggle.isError && <Alert color="red" variant="light">{toggle.error.message}</Alert>}
      {usable && (
        <Group gap="xs">
          <Button size="xs" variant="default" loading={toggle.isPending}
                  onClick={() => toggle.mutate({ id: c.id, action: c.status === 'FROZEN' ? 'unfreeze' : 'freeze' })}>
            {c.status === 'FROZEN' ? 'Unfreeze' : 'Freeze'}
          </Button>
          <Button size="xs" variant="subtle" color="red" onClick={() => onConfirm('report-lost')}>Report lost</Button>
        </Group>
      )}
      {c.canOrderReplacement && (
        <Group gap="xs">
          <Button size="xs" onClick={() => onConfirm('replacement')}>Order new card</Button>
        </Group>
      )}
      {c.status === 'LOST' && !c.canOrderReplacement && (
        <Text size="xs" c="dimmed">
          {replacement ? `Replaced by the card ending in ${replacement.last4}.` : 'Its account is closed, so it cannot be replaced.'}
        </Text>
      )}
    </Stack>
  )
}

/** The card itself, drawn as a plastic card: greyed out when it can't be used. */
function CardFace({ card: c, expiry }: { card: Card; expiry: string }) {
  const blocked = c.status === 'LOST' || c.status === 'CANCELLED'
  return (
    <Paper radius="lg" p="lg" aria-label={`Card ending in ${c.last4}, ${STATUS[c.status].label.toLowerCase()}`}
           style={{
             position: 'relative',
             aspectRatio: '1.586',   // the shape of a real bank card
             color: 'white',
             background: blocked
               ? 'linear-gradient(135deg, var(--mantine-color-gray-6), var(--mantine-color-gray-8))'
               : 'linear-gradient(135deg, var(--mantine-color-indigo-7), var(--mantine-color-violet-9))',
             filter: c.status === 'FROZEN' ? 'saturate(0.35)' : undefined,
             opacity: blocked ? 0.75 : 1,
             overflow: 'hidden',
             display: 'flex',
             flexDirection: 'column',
             justifyContent: 'space-between',
           }}>
      <Group justify="space-between" align="flex-start">
        <Text fw={700} size="sm" style={{ letterSpacing: 0.5 }}>Debit</Text>
        {c.status === 'FROZEN' && <Badge color="blue" variant="white" size="sm">❄ Frozen</Badge>}
        {blocked && <Badge color="dark" variant="white" size="sm">{STATUS[c.status].label}</Badge>}
      </Group>
      {/* the chip */}
      <Box w={40} h={30} style={{ borderRadius: 6, background: 'linear-gradient(135deg, #e9d48a, #b8973e)' }} />
      <Text ff="monospace" size="lg" fw={600} style={{ letterSpacing: 2 }}>•••• •••• •••• {c.last4}</Text>
      <Group justify="space-between" align="flex-end">
        <Box>
          <Text size="xs" opacity={0.7}>Cardholder</Text>
          <Text size="sm" fw={600} tt="uppercase" truncate>{c.cardholderName}</Text>
        </Box>
        <Box ta="right">
          <Text size="xs" opacity={0.7}>Valid thru</Text>
          <Text size="sm" fw={600} ff="monospace">{expiry}</Text>
        </Box>
      </Group>
    </Paper>
  )
}

function ConfirmModal({ confirming, onClose, onOrdered }: {
  confirming?: { card: Card; action: 'report-lost' | 'replacement' }
  onClose: () => void
  onOrdered: (card: Card) => void
}) {
  const mutation = useCardAction()
  const card = confirming?.card
  const lost = confirming?.action === 'report-lost'

  function close() {
    mutation.reset()
    onClose()
  }

  function confirm() {
    if (!confirming) return
    mutation.mutate({ id: confirming.card.id, action: confirming.action }, {
      onSuccess: (result) => {
        if (confirming.action === 'replacement') onOrdered(result)
        close()
      },
    })
  }

  return (
    <Modal opened={!!confirming} onClose={close} centered
           title={<Text fw={600}>{lost ? 'Report card lost?' : 'Order a new card?'}</Text>}>
      <Stack>
        {lost ? (
          <Text size="sm">
            The card ending in <Text span fw={600}>{card?.last4}</Text> will be blocked for good. This can't be undone,
            even if you find it again. You can order a new card straight afterwards.
            {card?.status === 'ACTIVE' && ' If you only misplaced it, freeze it instead.'}
          </Text>
        ) : (
          <Text size="sm">
            We'll send a new debit card for checking account {card?.accountNumber} to the address in your profile.
            It gets a new number; the lost card ending in {card?.last4} stays blocked.
          </Text>
        )}
        {mutation.isError && <Alert color="red" variant="light">{mutation.error.message}</Alert>}
        <Group justify="flex-end">
          <Button variant="default" onClick={close}>Cancel</Button>
          <Button color={lost ? 'red' : undefined} loading={mutation.isPending} onClick={confirm}>
            {lost ? 'Report lost' : 'Order new card'}
          </Button>
        </Group>
      </Stack>
    </Modal>
  )
}
