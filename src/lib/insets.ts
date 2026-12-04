import { useSafeAreaInsets, type EdgeInsets } from 'react-native-safe-area-context';

const ZERO: EdgeInsets = { top: 0, bottom: 0, left: 0, right: 0 };

/**
 * Safe-area insets for the app's own layout. When the web build is embedded in a host page that
 * already pads for the phone's notch and home bar, the host sets window.__EMBEDDED_PREVIEW__ and
 * we return zero so the space isn't added twice.
 */
export function useInsets(): EdgeInsets {
  const insets = useSafeAreaInsets();
  if (typeof window !== 'undefined' && (window as unknown as { __EMBEDDED_PREVIEW__?: boolean }).__EMBEDDED_PREVIEW__) {
    return ZERO;
  }
  return insets;
}
