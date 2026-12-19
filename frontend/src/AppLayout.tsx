import { Box } from '@mantine/core'
import type { ReactNode } from 'react'
import type { Customer } from './api/client'
import { Sidebar } from './Sidebar'
import { TopBar } from './TopBar'

/** Every logged-in page: the top bar, the sidebar on the left and the page beside it. */
export function AppLayout({ me, children }: { me: Customer; children: ReactNode }) {
  return (
    <>
      <TopBar me={me} />
      <Box style={{ flex: 1, display: 'flex', minHeight: 0 }}>
        <Sidebar />
        <Box style={{ flex: 1, minWidth: 0 }}>{children}</Box>
      </Box>
    </>
  )
}
