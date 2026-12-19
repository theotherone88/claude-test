import { Alert, Anchor, Button, PasswordInput, Text, TextInput } from '@mantine/core'
import { type FormEvent, useState } from 'react'
import { Link, Navigate, useLocation, useNavigate } from 'react-router'
import { useLogin, useMe } from '../auth'
import { AuthCard, type Backdrop } from './AuthCard'

/**
 * Free photo under the Unsplash License, stored in public/: "Two white glass bottles on brown wooden table"
 * by Elizabeth Dunne, https://unsplash.com/photos/two-white-glass-bottles-on-brown-wooden-table-ccV4kUrSYIM
 */
const BACKDROP: Backdrop = { src: '/login-background.jpg' }

export default function Login() {
  const me = useMe()
  const login = useLogin()
  const navigate = useNavigate()
  const location = useLocation()
  const from: string = location.state?.from ?? '/'
  const registered: boolean = location.state?.registered ?? false
  const [email, setEmail] = useState(location.state?.email ?? '')
  const [password, setPassword] = useState('')

  if (me.data) return <Navigate to={from} replace />

  function submit(e: FormEvent) {
    e.preventDefault()
    login.mutate({ email, password }, {
        onSuccess: () => navigate(from, { replace: true }) })
  }

  return (
    <AuthCard title="Log in" onSubmit={submit} backdrop={BACKDROP}>
      {registered && <Alert color="teal" variant="light">Account created. Log in to continue.</Alert>}
      <TextInput label="Email" type="email" autoComplete="username" required
                 value={email} onChange={(e) => setEmail(e.currentTarget.value)} />
      <PasswordInput label="Password" autoComplete="current-password" required
                     value={password} onChange={(e) => setPassword(e.currentTarget.value)} />
      {login.isError && <Alert color="red" variant="light">{login.error.message}</Alert>}
      <Button type="submit" fullWidth loading={login.isPending}>Log in</Button>
      <Text size="sm" c="dimmed">
        New here? <Anchor component={Link} to="/register">Create an account</Anchor>
      </Text>
    </AuthCard>
  )
}
