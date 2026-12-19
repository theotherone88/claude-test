import { useMutation } from '@tanstack/react-query'
import { type FormEvent, useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { api, ApiError } from '../api/client'
import { Brand } from '../brand'

const FIELDS = [
  { name: 'firstName', label: 'First name', type: 'text', autoComplete: 'given-name' },
  { name: 'lastName', label: 'Last name', type: 'text', autoComplete: 'family-name' },
  { name: 'email', label: 'Email', type: 'email', autoComplete: 'email' },
  { name: 'password', label: 'Password (at least 12 characters)', type: 'password', autoComplete: 'new-password' },
] as const

type Form = Record<(typeof FIELDS)[number]['name'], string>

export default function Register() {
  const navigate = useNavigate()
  const [form, setForm] = useState<Form>({ firstName: '', lastName: '', email: '', password: '' })
  const register = useMutation({
    mutationFn: async (body: Form) => (await api.POST('/api/auth/register', { body })).data!,
    // registering does not log in, so hand over to the login page with the email filled in
    onSuccess: () => navigate('/login', { state: { registered: true, email: form.email } }),
  })
  const fieldErrors = register.error instanceof ApiError ? register.error.problem.errors ?? {} : {}

  function submit(e: FormEvent) {
    e.preventDefault()
    register.mutate(form)
  }

  return (
    <main className="auth">
      <form className="card" onSubmit={submit}>
        <Brand size={40} />
        <h1>Create an account</h1>
        {FIELDS.map((f) => (
          <label key={f.name}>
            {f.label}
            <input type={f.type} autoComplete={f.autoComplete} required
                   minLength={f.name === 'password' ? 12 : undefined}
                   maxLength={f.name === 'password' ? 72 : undefined}
                   value={form[f.name]}
                   onChange={(e) => setForm({ ...form, [f.name]: e.target.value })} />
            {fieldErrors[f.name] && <span className="error">{fieldErrors[f.name]}</span>}
          </label>
        ))}
        {register.isError && Object.keys(fieldErrors).length === 0 && (
          <p className="error">{register.error.message}</p>
        )}
        <button type="submit" disabled={register.isPending}>
          {register.isPending ? 'Creating…' : 'Create account'}
        </button>
        <p className="muted">
          Already registered? <Link to="/login">Log in</Link>
        </p>
      </form>
    </main>
  )
}
