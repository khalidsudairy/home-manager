/** True when the web build runs inside a host page (the shared preview) that blocks downloads and printing. */
export function isEmbeddedPreview(): boolean {
  return typeof window !== 'undefined' && !!(window as unknown as { __EMBEDDED_PREVIEW__?: boolean }).__EMBEDDED_PREVIEW__;
}
