// Design tokens. Source of truth: docs/DESIGN.md — keep the two in sync.

export type AccentKey =
  | 'coral'
  | 'tangerine'
  | 'green'
  | 'teal'
  | 'ocean'
  | 'indigo'
  | 'plum'
  | 'graphite';

export type ModePreference = 'system' | 'light' | 'dark';
export type Scheme = 'light' | 'dark';

type AccentValues = {
  accent: string;
  accentEnd: string;
  accentText: string;
  onAccent: string;
};

export const ACCENT_ORDER: AccentKey[] = [
  'coral',
  'tangerine',
  'green',
  'teal',
  'ocean',
  'indigo',
  'plum',
  'graphite',
];

export const ACCENTS: Record<AccentKey, Record<Scheme, AccentValues>> = {
  coral: {
    light: { accent: '#F2545B', accentEnd: '#DC2F62', accentText: '#D83A55', onAccent: '#FFFFFF' },
    dark: { accent: '#F2545B', accentEnd: '#DC2F62', accentText: '#FF6F83', onAccent: '#FFFFFF' },
  },
  tangerine: {
    light: { accent: '#EE6C1F', accentEnd: '#C94A10', accentText: '#B9470C', onAccent: '#FFFFFF' },
    dark: { accent: '#F07A2E', accentEnd: '#CC5216', accentText: '#FF9A57', onAccent: '#FFFFFF' },
  },
  green: {
    light: { accent: '#2C9A5A', accentEnd: '#1D7745', accentText: '#1C7A45', onAccent: '#FFFFFF' },
    dark: { accent: '#2FA562', accentEnd: '#1F7F49', accentText: '#57D08A', onAccent: '#FFFFFF' },
  },
  teal: {
    light: { accent: '#0F9585', accentEnd: '#0A6F66', accentText: '#0B7C70', onAccent: '#FFFFFF' },
    dark: { accent: '#12A08F', accentEnd: '#0B776C', accentText: '#3CCDB8', onAccent: '#FFFFFF' },
  },
  ocean: {
    light: { accent: '#2F7CEB', accentEnd: '#1C5BCB', accentText: '#1F62D1', onAccent: '#FFFFFF' },
    dark: { accent: '#3B86F0', accentEnd: '#2164D6', accentText: '#78AAFF', onAccent: '#FFFFFF' },
  },
  indigo: {
    light: { accent: '#5A5CF0', accentEnd: '#4136C9', accentText: '#4A45DC', onAccent: '#FFFFFF' },
    dark: { accent: '#6466F3', accentEnd: '#4A3FD6', accentText: '#9FA1FF', onAccent: '#FFFFFF' },
  },
  plum: {
    light: { accent: '#A14FCF', accentEnd: '#7B2FA6', accentText: '#8A39B8', onAccent: '#FFFFFF' },
    dark: { accent: '#A85AD6', accentEnd: '#8236AE', accentText: '#CB8CF0', onAccent: '#FFFFFF' },
  },
  graphite: {
    light: { accent: '#3D3D3D', accentEnd: '#1A1A1A', accentText: '#222222', onAccent: '#FFFFFF' },
    dark: { accent: '#EDEDED', accentEnd: '#BDBDBD', accentText: '#F5F5F5', onAccent: '#121212' },
  },
};

export const NEUTRALS: Record<Scheme, Record<'bg' | 'ink' | 'muted' | 'line' | 'lineStrong' | 'soft' | 'shadow' | 'badge' | 'badgeInk', string>> = {
  light: {
    bg: '#FFFFFF',
    ink: '#222222',
    muted: '#6A6A6A',
    line: '#EBEBEB',
    lineStrong: '#DDDDDD',
    soft: '#F4F4F4',
    shadow: 'rgba(0,0,0,0.12)',
    badge: '#FFFFFF',
    badgeInk: '#222222',
  },
  dark: {
    bg: '#121212',
    ink: '#F5F5F5',
    muted: '#A3A3A3',
    line: '#262626',
    lineStrong: '#3A3A3A',
    soft: '#1F1F1F',
    shadow: 'rgba(0,0,0,0.55)',
    badge: '#FFFFFF',
    badgeInk: '#222222',
  },
};

// Status colors are separate from the accent so "overdue" never changes with the user's color.
export const STATUS: Record<Scheme, Record<'danger' | 'dangerSoft' | 'warning' | 'warningSoft' | 'success' | 'successSoft', string>> = {
  light: {
    danger: '#C62F2F',
    dangerSoft: '#FDE8E8',
    warning: '#9A5800',
    warningSoft: '#FDF0DC',
    success: '#1E7B45',
    successSoft: '#E3F4EA',
  },
  dark: {
    danger: '#FF7A7A',
    dangerSoft: '#3A1C1C',
    warning: '#F2B24C',
    warningSoft: '#3A2C14',
    success: '#4CC38A',
    successSoft: '#173226',
  },
};

export const RADIUS = {
  photo: 14,
  card: 14,
  tile: 12,
  button: 10,
  sheet: 24,
  pill: 999,
} as const;

export const SPACE = {
  xs: 4,
  sm: 8,
  md: 12,
  lg: 16,
  xl: 20,
  xxl: 24,
  xxxl: 32,
} as const;

export const SCREEN_PADDING = 20;

export type Colors = (typeof NEUTRALS)['light'] & (typeof STATUS)['light'] & AccentValues;

export function buildColors(scheme: Scheme, accent: AccentKey): Colors {
  return { ...NEUTRALS[scheme], ...STATUS[scheme], ...ACCENTS[accent][scheme] };
}

// Soft "photo" gradients used where a real photo is missing (avatars, cards).
export const PHOTO_GRADIENTS: [string, string][] = [
  ['#A3C6E3', '#3A6890'],
  ['#E2D3BF', '#8A735C'],
  ['#B9D7B0', '#4F7A47'],
  ['#E7C2C8', '#9A5662'],
  ['#CFC6E8', '#5E5490'],
  ['#E9D7A8', '#9A7A2E'],
  ['#BFD9D6', '#3E7570'],
  ['#D9CFC6', '#6E6258'],
];
