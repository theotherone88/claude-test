import { Alert, Badge, Button, Container, Group, Loader, Menu, Modal, Paper, Select, Stack, Text, TextInput, Title } from '@mantine/core'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { api, type Document, type DocumentCategory } from '../api/client'
import { CATEGORIES, categoryOf, DOCUMENTS_KEY, fileSize, useDocuments } from '../documents'
import { date } from '../format'
import { DocumentEditModal } from './DocumentEditModal'
import { DocumentUpload } from './DocumentUpload'

/** The customer's own documents: upload, find, open, describe and delete them. */
export default function Documents() {
  const documents = useDocuments()
  const [search, setSearch] = useState('')
  const [category, setCategory] = useState<DocumentCategory | null>(null)
  const [editing, setEditing] = useState<Document>()
  const [deleting, setDeleting] = useState<Document>()

  const q = search.trim().toLowerCase()
  const shown = documents.data?.filter((d) =>
    (!category || d.category === category)
    && (!q || [d.title, d.description ?? '', d.filename].some((s) => s.toLowerCase().includes(q))))

  return (
    <Container size="md" py={{ base: 'lg', sm: 'xl' }}>
      <Title order={1} size="h2" mb={4}>Documents</Title>
      <Text c="dimmed" size="sm" mb="lg">
        Keep payslips, contracts, ID and other papers in one place. Only you can see them.
      </Text>

      <Stack gap="lg">
        <DocumentUpload />

        <Group justify="space-between" wrap="wrap">
          <Title order={2} size="h4">Your documents{documents.data ? ` (${documents.data.length})` : ''}</Title>
          {!!documents.data?.length && (
            <Group gap="sm" w={{ base: '100%', sm: 'auto' }} wrap="nowrap">
              <TextInput type="search" placeholder="Search…" aria-label="Search documents"
                         w={{ base: 'auto', sm: 260 }} style={{ flex: '1 1 auto' }}
                         value={search} onChange={(e) => setSearch(e.currentTarget.value)} />
              <Select placeholder="All types" aria-label="Filter by category" data={CATEGORIES} clearable
                      w={{ base: 165, sm: 170 }}
                      value={category} onChange={(v) => setCategory(v as DocumentCategory | null)} />
            </Group>
          )}
        </Group>

        {documents.isPending && <Loader size="sm" />}
        {documents.isError && <Alert color="red" variant="light">{documents.error.message}</Alert>}
        {documents.data?.length === 0 && (
          <Paper withBorder radius="lg" p="xl"><Text c="dimmed" ta="center">No documents yet.</Text></Paper>
        )}
        {!!documents.data?.length && shown?.length === 0 && (
          <Text c="dimmed" ta="center" py="md">No documents match.</Text>
        )}

        {shown?.map((d) => (
          <DocumentCard key={d.id} document={d} onEdit={() => setEditing(d)} onDelete={() => setDeleting(d)} />
        ))}
      </Stack>

      {editing && <DocumentEditModal key={editing.id} document={editing} onClose={() => setEditing(undefined)} />}
      <DeleteDocumentModal document={deleting} onClose={() => setDeleting(undefined)} />
    </Container>
  )
}

function DocumentCard({ document: d, onEdit, onDelete }: { document: Document; onEdit: () => void; onDelete: () => void }) {
  const cat = categoryOf(d.category)
  const href = `/api/documents/${d.id}/content`
  return (
    <Paper withBorder radius="lg" p="md">
      {/* on phones the buttons drop below the text instead of squeezing it */}
      <Group justify="space-between" align="flex-start" gap="sm">
        <Stack gap={4} style={{ minWidth: 0, flex: '1 1 240px' }}>
          <Group gap="xs">
            <Text fw={600}>{d.title}</Text>
            <Badge size="sm" variant="light" color={cat.color}>{cat.label}</Badge>
            {d.documentDate && <Text size="sm" c="dimmed">{date(d.documentDate)}</Text>}
          </Group>
          {d.description && <Text size="sm" lineClamp={2} style={{ whiteSpace: 'pre-line' }}>{d.description}</Text>}
          <Text size="xs" c="dimmed" truncate>
            {d.filename} · {fileSize(d.size)} · uploaded {date(d.uploadedAt)}
          </Text>
        </Stack>
        <Group gap="xs" wrap="nowrap">
          <Button component="a" href={href} target="_blank" rel="noreferrer" size="xs" variant="light">Open</Button>
          <Menu position="bottom-end" withinPortal>
            <Menu.Target>
              <Button size="xs" variant="default" aria-label={`More actions for ${d.title}`}>⋯</Button>
            </Menu.Target>
            <Menu.Dropdown>
              <Menu.Item onClick={onEdit}>Edit details</Menu.Item>
              <Menu.Item component="a" href={`${href}?download=true`}>Download</Menu.Item>
              <Menu.Divider />
              <Menu.Item color="red" onClick={onDelete}>Delete</Menu.Item>
            </Menu.Dropdown>
          </Menu>
        </Group>
      </Group>
    </Paper>
  )
}

function DeleteDocumentModal({ document: d, onClose }: { document?: Document; onClose: () => void }) {
  const queryClient = useQueryClient()
  const remove = useMutation({
    mutationFn: async (id: number) => {
      await api.DELETE('/api/documents/{id}', { params: { path: { id } } })
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: DOCUMENTS_KEY })
      close()
    },
  })

  function close() {
    remove.reset()
    onClose()
  }

  return (
    <Modal opened={!!d} onClose={close} title={<Text fw={600}>Delete document?</Text>} centered>
      <Stack>
        <Text size="sm">
          <Text span fw={600}>{d?.title}</Text> ({d?.filename}) will be deleted for good. This cannot be undone.
        </Text>
        {remove.isError && <Alert color="red" variant="light">{remove.error.message}</Alert>}
        <Group justify="flex-end">
          <Button variant="default" onClick={close}>Cancel</Button>
          <Button color="red" loading={remove.isPending} onClick={() => d && remove.mutate(d.id)}>Delete</Button>
        </Group>
      </Stack>
    </Modal>
  )
}
