// Web: load the fonts from Google Fonts with a stylesheet link instead of bundling font files.
const HREF =
  'https://fonts.googleapis.com/css2?family=Figtree:wght@400;500;600;700;800&family=IBM+Plex+Sans+Arabic:wght@400;500;600;700&display=swap';

let injected = false;

export function useAppFonts(): boolean {
  if (!injected && typeof document !== 'undefined') {
    injected = true;
    try {
      const pre1 = document.createElement('link');
      pre1.rel = 'preconnect';
      pre1.href = 'https://fonts.googleapis.com';
      const pre2 = document.createElement('link');
      pre2.rel = 'preconnect';
      pre2.href = 'https://fonts.gstatic.com';
      pre2.crossOrigin = 'anonymous';
      const link = document.createElement('link');
      link.rel = 'stylesheet';
      link.href = HREF;
      document.head.append(pre1, pre2, link);
    } catch {
      // Fall back to system fonts.
    }
  }
  return true;
}
