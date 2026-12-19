import { Alert, Anchor, Button, Group, Paper, PasswordInput, SimpleGrid, Stack, Text, TextInput, Title } from '@mantine/core'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { type FormEvent, useState } from 'react'
import { Link } from 'react-router'
import { api, ApiError, type Customer } from '../api/client'
import { DownloadMyData } from '../DownloadMyData'

/** Changing the login email and the password. Both need the current password. */
export function LoginDetails({ me }: { me: Customer }) {
  return (
    <Stack gap="lg" mt="xl">
      <Title order={2} size="h3">Login details</Title>
      <ChangeEmail me={me} />
      <ChangePassword />
      <Paper withBorder radius="lg" p="xl">
        <Stack gap="sm">
          <Text fw={600}>Your data</Text>
          <Text size="sm" c="dimmed">
            Download everything we store about you as a JSON file. See the{' '}
            <Anchor component={Link} to="/privacy" inherit>privacy policy</Anchor> for how we use it.
          </Text>
          <Group><DownloadMyData /></Group>
        </Stack>
      </Paper>
    </Stack>
  )
}

function ChangeEmail({ me }: { me: Customer }) {
  const queryClient = useQueryClient()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const change = useMutation({
    mutationFn: async () => (await api.PUT('/api/me/email', { body: { email: email.trim(), currentPassword: password } })).data!,
    onSuccess: (updated) => {
      queryClient.setQueryData(['me'], updated) // top bar and profile show the new email at once
      setEmail('')
      setPassword('')
    },
  })
  const errors = change.error instanceof ApiError ? change.error.problem.errors ?? {} : {}

  function submit(e: FormEvent) {
    e.preventDefault()
    change.mutate()
  }

  function edited() {
    if (change.isSuccess || change.isError) change.reset()
  }

  return (
    <Paper withBorder radius="lg" p="xl">
      <form onSubmit={submit}>
        <Stack>
          <div>
            <Text fw={600}>Email</Text>
            <Text size="sm" c="dimmed">
              You log in with <Text span fw={600} c="var(--mantine-color-text)">{me.email}</Text>. A new email is used from your next login.
            </Text>
          </div>
          <SimpleGrid cols={{ base: 1, xs: 2 }}>
            <TextInput label="New email" type="email" required autoComplete="email" maxLength={255}
                       value={email} onChange={(e) => { edited(); setEmail(e.currentTarget.value) }} error={errors.email} />
            <PasswordInput label="Current password" required autoComplete="current-password"
                           value={password} onChange={(e) => { edited(); setPassword(e.currentTarget.value) }}
                           error={errors.currentPassword} />
          </SimpleGrid>
          {change.isError && Object.keys(errors).length === 0 && (
            <Alert color="red" variant="light">{change.error.message}</Alert>
          )}
          <Group>
            <Button type="submit" loading={change.isPending}>Change email</Button>
            {change.isSuccess && <Text c="teal" size="sm" fw={500}>Email changed to {change.data.email}.</Text>}
          </Group>
        </Stack>
      </form>
    </Paper>
  )
}

function ChangePassword() {
  const [current, setCurrent] = useState('')
  const [next, setNext] = useState('')
  const [repeat, setRepeat] = useState('')
  const change = useMutation({
    mutationFn: async () => {
      await api.PUT('/api/me/password', { body: { currentPassword: current, newPassword: next } })
    },
    onSuccess: () => {
      setCurrent('')
      setNext('')
      setRepeat('')
    },
  })
  const errors = change.error instanceof ApiError ? change.error.problem.errors ?? {} : {}
  const mismatch = repeat !== '' && repeat !== next

  function submit(e: FormEvent) {
    e.preventDefault()
    if (next !== repeat) return
    change.mutate()
  }

  function edited() {
    if (change.isSuccess || change.isError) change.reset()
  }

  return (
    <Paper withBorder radius="lg" p="xl">
      <form onSubmit={submit}>
        <Stack>
          <Text fw={600}>Password</Text>
          <PasswordInput label="Current password" required autoComplete="current-password" maw={360}
                         value={current} onChange={(e) => { edited(); setCurrent(e.currentTarget.value) }}
                         error={errors.currentPassword} />
          <SimpleGrid cols={{ base: 1, xs: 2 }}>
            <PasswordInput label="New password" description="At least 12 characters" required
                           autoComplete="new-password" minLength={12} maxLength={72}
                           value={next} onChange={(e) => { edited(); setNext(e.currentTarget.value) }}
                           error={errors.newPassword} />
            <PasswordInput label="Repeat new password" required autoComplete="new-password" maxLength={72}
                           description="To catch typos"
                           value={repeat} onChange={(e) => { edited(); setRepeat(e.currentTarget.value) }}
                           error={mismatch && 'Does not match the new password'} />
          </SimpleGrid>
          {change.isError && Object.keys(errors).length === 0 && (
            <Alert color="red" variant="light">{change.error.message}</Alert>
          )}
          <Group>
            <Button type="submit" loading={change.isPending} disabled={mismatch}>Change password</Button>
            {change.isSuccess && <Text c="teal" size="sm" fw={500}>Password changed.</Text>}
          </Group>
        </Stack>
      </form>
    </Paper>
  )
}
