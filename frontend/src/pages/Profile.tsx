import { useMutation, useQueryClient } from '@tanstack/react-query'
import { type FormEvent, useState } from 'react'
import { api, ApiError, type Customer } from '../api/client'
import { TopBar } from '../TopBar'

type Fields = Pick<Customer, 'firstName' | 'lastName'> & {
  street: string
  postalCode: string
  city: string
  country: string
  occupation: string
}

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

  function set(name: keyof Fields) {
    return (e: React.ChangeEvent<HTMLInputElement>) => {
      setForm({ ...form, [name]: e.target.value })
      if (save.isSuccess) save.reset()
    }
  }

  function field(name: keyof Fields, label: string, props: React.InputHTMLAttributes<HTMLInputElement> = {}) {
    return (
      <label className={name}>
        {label}
        <input value={form[name]} onChange={set(name)} {...props} />
        {errors[name] && <span className="error">{errors[name]}</span>}
      </label>
    )
  }

  function submit(e: FormEvent) {
    e.preventDefault()
    save.mutate()
  }

  return (
    <>
      <TopBar me={me} />
      <main className="page">
        <h1>Your profile</h1>
        <form className="card profile" onSubmit={submit}>
          <fieldset>
            <legend>Name</legend>
            {field('firstName', 'First name', { required: true, maxLength: 100, autoComplete: 'given-name' })}
            {field('lastName', 'Last name', { required: true, maxLength: 100, autoComplete: 'family-name' })}
            <p className="muted email">Email (your login): <strong>{me.email}</strong></p>
          </fieldset>

          <fieldset>
            <legend>Address</legend>
            {field('street', 'Street and number', { maxLength: 200, autoComplete: 'street-address' })}
            {field('postalCode', 'Postal code', { maxLength: 20, autoComplete: 'postal-code' })}
            {field('city', 'City', { maxLength: 100, autoComplete: 'address-level2' })}
            {field('country', 'Country', { maxLength: 100, autoComplete: 'country-name' })}
          </fieldset>

          <fieldset>
            <legend>Work</legend>
            {field('occupation', 'Occupation', { maxLength: 100, autoComplete: 'organization-title' })}
          </fieldset>

          <div className="actions">
            <button type="submit" disabled={save.isPending || !changed}>
              {save.isPending ? 'Saving…' : 'Save changes'}
            </button>
            {changed && !save.isPending && (
              <button type="button" className="link" onClick={() => { setForm(fieldsOf(me)); save.reset() }}>
                Undo changes
              </button>
            )}
            {save.isSuccess && !changed && <span className="success">Saved.</span>}
            {/* field errors show next to their field; anything else (e.g. session expired) here */}
            {save.isError && Object.keys(errors).length === 0 && <span className="error">{save.error.message}</span>}
          </div>
        </form>
      </main>
    </>
  )
}
