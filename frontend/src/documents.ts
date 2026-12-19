import { useQuery } from '@tanstack/react-query'
import { api, type DocumentCategory } from './api/client'

export const DOCUMENTS_KEY = ['documents'] as const

/** The logged-in customer's documents, newest upload first. */
export function useDocuments() {
  return useQuery({
    queryKey: DOCUMENTS_KEY,
    queryFn: async () => (await api.GET('/api/documents')).data!,
  })
}

export const CATEGORIES: { value: DocumentCategory; label: string; color: string }[] = [
  { value: 'IDENTITY', label: 'Identity', color: 'grape' },
  { value: 'INCOME', label: 'Income', color: 'teal' },
  { value: 'TAX', label: 'Tax', color: 'orange' },
  { value: 'CONTRACT', label: 'Contract', color: 'blue' },
  { value: 'STATEMENT', label: 'Statement', color: 'cyan' },
  { value: 'OTHER', label: 'Other', color: 'gray' },
]

export const categoryOf = (c: DocumentCategory) => CATEGORIES.find((x) => x.value === c) ?? CATEGORIES[5]

/** Same limits as the backend: checked here too, so the customer hears about it before uploading. */
export const MAX_BYTES = 10 * 1024 * 1024
export const ACCEPT = '.pdf,.png,.jpg,.jpeg,.webp,application/pdf,image/png,image/jpeg,image/webp'
const ACCEPTED = /\.(pdf|png|jpe?g|webp)$/i

/** Why a file cannot be uploaded, or null if it looks fine (the backend checks its real content). */
export function fileProblem(file: File): string | null {
  if (file.size === 0) return 'This file is empty.'
  if (file.size > MAX_BYTES) return `This file is ${fileSize(file.size)}; the most is 10 MB.`
  if (!ACCEPTED.test(file.name)) return 'Only PDF, PNG, JPEG or WebP files can be uploaded.'
  return null
}

export function fileSize(bytes: number) {
  if (bytes < 1024) return `${bytes} B`
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(0)} KB`
  return `${(bytes / 1024 / 1024).toFixed(1)} MB`
}

/** A file name without its extension, as a starting title. */
export function titleFromFilename(name: string) {
  return name.replace(/\.[^.]+$/, '').replace(/[_-]+/g, ' ').trim().slice(0, 200)
}

/** Today in the browser's time zone as YYYY-MM-DD, the latest allowed document date. */
export function today() {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}
