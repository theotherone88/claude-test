import { Container, Divider, Text } from '@mantine/core'
import { BANK_NAME } from './brand'

/** Read once when the app loads, not on every render. */
const YEAR = new Date().getFullYear()

/** Shown at the bottom of every page: copyright and a short data protection (GDPR) notice. */
export function Footer() {
  return (
    <footer>
      <Divider />
      <Container size="md" py="lg">
        <Text size="xs" c="dimmed" mb={6}>
          <Text span fw={600} inherit>Data protection.</Text>{' '}
          We process your personal data (name, email, address, occupation and account activity) only to
          provide your accounts and services, as allowed by Art. 6(1)(b) GDPR, and keep it as long as the
          law requires. You have the right to access, correct, delete and export your data, to restrict or
          object to its processing, and to complain to a data protection supervisory authority. This site
          only uses cookies that are needed to keep you logged in and protect your requests; it does not
          use tracking or advertising cookies.
        </Text>
        <Text size="xs" c="dimmed">
          © {YEAR} {BANK_NAME}. All rights reserved.
        </Text>
      </Container>
    </footer>
  )
}
