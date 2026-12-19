import { Group, Text } from '@mantine/core'

/** The bank's name, used in the page title, the top bar and the login screens. */
export const BANK_NAME = 'The Bank of Milk Snatcher Thatcher'

/** Logo and name side by side. The name wraps onto two lines where there is no room for one. */
export function Brand({ size = 32 }: { size?: number }) {
  return (
    <Group gap="sm" wrap="nowrap">
      <img src="/logo.svg" width={size} height={size} alt="" style={{ display: 'block', flex: 'none' }} />
      <Text fw={700} fz={{ base: 'sm', xs: 'md' }} lh={1.25} style={{ textWrap: 'balance' }}>{BANK_NAME}</Text>
    </Group>
  )
}
