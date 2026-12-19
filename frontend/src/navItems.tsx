import type { ReactNode } from 'react'
import {
  CalendarIcon, CardIcon, DocumentIcon, HelpIcon, InsightsIcon, MarketsIcon, MessagesIcon, OverviewIcon, PayeesIcon,
  SavingsIcon, SettingsIcon,
} from './icons'

/** An item with `to` is a real page; the rest are placeholders, shown as "soon". */
export type NavItem = { label: string; icon: ReactNode; to?: string }

/** The sidebar's sections (desktop and tablet). */
export const SIDEBAR_GROUPS: { title: string; items: NavItem[] }[] = [
  {
    title: 'Banking',
    items: [
      { label: 'Overview', icon: <OverviewIcon />, to: '/' },
      { label: 'Insights', icon: <InsightsIcon />, to: '/insights' },
      { label: 'Markets', icon: <MarketsIcon />, to: '/markets' },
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

/** The tabs along the bottom of the screen on phones; everything else is under "More". */
export const PHONE_TABS: Required<NavItem>[] = [
  { label: 'Accounts', icon: <OverviewIcon size={22} />, to: '/' },
  { label: 'Insights', icon: <InsightsIcon size={22} />, to: '/insights' },
  { label: 'Payees', icon: <PayeesIcon size={22} />, to: '/payees' },
  { label: 'Documents', icon: <DocumentIcon size={22} />, to: '/documents' },
]

/** Placeholders, listed under "More" on phones. */
export const COMING_SOON: NavItem[] = SIDEBAR_GROUPS.flatMap((g) => g.items).filter((i) => !i.to)
