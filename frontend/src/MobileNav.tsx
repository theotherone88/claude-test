import { Badge, Box, Button, Divider, Drawer, Group, NavLink, Stack, Text, UnstyledButton } from '@mantine/core'
import { useDisclosure } from '@mantine/hooks'
import { Link, useLocation } from 'react-router'
import type { Customer } from './api/client'
import { useLogout } from './auth'
import { CardIcon, LogoutIcon, MarketsIcon, MoreIcon, ProfileIcon, ShieldIcon, StatementIcon } from './icons'
import { COMING_SOON, PHONE_TABS } from './navItems'

/** Pages reached through "More", so its tab shows as the current one there. */
const MORE_PAGES = ['/markets', '/cards', '/profile', '/privacy']

/**
 * Phones only: a tab bar fixed to the bottom of the screen, within reach of the thumb, and a "More"
 * sheet with the rest of the navigation, who is logged in, and logging out.
 */
export function MobileNav({ me }: { me: Customer }) {
  const [opened, { open, close }] = useDisclosure(false)
  const { pathname } = useLocation()
  const logout = useLogout()

  return (
    <>
      <Box component="nav" aria-label="Main" className="tabbar" hiddenFrom="sm">
        {PHONE_TABS.map((t) => (
          <UnstyledButton key={t.to} component={Link} to={t.to} className="tabbar-item"
                          data-active={pathname === t.to || undefined} aria-current={pathname === t.to ? 'page' : undefined}>
            {t.icon}
            <span>{t.label}</span>
          </UnstyledButton>
        ))}
        <UnstyledButton className="tabbar-item" onClick={open} aria-haspopup="dialog" aria-expanded={opened}
                        data-active={MORE_PAGES.includes(pathname) || undefined}>
          <MoreIcon size={22} />
          <span>More</span>
        </UnstyledButton>
      </Box>

      <Drawer opened={opened} onClose={close} position="bottom" hiddenFrom="sm"
              radius="lg" classNames={{ content: 'sheet' }}
              title={
                <Group gap="xs">
                  <Text fw={600}>{me.firstName} {me.lastName}</Text>
                  {me.role === 'ADMIN' && <Badge size="sm" variant="outline">admin</Badge>}
                </Group>
              }>
        <Stack gap={2}>
          <SheetLink to="/markets" label="Markets" icon={<MarketsIcon />} active={pathname === '/markets'} onClick={close} />
          <SheetLink to="/cards" label="Cards" icon={<CardIcon />} active={pathname === '/cards'} onClick={close} />
          <SheetLink to="/profile" label="Profile and login" icon={<ProfileIcon />} active={pathname === '/profile'} onClick={close} />
          <NavLink component="a" href={`/api/customers/${me.id}/statement`} target="_blank" rel="noreferrer"
                   label="PDF statement" leftSection={<StatementIcon />} className="sheet-link" onClick={close} />
          <SheetLink to="/privacy" label="Privacy policy" icon={<ShieldIcon />} active={pathname === '/privacy'} onClick={close} />

          <Divider my="xs" label="Coming soon" labelPosition="left" />
          {COMING_SOON.map((i) => (
            <NavLink key={i.label} label={i.label} leftSection={i.icon} className="sheet-link" disabled
                     rightSection={<Badge size="xs" variant="light" color="gray">soon</Badge>} />
          ))}

          <Button mt="md" size="md" variant="default" fullWidth leftSection={<LogoutIcon />}
                  loading={logout.isPending} onClick={() => logout.mutate()}>
            Log out
          </Button>
        </Stack>
      </Drawer>
    </>
  )
}

function SheetLink({ to, label, icon, active, onClick }: {
  to: string; label: string; icon: React.ReactNode; active: boolean; onClick: () => void
}) {
  return (
    <NavLink component={Link} to={to} label={label} leftSection={icon} active={active} className="sheet-link"
             aria-current={active ? 'page' : undefined} onClick={onClick} />
  )
}
