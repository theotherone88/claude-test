import { type QueryClient, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { api, ApiError, logout, type Customer } from './api/client'

const ME = ['me'] as const

/** The logged-in customer, or null. GET /api/me answers 401 when there is no session. */
export function useMe() {
  return useQuery({
    queryKey: ME,
    queryFn: async (): Promise<Customer | null> => {
      try {
        const { data } = await api.GET('/api/me')
        return data ?? null
      } catch (e) {
        if (e instanceof ApiError && e.status === 401) return null
        throw e
      }
    },
    staleTime: Infinity,
  })
}

/**
 * Drops everything cached for the previous user. Not qc.clear(): that would also remove the
 * 'me' query out from under mounted useMe() observers, which then never see the new value.
 */
function forgetUserData(qc: QueryClient) {
  qc.removeQueries({ predicate: (q) => q.queryKey[0] !== ME[0] })
}

export function useLogin() {
  const qc = useQueryClient()
  return useMutation({
    mutationFn: async (body: { email: string; password: string }) => {
      const { data } = await api.POST('/api/auth/login', { body })
      return data!
    },
    onSuccess: (me) => {
      qc.setQueryData(ME, me)
      forgetUserData(qc)
    },
  })
}

export function useLogout() {
  const qc = useQueryClient()
  return useMutation({
    mutationFn: logout,
    onSettled: () => {
      qc.setQueryData(ME, null)
      forgetUserData(qc)
    },
  })
}
