import { Box } from '@mantine/core'
import type { ReactNode } from 'react'
import type { Customer } from './api/client'
import { MobileNav } from './MobileNav'
import { Sidebar } from './Sidebar'
import { TopBar } from './TopBar'

/**
 * Every logged-in page: the top bar, then the sidebar on the left and the page beside it. On phones
 * the sidebar and the top bar's links give way to a tab bar along the bottom (MobileNav).
 */
export function AppLayout({ me, children }: { me: Customer; children: ReactNode }) {
  return (
    <>
      <TopBar me={me} />
      <Box style={{ flex: 1, display: 'flex', minHeight: 0 }}>
        <Sidebar />
        <Box style={{ flex: 1, minWidth: 0 }}>{children}</Box>
      </Box>
      <MobileNav me={me} />
    </>
  )
}
