import qrcode from 'qrcode-generator';
import { useMemo } from 'react';
import Svg, { Path, Rect } from 'react-native-svg';

/** Make the module matrix for a QR code. */
export function qrMatrix(text: string): boolean[][] {
  const qr = qrcode(0, 'M');
  qr.addData(text);
  qr.make();
  const n = qr.getModuleCount();
  return Array.from({ length: n }, (_, r) => Array.from({ length: n }, (_, c) => qr.isDark(r, c)));
}

/** QR code as an SVG path (one path keeps it light). Always black on white so any scanner reads it. */
export function QRCode({ value, size = 180 }: { value: string; size?: number }) {
  const { d, n } = useMemo(() => {
    const m = qrMatrix(value);
    let path = '';
    m.forEach((row, r) => row.forEach((dark, c) => {
      if (dark) path += `M${c} ${r}h1v1h-1z`;
    }));
    return { d: path, n: m.length };
  }, [value]);
  const quiet = 4;
  return (
    <Svg width={size} height={size} viewBox={`${-quiet} ${-quiet} ${n + quiet * 2} ${n + quiet * 2}`}>
      <Rect x={-quiet} y={-quiet} width={n + quiet * 2} height={n + quiet * 2} fill="#FFFFFF" />
      <Path d={d} fill="#000000" />
    </Svg>
  );
}

/** The same QR as an SVG string, for printing. */
export function qrSvgString(value: string, size = 220): string {
  const m = qrMatrix(value);
  const n = m.length;
  let path = '';
  m.forEach((row, r) => row.forEach((dark, c) => {
    if (dark) path += `M${c} ${r}h1v1h-1z`;
  }));
  return `<svg xmlns="http://www.w3.org/2000/svg" width="${size}" height="${size}" viewBox="-4 -4 ${n + 8} ${n + 8}"><rect x="-4" y="-4" width="${n + 8}" height="${n + 8}" fill="#fff"/><path d="${path}" fill="#000"/></svg>`;
}
