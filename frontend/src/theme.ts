import { type MantineColorsTuple, createTheme } from '@mantine/core'

/** The app's accent blue (#2f5bd3 at shade 6), lightest to darkest. */
const bank: MantineColorsTuple = [
  '#ebf0fc', '#d4def8', '#a8bdf1', '#7b9aea', '#557ce3',
  '#3e68dc', '#2f5bd3', '#254bb3', '#1d3c91', '#152d6f',
]

/** Dark mode surfaces, matching the dashboard's existing dark colours (body #12161c, cards #1b2129). */
const dark: MantineColorsTuple = [
  '#e6e9ee', '#c4cad4', '#98a2b3', '#6b7584', '#3a4350',
  '#2c343f', '#1b2129', '#12161c', '#0d1015', '#08090c',
]

export const theme = createTheme({
  primaryColor: 'bank',
  primaryShade: { light: 6, dark: 4 },
  colors: { bank, dark },
  fontFamily: "system-ui, -apple-system, 'Segoe UI', Roboto, sans-serif",
  headings: { fontFamily: "system-ui, -apple-system, 'Segoe UI', Roboto, sans-serif" },
  defaultRadius: 'md',
})
