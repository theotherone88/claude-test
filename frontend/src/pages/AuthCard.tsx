import { Center, Paper, Stack, Title } from '@mantine/core'
import type { FormEvent, ReactNode } from 'react'
import { Brand } from '../brand'

/** The centred card that the login and sign-up forms sit in. */
export function AuthCard({ title, onSubmit, children }: {
  title: string
  onSubmit: (e: FormEvent) => void
  children: ReactNode
}) {
  return (
    <Center p="md" style={{ flex: 1 }}>
      <Paper withBorder shadow="sm" radius="lg" p="xl" w="100%" maw={420}>
        <form onSubmit={onSubmit}>
          <Stack gap="md">
            <Brand size={40} />
            <Title order={2}>{title}</Title>
            {children}
          </Stack>
        </form>
      </Paper>
    </Center>
  )
}
