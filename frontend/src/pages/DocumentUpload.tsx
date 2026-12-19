import { Alert, Button, Group, Paper, Select, SimpleGrid, Stack, Text, Textarea, TextInput, UnstyledButton } from '@mantine/core'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { type DragEvent, type FormEvent, useRef, useState } from 'react'
import { api, ApiError, type DocumentCategory } from '../api/client'
import { ACCEPT, CATEGORIES, DOCUMENTS_KEY, fileProblem, fileSize, titleFromFilename, today } from '../documents'

/** Picking a file (by click or drag and drop), giving it details, and uploading it. */
export function DocumentUpload() {
  const queryClient = useQueryClient()
  const input = useRef<HTMLInputElement>(null)
  const [file, setFile] = useState<File | null>(null)
  const [problem, setProblem] = useState<string | null>(null)
  const [dragging, setDragging] = useState(false)
  const [title, setTitle] = useState('')
  const [category, setCategory] = useState<DocumentCategory>('OTHER')
  const [documentDate, setDocumentDate] = useState('')
  const [description, setDescription] = useState('')

  const upload = useMutation({
    mutationFn: async () => {
      const form = new FormData()
      form.append('file', file!)
      form.append('title', title.trim())
      form.append('category', category)
      if (description.trim()) form.append('description', description.trim())
      if (documentDate) form.append('documentDate', documentDate)
      // the generated type only knows the file part; the details travel as form fields of the same request
      return (await api.POST('/api/documents', { body: form as never, bodySerializer: (b) => b as unknown as FormData })).data!
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: DOCUMENTS_KEY })
      clear()
    },
  })
  const errors = upload.error instanceof ApiError ? upload.error.problem.errors ?? {} : {}

  function choose(f: File | undefined) {
    if (!f) return
    upload.reset()
    const p = fileProblem(f)
    setProblem(p)
    setFile(p ? null : f)
    if (!p) setTitle(titleFromFilename(f.name))
  }

  function clear() {
    setFile(null)
    setProblem(null)
    setTitle('')
    setCategory('OTHER')
    setDocumentDate('')
    setDescription('')
    if (input.current) input.current.value = ''
  }

  function drop(e: DragEvent) {
    e.preventDefault()
    setDragging(false)
    choose(e.dataTransfer.files[0])
  }

  function submit(e: FormEvent) {
    e.preventDefault()
    if (file) upload.mutate()
  }

  return (
    <Paper withBorder radius="lg" p="lg">
      <form onSubmit={submit}>
        <Stack>
          <Text fw={600}>Upload a document</Text>
          <input ref={input} type="file" accept={ACCEPT} hidden onChange={(e) => choose(e.currentTarget.files?.[0])} />
          <UnstyledButton onClick={() => input.current?.click()}
                          onDragOver={(e) => { e.preventDefault(); setDragging(true) }}
                          onDragLeave={() => setDragging(false)} onDrop={drop}
                          className="drop-zone" data-active={dragging || undefined}
                          aria-label={file ? `Chosen file ${file.name}. Choose another file` : 'Choose a file to upload'}>
            {file
              ? <><Text fw={600}>{file.name}</Text><Text size="sm" c="dimmed">{fileSize(file.size)} · click or drop to choose another</Text></>
              : <><Text fw={600}>Drop a file here, or click to choose</Text><Text size="sm" c="dimmed">PDF, PNG, JPEG or WebP, up to 10 MB</Text></>}
          </UnstyledButton>
          {(problem || errors.file) && <Alert color="red" variant="light">{problem ?? `The file ${errors.file}.`}</Alert>}

          {file && (
            <>
              <SimpleGrid cols={{ base: 1, sm: 3 }}>
                <TextInput label="Title" required maxLength={200} value={title}
                           onChange={(e) => setTitle(e.currentTarget.value)} error={errors.title} />
                <Select label="Category" data={CATEGORIES} value={category} allowDeselect={false}
                        onChange={(v) => v && setCategory(v as DocumentCategory)} />
                <TextInput label="Date on the document" type="date" max={today()} value={documentDate}
                           onChange={(e) => setDocumentDate(e.currentTarget.value)} error={errors.documentDate} />
              </SimpleGrid>
              <Textarea label="Description" placeholder="optional" autosize minRows={2} maxRows={6} maxLength={2000}
                        value={description} onChange={(e) => setDescription(e.currentTarget.value)} error={errors.description} />
              {upload.isError && Object.keys(errors).length === 0 && (
                <Alert color="red" variant="light">{upload.error.message}</Alert>
              )}
              <Group>
                <Button type="submit" loading={upload.isPending}>Upload</Button>
                <Button variant="subtle" color="gray" onClick={clear} disabled={upload.isPending}>Cancel</Button>
              </Group>
            </>
          )}
          {upload.isSuccess && <Text c="teal" size="sm" fw={500}>Uploaded “{upload.data.title}”.</Text>}
        </Stack>
      </form>
    </Paper>
  )
}
