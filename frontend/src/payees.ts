import { useQuery } from '@tanstack/react-query'
import { api } from './api/client'

export const PAYEES_KEY = ['payees'] as const

/** The logged-in customer's saved payees, sorted by nickname. */
export function usePayees() {
  return useQuery({
    queryKey: PAYEES_KEY,
    queryFn: async () => (await api.GET('/api/payees')).data!,
  })
}
