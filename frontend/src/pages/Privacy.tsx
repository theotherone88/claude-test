import { Anchor, Box, Container, Group, List, Paper, Stack, Table, Text, Title } from '@mantine/core'
import type { ReactNode } from 'react'
import { Link } from 'react-router'
import { useMe } from '../auth'
import { BANK_NAME, Brand } from '../brand'
import { DownloadMyData } from '../DownloadMyData'
import { AppLayout } from '../AppLayout'

/**
 * Who to contact about data protection. Still to be filled in: GDPR Art. 13 requires the name and
 * contact details of the controller and, where appointed, of the data protection officer.
 */
const DATA_PROTECTION_CONTACT: string | null = null

/** When this policy last changed. */
const UPDATED = 'December 2026'

/**
 * The full privacy policy, readable without logging in. It only describes what this app actually
 * does; keep it in step when that changes (new data, cookies or recipients).
 */
export default function Privacy() {
  const me = useMe()

  const content = (
      <Container size="sm" py={{ base: 'lg', sm: 'xl' }}>
        <Title order={1} size="h2">Privacy policy</Title>
        <Text c="dimmed" size="sm" mt={4} mb="xl">Last updated {UPDATED}</Text>

        <Stack gap="xl">
          <Section title="Who we are">
            <Text>
              {BANK_NAME} is responsible for the personal data described on this page.
            </Text>
            <Text c={DATA_PROTECTION_CONTACT ? undefined : 'dimmed'} fs={DATA_PROTECTION_CONTACT ? undefined : 'italic'}>
              {DATA_PROTECTION_CONTACT ?? 'Contact details for data protection questions will be added here.'}
            </Text>
          </Section>

          <Section title="What we store about you">
            <List spacing={6}>
              <List.Item><b>Your name and email address</b>, which you give us when you sign up. Your email is also your login.</List.Item>
              <List.Item><b>Your password</b>, stored only as a one-way hash. Nobody at the bank can read it.</List.Item>
              <List.Item><b>Your address and occupation</b>, if you choose to add them on your profile.</List.Item>
              <List.Item><b>Your accounts and every transaction</b> on them: amounts, balances, dates, references and, for transfers, the other account.</List.Item>
              <List.Item><b>Your saved payees</b>: the nicknames you chose and their account numbers.</List.Item>
              <List.Item>
                <b>Documents you upload</b>, such as payslips or contracts, with the title, description, category and
                date you give them. Only you can see them; you can delete them at any time.
              </List.Item>
            </List>
          </Section>

          <Section title="Why we use it">
            <List spacing={6}>
              <List.Item>
                To run your accounts and carry out your payments, and to show your details on statements.
                This is needed to provide the service you signed up for (Art. 6(1)(b) GDPR).
              </List.Item>
              <List.Item>
                To keep the records that banking and tax laws require us to keep (Art. 6(1)(c) GDPR).
              </List.Item>
              <List.Item>
                To keep your account secure: checking your password, protecting your requests against
                forgery and limiting how much can be sent to others each day (Art. 6(1)(f) GDPR, our
                legitimate interest in preventing fraud).
              </List.Item>
            </List>
            <Text>We do not sell your data, use it for advertising or build profiles about you.</Text>
          </Section>

          <Section title="Who can see it">
            <List spacing={6}>
              <List.Item>Bank staff with administrator access, where they need it to run the service.</List.Item>
              <List.Item>
                <b>Other customers</b> can pick you as a recipient when sending money. They see your first and
                last name and the type and number of your open accounts, never your email, address, balance or
                transactions.
              </List.Item>
              <List.Item>
                Someone you send money to, or who sends money to you, sees the transfer and its reference on
                their own account.
              </List.Item>
            </List>
          </Section>

          <Section title="Cookies">
            <Text>We only use the two cookies the site needs to work. There are no tracking, analytics or advertising cookies.</Text>
            <Paper withBorder radius="md" style={{ overflow: 'hidden' }}>
              <Table.ScrollContainer minWidth={460}>
              <Table verticalSpacing="xs" fz="sm">
                <Table.Thead>
                  <Table.Tr><Table.Th>Cookie</Table.Th><Table.Th>What it is for</Table.Th><Table.Th>How long</Table.Th></Table.Tr>
                </Table.Thead>
                <Table.Tbody>
                  <Table.Tr>
                    <Table.Td ff="monospace">JSESSIONID</Table.Td>
                    <Table.Td>Keeps you logged in. Scripts cannot read it.</Table.Td>
                    <Table.Td>Until you log out, close the browser or are inactive for 30 minutes</Table.Td>
                  </Table.Tr>
                  <Table.Tr>
                    <Table.Td ff="monospace">XSRF-TOKEN</Table.Td>
                    <Table.Td>Proves that a request really comes from this site, to stop other sites acting in your name.</Table.Td>
                    <Table.Td>Until you close the browser</Table.Td>
                  </Table.Tr>
                </Table.Tbody>
              </Table>
              </Table.ScrollContainer>
            </Paper>
          </Section>

          <Section title="How long we keep it">
            <Text>
              We keep your data while you are a customer. Closed accounts keep their transaction history, because
              statements and the law need it. When you leave, we delete what we no longer need and keep financial
              records only for as long as banking and tax laws require.
            </Text>
          </Section>

          <Section title="Your rights">
            <Text>Under the GDPR you have the right to:</Text>
            <List spacing={6}>
              <List.Item><b>see</b> the data we hold about you, and get a copy of it;</List.Item>
              <List.Item><b>correct</b> it if it is wrong: you can change your name, address and occupation on your profile;</List.Item>
              <List.Item><b>have it deleted</b>, unless we must keep it by law;</List.Item>
              <List.Item><b>restrict</b> how we use it, or <b>object</b> to uses based on our legitimate interest;</List.Item>
              <List.Item><b>take it with you</b> in a machine-readable format;</List.Item>
              <List.Item><b>complain</b> to a data protection supervisory authority, for example the one where you live.</List.Item>
            </List>
          </Section>

          <Section title="Download your data">
            <Text>
              Get everything we store about you in one file: your profile, all your accounts with their full
              history, your saved payees and the details of your uploaded documents (the documents themselves
              you can download from the Documents page). The file is in JSON, a format other services can read. It never
              contains your password.
            </Text>
            {me.data
              ? <Box><DownloadMyData /></Box>
              : <Text><Anchor component={Link} to="/login" state={{ from: '/privacy' }}>Log in</Anchor> to download your data.</Text>}
          </Section>
        </Stack>
      </Container>
  )

  // logged in: the usual top bar and sidebar; otherwise a plain header with a way to log in
  return me.data
    ? <AppLayout me={me.data}>{content}</AppLayout>
    : <><PublicHeader />{content}</>
}

function Section({ title, children }: { title: string; children: ReactNode }) {
  return (
    <section>
      <Title order={2} size="h4" mb="sm">{title}</Title>
      <Stack gap="sm">{children}</Stack>
    </section>
  )
}

/** For visitors who are not logged in: the logo and a way back to the login page. */
function PublicHeader() {
  return (
    <Box component="header" px="lg" py="xs"
         style={{ background: 'var(--mantine-color-default)', borderBottom: '1px solid var(--mantine-color-default-border)' }}>
      <Group justify="space-between">
        <Anchor component={Link} to="/login" underline="never" c="inherit"><Brand /></Anchor>
        <Anchor component={Link} to="/login" size="sm">Log in</Anchor>
      </Group>
    </Box>
  )
}
