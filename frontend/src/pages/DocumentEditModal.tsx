import { Alert, Button, Group, Modal, Select, SimpleGrid, Stack, Text, Textarea, TextInput } from '@mantine/core'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { type FormEvent, useState } from 'react'
import { api, ApiError, type Document, type DocumentCategory } from '../api/client'
import { CATEGORIES, DOCUMENTS_KEY, today } from '../documents'

/** Changing a document's title, category, date and description. Mount it with a key per document. */
export function DocumentEditModal({ document: d, onClose }: { document: Document; onClose: () => void }) {
  const queryClient = useQueryClient()
  const [title, setTitle] = useState(d.title)
  const [category, setCategory] = useState<DocumentCategory>(d.category)
  const [documentDate, setDocumentDate] = useState(d.documentDate ?? '')
  const [description, setDescription] = useState(d.description ?? '')

  const save = useMutation({
    mutationFn: async () =>
      (await api.PUT('/api/documents/{id}', {
        params: { path: { id: d.id } },
        body: {
          title: title.trim(),
          category,
          description: description.trim() || undefined,
          documentDate: documentDate || undefined,
        },
      })).data!,
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: DOCUMENTS_KEY })
      onClose()
    },
  })
  const errors = save.error instanceof ApiError ? save.error.problem.errors ?? {} : {}

  function submit(e: FormEvent) {
    e.preventDefault()
    save.mutate()
  }

  return (
    <Modal opened onClose={onClose} title={<Text fw={600}>Edit document details</Text>} centered size="lg">
      <form onSubmit={submit}>
        <Stack>
          <Text size="sm" c="dimmed">File: {d.filename}</Text>
          <TextInput label="Title" required maxLength={200} data-autofocus value={title}
                     onChange={(e) => setTitle(e.currentTarget.value)} error={errors.title} />
          <SimpleGrid cols={{ base: 1, xs: 2 }}>
            <Select label="Category" data={CATEGORIES} value={category} allowDeselect={false}
                    onChange={(v) => v && setCategory(v as DocumentCategory)} />
            <TextInput label="Date on the document" type="date" max={today()} value={documentDate}
                       onChange={(e) => setDocumentDate(e.currentTarget.value)} error={errors.documentDate} />
          </SimpleGrid>
          <Textarea label="Description" placeholder="optional" autosize minRows={3} maxRows={8} maxLength={2000}
                    value={description} onChange={(e) => setDescription(e.currentTarget.value)} error={errors.description} />
          {save.isError && Object.keys(errors).length === 0 && <Alert color="red" variant="light">{save.error.message}</Alert>}
          <Group justify="flex-end">
            <Button variant="default" onClick={onClose}>Cancel</Button>
            <Button type="submit" loading={save.isPending}>Save</Button>
          </Group>
        </Stack>
      </form>
    </Modal>
  )
}
