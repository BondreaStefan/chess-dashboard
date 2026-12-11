import { useState } from 'react'
import { ApiError } from '../api/client'

import './StudentForm.css'

export default function StudentForm({
  title,
  initialValues,
  showEmail = true,
  submitLabel,
  isPending,
  error,
  onSubmit,
  onCancel,
}) {
  const [form, setForm] = useState(initialValues)

  function update(field, value) {
    setForm((prev) => ({ ...prev, [field]: value }))
  }

  function handleSubmit(e) {
    e.preventDefault()
    onSubmit(form)
  }

  const apiError = error instanceof ApiError ? error : null
  const fieldErrors = apiError?.problem.errors

  return (
    <form className="student-form" onSubmit={handleSubmit}>
      <h2>{title}</h2>

      <Field label="First name" error={fieldErrors?.firstName}>
        <input
          required
          value={form.firstName}
          onChange={(e) => update('firstName', e.target.value)}
        />
      </Field>

      <Field label="Last name" error={fieldErrors?.lastName}>
        <input
          required
          value={form.lastName}
          onChange={(e) => update('lastName', e.target.value)}
        />
      </Field>

      {showEmail && (
        <Field label="Email" error={fieldErrors?.email} wide>
          <input
            type="email"
            required
            value={form.email}
            onChange={(e) => update('email', e.target.value)}
          />
        </Field>
      )}

      <Field label="Lichess username (optional)" error={fieldErrors?.lichessUsername}>
        <input
          value={form.lichessUsername}
          onChange={(e) => update('lichessUsername', e.target.value)}
        />
      </Field>

      <Field label="Chess.com username (optional)" error={fieldErrors?.chessComUsername}>
        <input
          value={form.chessComUsername}
          onChange={(e) => update('chessComUsername', e.target.value)}
        />
      </Field>

      <div className="student-form__actions">
        <button
          type="button"
          className="button button--secondary"
          disabled={isPending}
          onClick={onCancel}
        >
          Cancel
        </button>
        <button type="submit" className="button button--primary" disabled={isPending}>
          {isPending ? 'Saving...' : submitLabel}
        </button>
      </div>

      {apiError && !fieldErrors && (
        <p className="student-form__message">{apiError.message}</p>
      )}
    </form>
  )
}

function Field({ label, error, wide = false, children }) {
  const className = wide
    ? 'student-form__field student-form__field--wide'
    : 'student-form__field'

  return (
    <label className={className}>
      {label}
      {children}
      {error && <span>{error}</span>}
    </label>
  )
}