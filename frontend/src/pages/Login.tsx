import { type FormEvent, useState } from 'react'
import { Link, Navigate, useLocation, useNavigate } from 'react-router'
import { useLogin, useMe } from '../auth'
import { Brand } from '../brand'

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
    login.mutate({ email, password }, { onSuccess: () => navigate(from, { replace: true }) })
  }

  return (
    <main className="auth">
      <form className="card" onSubmit={submit}>
        <Brand size={40} />
        <h1>Log in</h1>
        {registered && <p className="success">Account created. Log in to continue.</p>}
        <label>
          Email
          <input type="email" autoComplete="username" required value={email}
                 onChange={(e) => setEmail(e.target.value)} />
        </label>
        <label>
          Password
          <input type="password" autoComplete="current-password" required value={password}
                 onChange={(e) => setPassword(e.target.value)} />
        </label>
        {login.isError && <p className="error">{login.error.message}</p>}
        <button type="submit" disabled={login.isPending}>
          {login.isPending ? 'Logging in…' : 'Log in'}
        </button>
        <p className="muted">
          New here? <Link to="/register">Create an account</Link>
        </p>
      </form>
    </main>
  )
}
