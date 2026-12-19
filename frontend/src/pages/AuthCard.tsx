import { Anchor, Box, Center, Paper, Stack, Text, Title } from '@mantine/core'
import type { FormEvent, ReactNode } from 'react'
import { Brand } from '../brand'

/** A photo behind the card, with a credit for its photographer. */
export type Backdrop = { src: string; credit: string; creditUrl: string }

/** The centred card that the login and sign-up forms sit in, optionally over a full-width photo. */
export function AuthCard({ title, onSubmit, backdrop, children }: {
  title: string
  onSubmit: (e: FormEvent) => void
  backdrop?: Backdrop
  children: ReactNode
}) {
  return (
    <Center p="md" pos="relative"
            style={{
              flex: 1,
              ...(backdrop && {
                // darkened, so the card and its text stay readable over any part of the photo
                backgroundImage: `linear-gradient(rgba(10, 14, 20, 0.45), rgba(10, 14, 20, 0.45)), url(${backdrop.src})`,
                backgroundSize: 'cover',
                backgroundPosition: 'center',
              }),
            }}>
      <Paper withBorder shadow="sm" radius="lg" p="xl" w="100%" maw={420}
             style={backdrop && {
               // slightly see-through and blurred over the photo
               background: 'color-mix(in srgb, var(--mantine-color-body) 88%, transparent)',
               backdropFilter: 'blur(8px)',
               boxShadow: '0 12px 40px rgba(0, 0, 0, 0.35)',
             }}>
        <form onSubmit={onSubmit}>
          <Stack gap="md">
            <Brand size={40} />
            <Title order={2}>{title}</Title>
            {children}
          </Stack>
        </form>
      </Paper>
      {backdrop && (
        <Box pos="absolute" bottom={8} right={12}>
          <Text size="xs" c="rgba(255, 255, 255, 0.75)">
            Photo: <Anchor href={backdrop.creditUrl} target="_blank" rel="noreferrer" inherit c="inherit" underline="always">
              {backdrop.credit}
            </Anchor> on Unsplash
          </Text>
        </Box>
      )}
    </Center>
  )
}
