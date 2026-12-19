import { Badge, Box, NavLink, Stack, Text, Tooltip, UnstyledButton } from '@mantine/core'
import { useLocalStorage } from '@mantine/hooks'
import type { ReactNode } from 'react'
import { Link, useLocation } from 'react-router'
import {
  CalendarIcon, CardIcon, CollapseIcon, HelpIcon, InsightsIcon, MessagesIcon, OverviewIcon, SavingsIcon, SettingsIcon,
} from './icons'

/** An item with {@code to} is a real page; the rest are placeholders. */
type Item = { label: string; icon: ReactNode; to?: string }

/** Items without a page behind them yet are marked "soon" and go nowhere. */
const GROUPS: { title: string; items: Item[] }[] = [
  {
    title: 'Banking',
    items: [
      { label: 'Overview', icon: <OverviewIcon />, to: '/' },
      { label: 'Insights', icon: <InsightsIcon />, to: '/insights' },
      { label: 'Cards', icon: <CardIcon />, to: '/cards' },
      { label: 'Savings goals', icon: <SavingsIcon /> },
      { label: 'Scheduled payments', icon: <CalendarIcon /> },
    ],
  },
  {
    title: 'Support',
    items: [
      { label: 'Messages', icon: <MessagesIcon /> },
      { label: 'Settings', icon: <SettingsIcon />, to: '/profile' },
      { label: 'Help', icon: <HelpIcon /> },
    ],
  },
]

const WIDTH = { open: 230, collapsed: 60 }

/**
 * The navigation column on the left of every logged-in page. It can be collapsed to icons only;
 * the choice is remembered in this browser (localStorage).
 */
export function Sidebar() {
  const [collapsed, setCollapsed] = useLocalStorage({ key: 'sidebar-collapsed', defaultValue: false })
  const { pathname } = useLocation()

  return (
    <Box component="nav" aria-label="Sidebar" id="sidebar" w={collapsed ? WIDTH.collapsed : WIDTH.open}
         style={{
           flex: 'none',
           borderRight: '1px solid var(--mantine-color-default-border)',
           background: 'var(--mantine-color-default)',
           transition: 'width 150ms ease',
           overflow: 'hidden',
         }}>
      {/* stays in view while the page scrolls */}
      <Stack gap="lg" p="xs" pt="md" style={{ position: 'sticky', top: 0 }}>
        <Tooltip label={collapsed ? 'Expand sidebar' : 'Collapse sidebar'} position="right" withArrow>
          <UnstyledButton onClick={() => setCollapsed((c) => !c)} aria-expanded={!collapsed} aria-controls="sidebar"
                          aria-label={collapsed ? 'Expand sidebar' : 'Collapse sidebar'}
                          className="sidebar-toggle"
                          style={{ alignSelf: collapsed ? 'center' : 'flex-end', padding: 6, borderRadius: 8 }}>
            <CollapseIcon collapsed={collapsed} />
          </UnstyledButton>
        </Tooltip>

        {GROUPS.map((group) => (
          <Stack key={group.title} gap={2}>
            {!collapsed && (
              <Text size="xs" fw={700} c="dimmed" tt="uppercase" px="sm" mb={4}>{group.title}</Text>
            )}
            {group.items.map((item) => item.to ? (
              <Tooltip key={item.label} label={item.label} position="right" withArrow disabled={!collapsed}>
                <NavLink component={Link} className="sidebar-link" to={item.to} label={collapsed ? undefined : item.label} leftSection={item.icon}
                         aria-label={collapsed ? item.label : undefined}
                         active={pathname === item.to} aria-current={pathname === item.to ? 'page' : undefined}
                         styles={{ root: { borderRadius: 8, justifyContent: collapsed ? 'center' : undefined },
                                   section: collapsed ? { marginInlineEnd: 0 } : undefined }} />
              </Tooltip>
            ) : (
              <Tooltip key={item.label} label={`${item.label} (coming soon)`} position="right" withArrow disabled={!collapsed}>
                <NavLink href="#" className="sidebar-link" label={collapsed ? undefined : item.label} leftSection={item.icon}
                         aria-label={collapsed ? item.label : undefined}
                         rightSection={collapsed ? undefined : <Badge size="xs" variant="light" color="gray">soon</Badge>}
                         onClick={(e) => e.preventDefault()}
                         styles={{ root: { borderRadius: 8, justifyContent: collapsed ? 'center' : undefined },
                                   section: collapsed ? { marginInlineEnd: 0 } : undefined }}
                         c="dimmed" />
              </Tooltip>
            ))}
          </Stack>
        ))}
      </Stack>
    </Box>
  )
}
