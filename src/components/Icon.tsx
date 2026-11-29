import Svg, { Circle, Path, Rect } from 'react-native-svg';

import { useI18n } from '@/i18n';

const PATHS = {
  home: ['M3.5 10.5 12 3.5l8.5 7V20a1 1 0 0 1-1 1H15v-6H9v6H4.5a1 1 0 0 1-1-1z'],
  users: ['M16 19.5v-1a3.5 3.5 0 0 0-3.5-3.5h-5A3.5 3.5 0 0 0 4 18.5v1', 'M17 11.2a3 3 0 1 0 0-6', 'M20.5 19.5v-1a3.5 3.5 0 0 0-2.6-3.4'],
  receipt: ['M6 3h12v18l-3-2-3 2-3-2-3 2z', 'M9 8h6M9 12h6'],
  box: ['m3.5 7.5 8.5-4 8.5 4-8.5 4z', 'M3.5 7.5v9l8.5 4 8.5-4v-9M12 11.5v9'],
  user: ['M4.5 20.5a7.5 7.5 0 0 1 15 0'],
  grid: [],
  leaf: ['M5 19c0-8 5-13.5 14.5-14 0 9.5-5.5 14-14.5 14z', 'm5 19 8.5-8.5'],
  building: ['M4 21V5a1 1 0 0 1 1-1h8a1 1 0 0 1 1 1v16', 'M14 10h5a1 1 0 0 1 1 1v10', 'M3 21h18', 'M8 8h2M8 12h2M8 16h2'],
  tent: ['M3 20 12 4l9 16z', 'M12 4v16', 'm9 20 3-6 3 6'],
  plus: ['M12 5v14M5 12h14'],
  check: ['m6 12.5 4 4 8-9'],
  x: ['M6 6l12 12M18 6 6 18'],
  chevronRight: ['m9.5 6 6 6-6 6'],
  chevronLeft: ['m14.5 6-6 6 6 6'],
  chevronDown: ['m6 9.5 6 6 6-6'],
  edit: ['M4 20h4L19 9a2.8 2.8 0 0 0-4-4L4 16z', 'm13.5 6.5 4 4'],
  bell: ['M6.5 16v-5a5.5 5.5 0 0 1 11 0v5l1.5 2h-14z', 'M10 20.5a2 2 0 0 0 4 0'],
  wallet: ['M4 7.5A2.5 2.5 0 0 1 6.5 5H18v3', 'M4 7.5V18a2 2 0 0 0 2 2h13a1 1 0 0 0 1-1v-9a1 1 0 0 0-1-1H6.5A2.5 2.5 0 0 1 4 7.5z', 'M16 14.5h.01'],
  chart: ['M4 20V4', 'M4 20h16', 'm7 15 4-4 3 3 5-6'],
  coins: ['M4 7c0-1.7 3.1-3 7-3s7 1.3 7 3-3.1 3-7 3-7-1.3-7-3z', 'M4 7v5c0 1.7 3.1 3 7 3s7-1.3 7-3V7', 'M4 12v5c0 1.7 3.1 3 7 3s7-1.3 7-3v-5'],
  gift: ['M4 11h16v9a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1z', 'M3 7h18v4H3z', 'M12 7v14', 'M12 7S10.5 3 8 3.8C6 4.5 7 7 12 7zM12 7s1.5-4 4-3.2c2 .7 1 3.2-4 3.2z'],
  doc: ['M7 3h7l4.5 4.5V20a1 1 0 0 1-1 1H7a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1z', 'M14 3v4.5h4.5M9 12.5h6M9 16h6'],
  idCard: ['M3.5 6.5a1 1 0 0 1 1-1h15a1 1 0 0 1 1 1v11a1 1 0 0 1-1 1h-15a1 1 0 0 1-1-1z', 'M13 10h4.5M13 13.5h3', 'M5.5 16a3 3 0 0 1 5 0'],
  passport: ['M6 3h11a1 1 0 0 1 1 1v16a1 1 0 0 1-1 1H6a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1z', 'M9 17h5'],
  plane: ['M10.5 13 4 11l1.5-1.5 7 .5 4.5-4.5a1.8 1.8 0 0 1 2.5 2.5L15 12.5l.5 7L14 21l-2-6.5-3 3v2.5L7.5 21 6 18l-3-1.5L4.5 15H7z'],
  shield: ['M12 3.5 19 6v5.5c0 4.5-3 7.6-7 9-4-1.4-7-4.5-7-9V6z'],
  pulse: ['M3 12h4l2-5 4 10 2-5h6'],
  stamp: ['M9 13V9a3 3 0 1 1 6 0v4', 'M5 13h14v4H5z', 'M5 20h14'],
  calendar: ['M4.5 6.5a1 1 0 0 1 1-1h13a1 1 0 0 1 1 1v13a1 1 0 0 1-1 1h-13a1 1 0 0 1-1-1z', 'M4.5 10h15M8.5 3.5v4M15.5 3.5v4'],
  globe: ['M3.5 12a8.5 8.5 0 1 0 17 0 8.5 8.5 0 1 0-17 0', 'M3.5 12h17', 'M12 3.5c2.5 2.5 3.5 5.5 3.5 8.5s-1 6-3.5 8.5c-2.5-2.5-3.5-5.5-3.5-8.5s1-6 3.5-8.5z'],
  palette: ['M12 3.5a8.5 8.5 0 0 0 0 17c1.2 0 1.8-.8 1.8-1.7 0-1.1-.9-1.4-.9-2.4 0-.9.7-1.6 1.6-1.6h2a4 4 0 0 0 4-4c0-4.2-3.8-7.3-8.5-7.3z'],
  logout: ['M14 4h4a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1h-4', 'M10 16.5 5.5 12 10 7.5M5.5 12H15'],
  refresh: ['M19.5 12a7.5 7.5 0 1 1-2.2-5.3', 'M19.5 4.5v4h-4'],
  phone: ['M5 4h3.5l1.5 4-2 1.5a10 10 0 0 0 6.5 6.5L16 14l4 1.5V19a1.5 1.5 0 0 1-1.5 1.5A15.5 15.5 0 0 1 3.5 5.5 1.5 1.5 0 0 1 5 4z'],
  flag: ['M5 21V4', 'M5 4h11l-2 4 2 4H5'],
  upload: ['M12 15V4.5M7.5 9 12 4.5 16.5 9', 'M5 15v4a1 1 0 0 0 1 1h12a1 1 0 0 0 1-1v-4'],
  minus: ['M5 12h14'],
  alert: ['M12 4 2.5 20h19z', 'M12 10v4.5M12 17.5h.01'],
  clock: ['M3.5 12a8.5 8.5 0 1 0 17 0 8.5 8.5 0 1 0-17 0', 'M12 7.5V12l3 2'],
  lock: ['M6 11h12v9H6z', 'M8.5 11V8a3.5 3.5 0 0 1 7 0v3'],
  mail: ['M3.5 6h17v12h-17z', 'm4 6.5 8 6.5 8-6.5'],
} as const;

export type IconName = keyof typeof PATHS;

// Icons that point a direction and should mirror in right-to-left layouts.
const DIRECTIONAL = new Set<IconName>(['chevronRight', 'chevronLeft', 'logout']);

type Props = { name: IconName; size?: number; color: string; strokeWidth?: number };

export function Icon({ name, size = 22, color, strokeWidth = 1.8 }: Props) {
  const { isRTL } = useI18n();
  const flip = isRTL && DIRECTIONAL.has(name);
  return (
    <Svg
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke={color}
      strokeWidth={strokeWidth}
      strokeLinecap="round"
      strokeLinejoin="round"
      style={flip ? { transform: [{ scaleX: -1 }] } : undefined}
    >
      {name === 'grid' ? (
        <>
          <Rect x={4} y={4} width={6.5} height={6.5} rx={1.6} />
          <Rect x={13.5} y={4} width={6.5} height={6.5} rx={1.6} />
          <Rect x={4} y={13.5} width={6.5} height={6.5} rx={1.6} />
          <Rect x={13.5} y={13.5} width={6.5} height={6.5} rx={1.6} />
        </>
      ) : null}
      {name === 'user' ? <Circle cx={12} cy={8.5} r={3.8} /> : null}
      {name === 'users' ? <Circle cx={10} cy={8} r={3.5} /> : null}
      {name === 'passport' ? <Circle cx={11.5} cy={10.5} r={3} /> : null}
      {name === 'idCard' ? <Circle cx={8} cy={11} r={1.8} /> : null}
      {PATHS[name].map((d, i) => (
        <Path key={i} d={d} />
      ))}
    </Svg>
  );
}
