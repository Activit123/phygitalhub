import { useEffect, useState } from 'react'
import QRCode from 'qrcode'

/** Cod QR generat local, în browser (nu trimitem codul nicăieri). */
export default function Qr({ value, size = 180 }: { value: string; size?: number }) {
  const [src, setSrc] = useState<string | null>(null)
  useEffect(() => {
    QRCode.toDataURL(value, { width: size * 2, margin: 1 }).then(setSrc).catch(() => setSrc(null))
  }, [value, size])
  return src ? <img src={src} width={size} height={size} alt={`Cod QR ${value}`} className="qr" /> : null
}
