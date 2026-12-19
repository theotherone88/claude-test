import { Alert, Button, Container, Fieldset, Group, Paper, SimpleGrid, Stack, Text, TextInput, Title } from '@mantine/core'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { type FormEvent, useState } from 'react'
import { api, ApiError, type Customer } from '../api/client'
import { TopBar } from '../TopBar'
import { LoginDetails } from './LoginDetails'

type Fields = {
  firstName: string
  lastName: string
  street: string
  postalCode: string
  city: string
  country: string
  occupation: string
}

/** Section titles in bold, as headings for their group of fields. */
const LEGEND = { legend: { fontWeight: 600, marginBottom: 'var(--mantine-spacing-xs)' } }

function fieldsOf(me: Customer): Fields {
  return {
    firstName: me.firstName,
    lastName: me.lastName,
    street: me.street ?? '',
    postalCode: me.postalCode ?? '',
    city: me.city ?? '',
    country: me.country ?? '',
    occupation: me.occupation ?? '',
  }
}

/** The logged-in customer's own details: name, postal address and occupation. */
export default function Profile({ me }: { me: Customer }) {
  const queryClient = useQueryClient()
  const [form, setForm] = useState<Fields>(() => fieldsOf(me))
  const changed = JSON.stringify(form) !== JSON.stringify(fieldsOf(me))

  const save = useMutation({
    mutationFn: async () =>
      (await api.PUT('/api/customers/{id}', {
        params: { path: { id: me.id } },
        // the email is the login name and is not changed here; PUT needs it all the same
        body: { ...form, email: me.email },
      })).data!,
    onSuccess: (updated) => {
      queryClient.setQueryData(['me'], updated) // top bar and this form show the saved values
      setForm(fieldsOf(updated))
    },
  })
  const errors = save.error instanceof ApiError ? save.error.problem.errors ?? {} : {}

  /** Props shared by every field: its value, change handler and server-side error. */
  function bind(name: keyof Fields) {
    return {
      value: form[name],
      error: errors[name],
      onChange: (e: React.ChangeEvent<HTMLInputElement>) => {
        setForm({ ...form, [name]: e.currentTarget.value })
        if (save.isSuccess) save.reset()
      },
    }
  }

  function submit(e: FormEvent) {
    e.preventDefault()
    save.mutate()
  }

  return (
    <>
      <TopBar me={me} />
      <Container size="sm" py="xl">
        <Title order={1} size="h2" mb="lg">Your profile</Title>
        <Paper withBorder radius="lg" p="xl">
          <form onSubmit={submit}>
            <Stack gap="lg">
              <Fieldset legend="Name" variant="unstyled" styles={LEGEND}>
                <SimpleGrid cols={{ base: 1, xs: 2 }}>
                  <TextInput label="First name" required maxLength={100} autoComplete="given-name" {...bind('firstName')} />
                  <TextInput label="Last name" required maxLength={100} autoComplete="family-name" {...bind('lastName')} />
                </SimpleGrid>
                <Text size="sm" c="dimmed" mt="sm">
                  Email (your login): <Text span fw={600} c="var(--mantine-color-text)">{me.email}</Text>
                </Text>
              </Fieldset>

              <Fieldset legend="Address" variant="unstyled" styles={LEGEND}>
                <Stack gap="sm">
                  <TextInput label="Street and number" maxLength={200} autoComplete="street-address" {...bind('street')} />
                  <SimpleGrid cols={{ base: 1, xs: 2 }}>
                    <TextInput label="Postal code" maxLength={20} autoComplete="postal-code" {...bind('postalCode')} />
                    <TextInput label="City" maxLength={100} autoComplete="address-level2" {...bind('city')} />
                  </SimpleGrid>
                  <TextInput label="Country" maxLength={100} autoComplete="country-name" {...bind('country')} />
                </Stack>
              </Fieldset>

              <Fieldset legend="Work" variant="unstyled" styles={LEGEND}>
                <TextInput label="Occupation" maxLength={100} autoComplete="organization-title" {...bind('occupation')} />
              </Fieldset>

              {/* field errors show next to their field; anything else (e.g. session expired) here */}
              {save.isError && Object.keys(errors).length === 0 && (
                <Alert color="red" variant="light">{save.error.message}</Alert>
              )}

              <Group>
                <Button type="submit" loading={save.isPending} disabled={!changed}>Save changes</Button>
                {changed && !save.isPending && (
                  <Button variant="subtle" color="gray" onClick={() => { setForm(fieldsOf(me)); save.reset() }}>
                    Undo changes
                  </Button>
                )}
                {save.isSuccess && !changed && <Text c="teal" size="sm" fw={500}>Saved.</Text>}
              </Group>
            </Stack>
          </form>
        </Paper>
        <LoginDetails me={me} />
      </Container>
    </>
  )
}
