import { Badge, Box, Button, Group, Text } from '@mantine/core'
import { Link, useLocation } from 'react-router'
import type { Customer } from './api/client'
import { useLogout } from './auth'
import { Brand } from './brand'

const NAV = [
  { to: '/', label: 'Accounts' },
  { to: '/payees', label: 'Payees' },
  { to: '/documents', label: 'Documents' },
  { to: '/profile', label: 'Profile' },
] as const

/**
 * The bar at the top of every logged-in page: logo, navigation, who is logged in, log out. On phones it
 * shows only the logo: the navigation is in the tab bar at the bottom (MobileNav).
 */
export function TopBar({ me }: { me: Customer }) {
  const logout = useLogout()
  const { pathname } = useLocation()
  return (
    <Box component="header" px={{ base: 'md', sm: 'lg' }} py="xs" className="topbar"
         style={{
           background: 'var(--mantine-color-default)',
           borderBottom: '1px solid var(--mantine-color-default-border)',
         }}>
      <Group justify="space-between" gap="sm" wrap="wrap">
        <Brand />
        <Group gap="lg" wrap="wrap" visibleFrom="sm">
          <Group component="nav" gap={4} wrap="nowrap">
            {NAV.map((n) => (
              <Button key={n.to} component={Link} to={n.to} size="compact-sm"
                      variant={pathname === n.to ? 'light' : 'subtle'}
                      color={pathname === n.to ? undefined : 'gray'}
                      aria-current={pathname === n.to ? 'page' : undefined}>
                {n.label}
              </Button>
            ))}
            <Button component="a" href={`/api/customers/${me.id}/statement`} target="_blank" rel="noreferrer"
                    size="compact-sm" variant="subtle" color="gray">
              PDF statement
            </Button>
          </Group>
          <Group gap="sm" wrap="nowrap">
            <Text size="sm" c="dimmed">{me.firstName} {me.lastName}</Text>
            {me.role === 'ADMIN' && <Badge size="sm" variant="outline">admin</Badge>}
            <Button size="compact-sm" variant="default" onClick={() => logout.mutate()} loading={logout.isPending}>
              Log out
            </Button>
          </Group>
        </Group>
      </Group>
    </Box>
  )
}
