import createClient, { type Middleware } from 'openapi-fetch'
import type { components, paths } from './schema'

export type Customer = components['schemas']['CustomerResponse']
export type Account = components['schemas']['AccountResponse']
export type Transaction = components['schemas']['TransactionResponse']
export type Recipient = components['schemas']['RecipientResponse']
export type Payee = components['schemas']['PayeeResponse']
export type TransferLimit = components['schemas']['TransferLimitResponse']
export type Document = components['schemas']['DocumentResponse']
export type DocumentCategory = Document['category']
export type Insights = components['schemas']['Insights']
export type Card = components['schemas']['CardResponse']

/** The backend's RFC 9457 problem+json error body. */
export interface Problem {
  title?: string
  status: number
  detail?: string
  errors?: Record<string, string>
}

export class ApiError extends Error {
  readonly problem: Problem
  constructor(problem: Problem) {
    super(problem.detail ?? problem.title ?? `Request failed (${problem.status})`)
    this.problem = problem
  }
  get status() {
    return this.problem.status
  }
}

function readCookie(name: string): string | undefined {
  const match = document.cookie.split('; ').find((c) => c.startsWith(name + '='))
  return match ? decodeURIComponent(match.slice(name.length + 1)) : undefined
}

const UNSAFE = new Set(['POST', 'PUT', 'PATCH', 'DELETE'])

/**
 * The XSRF-TOKEN cookie's value. Logout deletes the cookie without issuing a new one, so when it is
 * missing, any GET gets a fresh one (CsrfCookieFilter sets it on every response, even a 401).
 */
async function csrfToken(): Promise<string | undefined> {
  if (!readCookie('XSRF-TOKEN')) await fetch('/api/me', { credentials: 'same-origin' })
  return readCookie('XSRF-TOKEN')
}

/** Spring Security (csrf.spa()) expects the XSRF-TOKEN cookie's value in X-XSRF-TOKEN. */
const csrf: Middleware = {
  async onRequest({ request }) {
    if (UNSAFE.has(request.method)) {
      const token = await csrfToken()
      if (token) request.headers.set('X-XSRF-TOKEN', token)
    }
    return request
  },
}

/** Any non-2xx answer is thrown as an ApiError, so callers (and TanStack Query) only see data. */
const problems: Middleware = {
  async onResponse({ response }) {
    if (response.ok) return response
    let problem: Problem = { status: response.status }
    try {
      problem = { ...(await response.clone().json()), status: response.status }
    } catch {
      // not JSON (e.g. a proxy error page): keep the bare status
    }
    if (response.status === 401) onUnauthorized?.()
    throw new ApiError(problem)
  },
}

let onUnauthorized: (() => void) | undefined
/** Lets the auth layer drop its cached user when any call finds the session gone. */
export function setUnauthorizedHandler(handler: () => void) {
  onUnauthorized = handler
}

export const api = createClient<paths>({ credentials: 'same-origin' })
api.use(csrf, problems)

/**
 * Logout is Spring Security's own filter, so it is not in the OpenAPI spec
 * and is called with plain fetch, adding the CSRF header by hand.
 */
export async function logout() {
  const token = await csrfToken()
  await fetch('/api/auth/logout', {
    method: 'POST',
    credentials: 'same-origin',
    headers: token ? { 'X-XSRF-TOKEN': token } : {},
  })
}
