import { Anchor, Container, Divider, Group, Spoiler, Text } from '@mantine/core'
import { useMediaQuery } from '@mantine/hooks'
import { Link } from 'react-router'
import { BANK_NAME } from './brand'

/** Read once when the app loads, not on every render. */
const YEAR = new Date().getFullYear()

/** Shown at the bottom of every page: copyright and a short data protection (GDPR) notice. */
export function Footer() {
  // on phones the notice would fill the screen: show its start, with "Show more"
  const phone = useMediaQuery('(max-width: 47.99em)')
  return (
    <footer>
      <Divider />
      <Container size="md" py="lg">
        <Spoiler maxHeight={phone ? 37 : 400} showLabel="Show more" hideLabel="Show less"
                 styles={{ control: { fontSize: 'var(--mantine-font-size-xs)' } }}>
        <Text size="xs" c="dimmed">
          <Text span fw={600} inherit>Data protection.</Text>{' '}
          We process your personal data (name, email, address, occupation and account activity) only to
          provide your accounts and services, as allowed by Art. 6(1)(b) GDPR, and keep it as long as the
          law requires. You have the right to access, correct, delete and export your data, to restrict or
          object to its processing, and to complain to a data protection supervisory authority. This site
          only uses cookies that are needed to keep you logged in and protect your requests; it does not
          use tracking or advertising cookies.
        </Text>
        </Spoiler>
        <Group gap="xs" style={{ columnGap: 'var(--mantine-spacing-md)' }}>
          <Text size="xs" c="dimmed">
            © {YEAR} {BANK_NAME}. All rights reserved.
          </Text>
          <Anchor component={Link} to="/privacy" size="xs">Privacy policy</Anchor>
        </Group>
      </Container>
    </footer>
  )
}
