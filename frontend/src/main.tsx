import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import App from './App'
import PlatformAdmin from './PlatformAdmin'
import './index.css'

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    {new URLSearchParams(window.location.search).has('platform') ? <PlatformAdmin /> : <App />}
  </StrictMode>,
)
