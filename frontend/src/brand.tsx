/** The bank's name, used in the page title, the top bar and the login screens. */
export const BANK_NAME = 'The Bank of Milk Snatcher Thatcher'

/** Logo and name side by side. */
export function Brand({ size = 32 }: { size?: number }) {
  return (
    <span className="brand">
      <img src="/logo.svg" width={size} height={size} alt="" />
      <strong>{BANK_NAME}</strong>
    </span>
  )
}
