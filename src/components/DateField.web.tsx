// Web: use the browser's own date and month pickers (they open the phone's native picker).
import { useState, type CSSProperties } from 'react';
import { View } from 'react-native';

import { useI18n } from '@/i18n';
import { useTheme } from '@/theme/ThemeProvider';
import { FieldError, FieldLabel } from './ui';

type Props = {
  label: string;
  hint?: string;
  value: string;
  onChange: (v: string) => void;
  error?: string;
  mode?: 'date' | 'month';
  nativeID?: string;
};

export function DateField({ label, hint, value, onChange, error, mode = 'date', nativeID }: Props) {
  const { colors, scheme } = useTheme();
  const { lang } = useI18n();
  const [focused, setFocused] = useState(false);
  const style: CSSProperties = {
    height: 50,
    width: '100%',
    boxSizing: 'border-box',
    borderRadius: 12,
    border: `${focused || error ? 2 : 1}px solid ${error ? colors.danger : focused ? colors.ink : colors.lineStrong}`,
    padding: `0 ${focused || error ? 13 : 14}px`,
    fontSize: 16,
    fontFamily: '"Figtree", "IBM Plex Sans Arabic", system-ui, sans-serif',
    color: colors.ink,
    background: colors.bg,
    colorScheme: scheme,
    outline: 'none',
    appearance: 'none',
    WebkitAppearance: 'none',
    display: 'block',
    minWidth: 0,
  };
  return (
    <View>
      <FieldLabel label={label} hint={hint} />
      <input
        id={nativeID}
        type={mode}
        lang={lang}
        value={value}
        onChange={(e) => onChange(e.currentTarget.value)}
        onFocus={() => setFocused(true)}
        onBlur={() => setFocused(false)}
        style={style}
        aria-label={label}
      />
      <FieldError message={error} />
    </View>
  );
}
