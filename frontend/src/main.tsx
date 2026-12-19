import '@mantine/core/styles.css'
import { Box, MantineProvider } from '@mantine/core'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter, Navigate, Route, Routes } from 'react-router'
import { ApiError, setUnauthorizedHandler } from './api/client'
import { AppLayout } from './AppLayout'
import { Footer } from './Footer'
import { RequireAuth } from './RequireAuth'
import './index.css'
import { theme } from './theme'
import Cards from './pages/Cards'
import Dashboard from './pages/Dashboard'
import Documents from './pages/Documents'
import Insights from './pages/Insights'
import Markets from './pages/Markets'
import Login from './pages/Login'
import Payees from './pages/Payees'
import Privacy from './pages/Privacy'
import Profile from './pages/Profile'
import Register from './pages/Register'

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      // a 4xx will not get better by asking again
      retry: (count, error) => !(error instanceof ApiError && error.status < 500) && count < 2,
    },
  },
})

// session expired mid-use: forget the user, which makes RequireAuth redirect to /login
setUnauthorizedHandler(() => {
  if (queryClient.getQueryData(['me'])) queryClient.setQueryData(['me'], null)
})

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    {/* "auto" follows the system light/dark setting, as the CSS did before */}
    <MantineProvider theme={theme} defaultColorScheme="auto">
    <QueryClientProvider client={queryClient}>
      <BrowserRouter>
        {/* page content grows to fill the window, so the footer sits at the bottom of short pages */}
        <Box mih="100vh" style={{ display: 'flex', flexDirection: 'column' }}>
        <Box component="main" style={{ flex: 1, display: 'flex', flexDirection: 'column' }}>
        <Routes>
          <Route path="/login" element={<Login />} />
          <Route path="/register" element={<Register />} />
          <Route path="/" element={<RequireAuth>{(me) => <AppLayout me={me}><Dashboard me={me} /></AppLayout>}</RequireAuth>} />
          <Route path="/privacy" element={<Privacy />} />
          <Route path="/payees" element={<RequireAuth>{(me) => <AppLayout me={me}><Payees /></AppLayout>}</RequireAuth>} />
          <Route path="/documents" element={<RequireAuth>{(me) => <AppLayout me={me}><Documents /></AppLayout>}</RequireAuth>} />
          <Route path="/cards" element={<RequireAuth>{(me) => <AppLayout me={me}><Cards /></AppLayout>}</RequireAuth>} />
          <Route path="/insights" element={<RequireAuth>{(me) => <AppLayout me={me}><Insights /></AppLayout>}</RequireAuth>} />
          <Route path="/markets" element={<RequireAuth>{(me) => <AppLayout me={me}><Markets /></AppLayout>}</RequireAuth>} />
          <Route path="/profile" element={<RequireAuth>{(me) => <AppLayout me={me}><Profile me={me} /></AppLayout>}</RequireAuth>} />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
        </Box>
        <Footer />
        </Box>
      </BrowserRouter>
    </QueryClientProvider>
    </MantineProvider>
  </StrictMode>,
)
