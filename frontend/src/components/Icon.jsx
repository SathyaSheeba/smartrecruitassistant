const paths = {
  logo: 'M4 14c2.5-6 5-9 8-9s5.5 3 8 9M8 14c1.2-3 2.4-4.5 4-4.5S14.8 11 16 14',
  search: 'M11 18a7 7 0 1 1 0-14 7 7 0 0 1 0 14Zm5.2-1.8 4 4',
  dashboard: 'M4 11.5 12 4l8 7.5V20a1 1 0 0 1-1 1h-5v-6H10v6H5a1 1 0 0 1-1-1v-8.5Z',
  jobs: 'M8 7V6a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v1M5 7h14v12H5V7Z',
  candidates: 'M12 12a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7Zm-7 8a7 7 0 0 1 14 0',
  interview: 'M8 7h8M8 12h5M6 4h12v16H6V4Z',
  offers: 'M7 4h10v16l-5-3-5 3V4Z',
  analytics: 'M5 19V9m7 10V5m7 14v-7',
  insights: 'M12 3v3M12 18v3M4.9 6.5l2.1 2.1M17 15.4l2.1 2.1M3 12h3M18 12h3M4.9 17.5 7 15.4M17 8.6l2.1-2.1M12 8.5A3.5 3.5 0 1 0 12 15a3.5 3.5 0 0 0 0-6.5Z',
  matching: 'M8 8h8v8H8V8Zm-3 3h3m8 0h3M11 5v3m0 8v3',
  follow: 'M12 7v5l3 2M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18Z',
  settings: 'M12 15.5A3.5 3.5 0 1 0 12 8.5a3.5 3.5 0 0 0 0 7Zm8-3.5-.9-.5.2-1.6-1.6-.9-.9-1.4-1.6.4L13.5 4h-3l-.7 1.6-1.6-.4-.9 1.4-1.6.9.2 1.6L4 12l.9.5-.2 1.6 1.6.9.9 1.4 1.6-.4.7 1.6h3l.7-1.6 1.6.4.9-1.4 1.6-.9-.2-1.6L20 12Z',
  feedback: 'M5 6h14v10H9l-4 3V6Z',
  spark: 'M12 3l1.4 4.2L18 8.5l-4.6 1.3L12 14l-1.4-4.2L6 8.5l4.6-1.3L12 3Z',
  more: 'M6 12h.01M12 12h.01M18 12h.01',
  video: 'M4 8h10v8H4V8Zm10 3 6-3v8l-6-3',
  user: 'M12 12a3.2 3.2 0 1 0 0-6.4A3.2 3.2 0 0 0 12 12Zm-6 8a6 6 0 0 1 12 0',
  bell: 'M6 16h12l-1.2-2V10a4.8 4.8 0 1 0-9.6 0v4L6 16Zm4 2a2 2 0 0 0 4 0',
  plus: 'M12 6v12M6 12h12',
  mail: 'M4 7h16v10H4V7Zm0 0 8 6 8-6',
  architecture: 'M4 6h7v12H4V6Zm9 0h7v5h-7V6Zm0 7h7v5h-7v-5Z'
}

export default function Icon({ name, size = 18 }) {
  return (
    <svg width={size} height={size} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d={paths[name] || paths.dashboard} />
    </svg>
  )
}
