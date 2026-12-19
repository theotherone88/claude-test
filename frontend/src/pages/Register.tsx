import { Alert, Anchor, Button, PasswordInput, SimpleGrid, Text, TextInput } from '@mantine/core'
import { useMutation } from '@tanstack/react-query'
import { type FormEvent, useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { api, ApiError } from '../api/client'
import { AuthCard } from './AuthCard'
import { AUTH_BACKDROP } from './authBackdrop'

type Form = { firstName: string; lastName: string; email: string; password: string }

export default function Register() {
  const navigate = useNavigate()
  const [form, setForm] = useState<Form>({ firstName: '', lastName: '', email: '', password: '' })
  const register = useMutation({
    mutationFn: async (body: Form) => (await api.POST('/api/auth/register', { body })).data!,
    // registering does not log in, so hand over to the login page with the email filled in
    onSuccess: () => navigate('/login', { state: { registered: true, email: form.email } }),
  })
  const errors = register.error instanceof ApiError ? register.error.problem.errors ?? {} : {}

  function set(name: keyof Form) {
    return (e: React.ChangeEvent<HTMLInputElement>) => setForm({ ...form, [name]: e.currentTarget.value })
  }

  function submit(e: FormEvent) {
    e.preventDefault()
    register.mutate(form)
  }

  return (
    <AuthCard title="Create an account" onSubmit={submit} backdrop={AUTH_BACKDROP}>
      <SimpleGrid cols={{ base: 1, xs: 2 }}>
        <TextInput label="First name" autoComplete="given-name" required maxLength={100}
                   value={form.firstName} onChange={set('firstName')} error={errors.firstName} />
        <TextInput label="Last name" autoComplete="family-name" required maxLength={100}
                   value={form.lastName} onChange={set('lastName')} error={errors.lastName} />
      </SimpleGrid>
      <TextInput label="Email" type="email" autoComplete="email" required
                 value={form.email} onChange={set('email')} error={errors.email} />
      <PasswordInput label="Password" description="At least 12 characters" autoComplete="new-password"
                     required minLength={12} maxLength={72}
                     value={form.password} onChange={set('password')} error={errors.password} />
      {register.isError && Object.keys(errors).length === 0 && (
        <Alert color="red" variant="light">{register.error.message}</Alert>
      )}
      <Button type="submit" fullWidth loading={register.isPending}>Create account</Button>
      <Text size="sm" c="dimmed">
        Already registered? <Anchor component={Link} to="/login">Log in</Anchor>
      </Text>
    </AuthCard>
  )
}
