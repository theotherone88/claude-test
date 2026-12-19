import { Button } from '@mantine/core'

/**
 * Downloads everything stored about the logged-in customer as a JSON file. A plain link: the browser
 * sends the session cookie and saves the response, whose Content-Disposition names the file.
 */
export function DownloadMyData() {
  return (
    <Button component="a" href="/api/me/export" download variant="light">
      Download my data
    </Button>
  )
}
