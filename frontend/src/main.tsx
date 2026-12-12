import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import App from './App'
import CustomerApp from './CustomerApp'
import PlatformAdmin from './PlatformAdmin'
import './index.css'

// ?platform = administrarea platformei, ?app = aplicația clienților, altfel dashboard-ul firmei.
const params = new URLSearchParams(window.location.search)

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    {params.has('platform') ? <PlatformAdmin /> : params.has('app') ? <CustomerApp /> : <App />}
  </StrictMode>,
)
