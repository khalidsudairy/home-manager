// Shared building blocks. Every color comes from the theme so light, dark and all 8 accents work.

import { LinearGradient } from 'expo-linear-gradient';
import { useState, type ReactNode } from 'react';
import {
  Platform,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  View,
  type KeyboardTypeOptions,
  type StyleProp,
  type TextStyle,
  type ViewStyle,
} from 'react-native';
import { useInsets as useSafeAreaInsets } from '@/lib/insets';

import { useI18n } from '@/i18n';
import { fontFor, type Weight } from '@/theme/fonts';
import { useTheme } from '@/theme/ThemeProvider';
import { PHOTO_GRADIENTS, RADIUS, SCREEN_PADDING, type Colors } from '@/theme/tokens';
import { Icon, type IconName } from './Icon';

export const MAX_CONTENT_WIDTH = 640;

/* ---------- Text ---------- */

const VARIANTS = {
  display: { size: 30, line: 36, weight: 800 },
  title: { size: 28, line: 34, weight: 800 },
  h2: { size: 22, line: 28, weight: 800 },
  h3: { size: 18, line: 24, weight: 700 },
  body: { size: 15, line: 21, weight: 400 },
  bodyStrong: { size: 15, line: 21, weight: 700 },
  sub: { size: 13.5, line: 19, weight: 400 },
  subStrong: { size: 13.5, line: 19, weight: 600 },
  caption: { size: 12, line: 16, weight: 600 },
  tiny: { size: 10.5, line: 13, weight: 600 },
} as const satisfies Record<string, { size: number; line: number; weight: Weight }>;

export type TextVariant = keyof typeof VARIANTS;

type AppTextProps = {
  variant?: TextVariant;
  color?: keyof Colors;
  weight?: Weight;
  align?: TextStyle['textAlign'];
  numberOfLines?: number;
  tabular?: boolean;
  style?: StyleProp<TextStyle>;
  children: ReactNode;
};

export function AppText({ variant = 'body', color = 'ink', weight, align, numberOfLines, tabular, style, children }: AppTextProps) {
  const { colors } = useTheme();
  const { lang } = useI18n();
  const v = VARIANTS[variant];
  return (
    <Text
      numberOfLines={numberOfLines}
      style={[
        fontFor(weight ?? v.weight, lang),
        { fontSize: v.size, lineHeight: lang === 'ar' ? Math.round(v.line * 1.15) : v.line, color: colors[color] },
        align ? { textAlign: align } : Platform.OS === 'web' ? { textAlign: lang === 'ar' ? 'right' : 'left' } : null,
        tabular ? { fontVariant: ['tabular-nums'] } : null,
        style,
      ]}
    >
      {children}
    </Text>
  );
}

/* ---------- Layout ---------- */

export function Tap({
  onPress,
  children,
  style,
  disabled,
  accessibilityLabel,
}: {
  onPress?: () => void;
  children: ReactNode;
  style?: StyleProp<ViewStyle>;
  disabled?: boolean;
  accessibilityLabel?: string;
}) {
  return (
    <Pressable
      onPress={onPress}
      disabled={disabled || !onPress}
      accessibilityRole={onPress ? 'button' : undefined}
      accessibilityLabel={accessibilityLabel}
      hitSlop={6}
      style={({ pressed }) => [style, pressed && onPress ? { opacity: 0.6 } : null]}
    >
      {children}
    </Pressable>
  );
}

/** A scrolling screen with the top safe area handled and content capped to a readable width on big screens. */
export function Screen({
  children,
  footer,
  padTop = true,
  contentStyle,
}: {
  children: ReactNode;
  footer?: ReactNode;
  padTop?: boolean;
  contentStyle?: StyleProp<ViewStyle>;
}) {
  const { colors } = useTheme();
  const insets = useSafeAreaInsets();
  return (
    <View style={{ flex: 1, backgroundColor: colors.bg }}>
      <ScrollView
        style={{ flex: 1 }}
        contentContainerStyle={{ paddingTop: padTop ? insets.top + 8 : 0, paddingBottom: 32 }}
        keyboardShouldPersistTaps="handled"
      >
        <View style={[styles.contentWidth, contentStyle]}>{children}</View>
      </ScrollView>
      {footer}
    </View>
  );
}

export function Pad({ children, style }: { children: ReactNode; style?: StyleProp<ViewStyle> }) {
  return <View style={[{ paddingHorizontal: SCREEN_PADDING }, style]}>{children}</View>;
}

export function Divider({ inset = 0, style }: { inset?: number; style?: StyleProp<ViewStyle> }) {
  const { colors } = useTheme();
  return <View style={[{ height: StyleSheet.hairlineWidth * 2, backgroundColor: colors.line, marginStart: inset }, style]} />;
}

export function Row({ children, gap = 8, style, align = 'center' }: { children: ReactNode; gap?: number; style?: StyleProp<ViewStyle>; align?: ViewStyle['alignItems'] }) {
  return <View style={[{ flexDirection: 'row', alignItems: align, gap }, style]}>{children}</View>;
}

/* ---------- Buttons ---------- */

export function PrimaryButton({
  label,
  onPress,
  disabled,
  icon,
  style,
}: {
  label: string;
  onPress: () => void;
  disabled?: boolean;
  icon?: IconName | string;
  style?: StyleProp<ViewStyle>;
}) {
  const { colors } = useTheme();
  const { isRTL } = useI18n();
  return (
    <Tap onPress={onPress} disabled={disabled} style={[{ opacity: disabled ? 0.45 : 1 }, style]} accessibilityLabel={label}>
      <LinearGradient
        colors={[colors.accent, colors.accentEnd]}
        start={{ x: isRTL ? 1 : 0, y: 0 }}
        end={{ x: isRTL ? 0 : 1, y: 0 }}
        style={styles.primaryButton}
      >
        {icon ? <Icon name={icon} size={18} color={colors.onAccent} strokeWidth={2.2} /> : null}
        <AppText variant="bodyStrong" style={{ color: colors.onAccent, fontSize: 16 }}>
          {label}
        </AppText>
      </LinearGradient>
    </Tap>
  );
}

export function SecondaryButton({
  label,
  onPress,
  icon,
  tone = 'ink',
  style,
}: {
  label: string;
  onPress: () => void;
  icon?: IconName | string;
  tone?: 'ink' | 'danger';
  style?: StyleProp<ViewStyle>;
}) {
  const { colors } = useTheme();
  const color = tone === 'danger' ? colors.danger : colors.ink;
  return (
    <Tap onPress={onPress} style={style} accessibilityLabel={label}>
      <View style={[styles.secondaryButton, { borderColor: tone === 'danger' ? colors.danger : colors.ink }]}>
        {icon ? <Icon name={icon} size={18} color={color} strokeWidth={2} /> : null}
        <AppText variant="bodyStrong" style={{ color }}>
          {label}
        </AppText>
      </View>
    </Tap>
  );
}

export function RoundButton({
  icon,
  onPress,
  label,
  variant = 'soft',
  size = 38,
}: {
  icon: IconName | string;
  onPress?: () => void;
  label: string;
  variant?: 'soft' | 'float' | 'outline';
  size?: number;
}) {
  const { colors } = useTheme();
  const bg = variant === 'float' ? colors.badge : variant === 'soft' ? colors.soft : colors.bg;
  const fg = variant === 'float' ? colors.badgeInk : colors.ink;
  return (
    <Tap onPress={onPress} accessibilityLabel={label}>
      <View
        style={[
          {
            width: size,
            height: size,
            borderRadius: size / 2,
            backgroundColor: bg,
            alignItems: 'center',
            justifyContent: 'center',
          },
          variant === 'outline' ? { borderWidth: 1, borderColor: colors.lineStrong } : null,
          variant === 'float' ? styles.floatShadow : null,
        ]}
      >
        <Icon name={icon} size={18} color={fg} strokeWidth={2.1} />
      </View>
    </Tap>
  );
}

export function TextLink({ label, onPress, color = 'ink' }: { label: string; onPress: () => void; color?: keyof Colors }) {
  return (
    <Tap onPress={onPress} accessibilityLabel={label}>
      <AppText variant="subStrong" color={color} style={{ textDecorationLine: 'underline' }}>
        {label}
      </AppText>
    </Tap>
  );
}

/* ---------- Small pieces ---------- */

export type Tone = 'danger' | 'warning' | 'success' | 'neutral' | 'accent';

export function Badge({ label, tone = 'neutral', icon }: { label: string; tone?: Tone; icon?: IconName | string }) {
  const { colors } = useTheme();
  const map: Record<Tone, [string, string]> = {
    danger: [colors.dangerSoft, colors.danger],
    warning: [colors.warningSoft, colors.warning],
    success: [colors.successSoft, colors.success],
    neutral: [colors.soft, colors.muted],
    accent: [colors.soft, colors.accentText],
  };
  const [bg, fg] = map[tone];
  return (
    <View style={[styles.badge, { backgroundColor: bg }]}>
      {icon ? <Icon name={icon} size={12} color={fg} strokeWidth={2.4} /> : null}
      <AppText variant="caption" style={{ color: fg }} numberOfLines={1}>
        {label}
      </AppText>
    </View>
  );
}

export function initials(name: string) {
  const parts = name.trim().split(/\s+/).filter(Boolean);
  if (parts.length === 0) return '?';
  const first = parts[0][0] ?? '';
  const last = parts.length > 1 ? parts[parts.length - 1][0] ?? '' : '';
  return (first + last).toUpperCase();
}

export function Avatar({ name, hue, size = 48 }: { name: string; hue: number; size?: number }) {
  const [a, b] = PHOTO_GRADIENTS[Math.abs(hue) % PHOTO_GRADIENTS.length];
  return (
    <LinearGradient
      colors={[a, b]}
      start={{ x: 0.1, y: 0 }}
      end={{ x: 0.9, y: 1 }}
      style={{ width: size, height: size, borderRadius: size / 2, alignItems: 'center', justifyContent: 'center' }}
    >
      <AppText variant="bodyStrong" style={{ color: '#FFFFFF', fontSize: size * 0.36, lineHeight: size * 0.44 }}>
        {initials(name)}
      </AppText>
    </LinearGradient>
  );
}

export function IconTile({ icon, tone = 'neutral', size = 46 }: { icon: IconName | string; tone?: Tone; size?: number }) {
  const { colors } = useTheme();
  const map: Record<Tone, [string, string]> = {
    danger: [colors.dangerSoft, colors.danger],
    warning: [colors.warningSoft, colors.warning],
    success: [colors.successSoft, colors.success],
    neutral: [colors.soft, colors.ink],
    accent: [colors.soft, colors.accentText],
  };
  const [bg, fg] = map[tone];
  return (
    <View style={{ width: size, height: size, borderRadius: RADIUS.tile, backgroundColor: bg, alignItems: 'center', justifyContent: 'center' }}>
      <Icon name={icon} size={22} color={fg} />
    </View>
  );
}

export function SectionHeader({ title, action, onAction }: { title: string; action?: string; onAction?: () => void }) {
  return (
    <Row style={{ justifyContent: 'space-between', marginTop: 24, marginBottom: 12 }}>
      <AppText variant="h3" style={{ flexShrink: 1 }}>
        {title}
      </AppText>
      {action && onAction ? <TextLink label={action} onPress={onAction} /> : null}
    </Row>
  );
}

export function ListRow({
  left,
  title,
  subtitle,
  right,
  onPress,
  chevron,
  divider,
  below,
}: {
  left?: ReactNode;
  title: string;
  subtitle?: string;
  right?: ReactNode;
  onPress?: () => void;
  chevron?: boolean;
  divider?: boolean;
  below?: ReactNode;
}) {
  const { colors } = useTheme();
  return (
    <Tap onPress={onPress} accessibilityLabel={title}>
      <View style={[styles.listRow, divider ? { borderTopWidth: 1, borderTopColor: colors.line } : null]}>
        {left}
        <View style={{ flex: 1, minWidth: 0, gap: 2 }}>
          <AppText variant="bodyStrong" numberOfLines={2}>
            {title}
          </AppText>
          {subtitle ? (
            <AppText variant="sub" color="muted" numberOfLines={2}>
              {subtitle}
            </AppText>
          ) : null}
          {below}
        </View>
        {right ? <View style={{ alignSelf: 'center', alignItems: 'flex-end' }}>{right}</View> : null}
        {chevron ? <Icon name="chevronRight" size={18} color={colors.muted} strokeWidth={2} /> : null}
      </View>
    </Tap>
  );
}

export function StatStrip({ items }: { items: { label: string; value: string; tone?: 'danger' | 'success' }[] }) {
  const { colors } = useTheme();
  return (
    <View style={[styles.statStrip, { borderColor: colors.lineStrong }]}>
      {items.map((item, i) => (
        <View
          key={item.label}
          style={[styles.statCell, i > 0 ? { borderStartWidth: 1, borderStartColor: colors.line } : null]}
        >
          <AppText
            variant="bodyStrong"
            tabular
            align="center"
            numberOfLines={1}
            style={{ fontSize: 16, color: item.tone ? colors[item.tone] : colors.ink }}
          >
            {item.value}
          </AppText>
          <AppText variant="caption" color="muted" align="center" weight={500} numberOfLines={2}>
            {item.label}
          </AppText>
        </View>
      ))}
    </View>
  );
}

/** Underlined tabs, like Airbnb's category row. */
export function UnderlineTabs<T extends string>({
  items,
  value,
  onChange,
}: {
  items: { value: T; label: string; icon?: IconName | string }[];
  value: T;
  onChange: (v: T) => void;
}) {
  const { colors } = useTheme();
  return (
    <View>
      <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={{ paddingHorizontal: SCREEN_PADDING, gap: 24 }}>
        {items.map((item) => {
          const active = item.value === value;
          return (
            <Tap key={item.value} onPress={() => onChange(item.value)} accessibilityLabel={item.label}>
              <View style={{ alignItems: 'center', gap: 6, paddingTop: 6, paddingBottom: 10 }}>
                {item.icon ? <Icon name={item.icon} size={24} color={active ? colors.ink : colors.muted} strokeWidth={1.7} /> : null}
                <AppText variant="caption" style={{ color: active ? colors.ink : colors.muted }}>
                  {item.label}
                </AppText>
                <View style={{ position: 'absolute', bottom: 0, start: 0, end: 0, height: 2, borderRadius: 2, backgroundColor: active ? colors.ink : 'transparent' }} />
              </View>
            </Tap>
          );
        })}
      </ScrollView>
      <Divider />
    </View>
  );
}

export function ChoiceChips<T extends string>({
  options,
  value,
  onChange,
}: {
  options: { value: T; label: string; icon?: IconName | string }[];
  value: T | T[];
  onChange: (v: T) => void;
}) {
  const { colors } = useTheme();
  const selected = (v: T) => (Array.isArray(value) ? value.includes(v) : value === v);
  return (
    <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: 8 }}>
      {options.map((o) => {
        const on = selected(o.value);
        return (
          <Tap key={o.value} onPress={() => onChange(o.value)} accessibilityLabel={o.label}>
            <View
              style={[
                styles.chip,
                { borderColor: on ? colors.ink : colors.lineStrong, borderWidth: on ? 2 : 1, paddingHorizontal: on ? 13 : 14 },
              ]}
            >
              {o.icon ? <Icon name={o.icon} size={16} color={colors.ink} /> : null}
              <AppText variant="subStrong">{o.label}</AppText>
            </View>
          </Tap>
        );
      })}
    </View>
  );
}

export function ProgressBar({ fraction }: { fraction: number }) {
  const { colors } = useTheme();
  const f = Math.max(0, Math.min(1, fraction));
  return (
    <View style={{ height: 6, borderRadius: 3, backgroundColor: colors.soft, overflow: 'hidden' }}>
      <LinearGradient
        colors={[colors.accent, colors.accentEnd]}
        start={{ x: 0, y: 0 }}
        end={{ x: 1, y: 0 }}
        style={{ width: `${f * 100}%`, height: '100%', borderRadius: 3 }}
      />
    </View>
  );
}

export function EmptyState({ icon, title, body, action }: { icon: IconName | string; title: string; body: string; action?: ReactNode }) {
  return (
    <View style={{ alignItems: 'center', paddingVertical: 40, paddingHorizontal: 24, gap: 10 }}>
      <IconTile icon={icon} size={56} />
      <AppText variant="h3" align="center">
        {title}
      </AppText>
      <AppText variant="sub" color="muted" align="center" style={{ maxWidth: 320 }}>
        {body}
      </AppText>
      {action}
    </View>
  );
}

export function Note({ children, tone = 'neutral' }: { children: ReactNode; tone?: 'neutral' | 'warning' }) {
  const { colors } = useTheme();
  return (
    <View style={{ backgroundColor: tone === 'warning' ? colors.warningSoft : colors.soft, borderRadius: RADIUS.card, padding: 14 }}>
      <AppText variant="sub" style={{ color: tone === 'warning' ? colors.warning : colors.muted }}>
        {children}
      </AppText>
    </View>
  );
}

/* ---------- Form fields ---------- */

export function FieldLabel({ label, hint }: { label: string; hint?: string }) {
  return (
    <View style={{ gap: 2, marginBottom: 8 }}>
      <AppText variant="subStrong">{label}</AppText>
      {hint ? (
        <AppText variant="caption" color="muted" weight={400}>
          {hint}
        </AppText>
      ) : null}
    </View>
  );
}

export function FieldError({ message }: { message?: string }) {
  if (!message) return null;
  return (
    <AppText variant="caption" color="danger" style={{ marginTop: 6 }}>
      {message}
    </AppText>
  );
}

export function TextField({
  label,
  hint,
  value,
  onChangeText,
  placeholder,
  keyboardType,
  secureTextEntry,
  autoCapitalize = 'sentences',
  error,
  suffix,
  multiline,
  editable = true,
  nativeID,
}: {
  label: string;
  hint?: string;
  value: string;
  onChangeText: (v: string) => void;
  placeholder?: string;
  keyboardType?: KeyboardTypeOptions;
  secureTextEntry?: boolean;
  autoCapitalize?: 'none' | 'sentences' | 'words' | 'characters';
  error?: string;
  suffix?: string;
  multiline?: boolean;
  editable?: boolean;
  nativeID?: string;
}) {
  const { colors } = useTheme();
  const { lang, isRTL } = useI18n();
  const [focused, setFocused] = useState(false);
  return (
    <View>
      <FieldLabel label={label} hint={hint} />
      <View
        style={[
          styles.inputBox,
          {
            borderColor: error ? colors.danger : focused ? colors.ink : colors.lineStrong,
            borderWidth: focused || error ? 2 : 1,
            paddingHorizontal: focused || error ? 13 : 14,
            backgroundColor: editable ? colors.bg : colors.soft,
            minHeight: multiline ? 90 : 50,
          },
        ]}
      >
        <TextInput
          nativeID={nativeID}
          value={value}
          onChangeText={onChangeText}
          placeholder={placeholder}
          placeholderTextColor={colors.muted}
          keyboardType={keyboardType}
          secureTextEntry={secureTextEntry}
          autoCapitalize={autoCapitalize}
          multiline={multiline}
          editable={editable}
          onFocus={() => setFocused(true)}
          onBlur={() => setFocused(false)}
          style={[
            fontFor(400, lang),
            {
              flex: 1,
              fontSize: 16,
              color: colors.ink,
              paddingVertical: 12,
              textAlign: isRTL ? 'right' : 'left',
              textAlignVertical: multiline ? 'top' : 'center',
            },
            // Remove the browser focus ring; the border shows focus instead.
            { outlineStyle: 'none' } as unknown as TextStyle,
          ]}
        />
        {suffix ? (
          <AppText variant="subStrong" color="muted">
            {suffix}
          </AppText>
        ) : null}
      </View>
      <FieldError message={error} />
    </View>
  );
}

/* ---------- Styles ---------- */

const styles = StyleSheet.create({
  contentWidth: { width: '100%', maxWidth: MAX_CONTENT_WIDTH, alignSelf: 'center' },
  primaryButton: {
    minHeight: 50,
    borderRadius: RADIUS.button,
    paddingHorizontal: 22,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 8,
  },
  secondaryButton: {
    minHeight: 48,
    borderRadius: RADIUS.button,
    borderWidth: 1.5,
    paddingHorizontal: 18,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 8,
  },
  floatShadow: {
    shadowColor: '#000',
    shadowOpacity: 0.18,
    shadowRadius: 8,
    shadowOffset: { width: 0, height: 2 },
    elevation: 3,
  },
  badge: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 4,
    alignSelf: 'flex-start',
    paddingHorizontal: 9,
    paddingVertical: 3,
    borderRadius: RADIUS.pill,
  },
  listRow: { flexDirection: 'row', alignItems: 'center', gap: 12, paddingVertical: 12 },
  statStrip: { flexDirection: 'row', borderWidth: 1, borderRadius: RADIUS.card, paddingVertical: 12 },
  statCell: { flex: 1, alignItems: 'center', gap: 2, paddingHorizontal: 6 },
  chip: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
    borderRadius: RADIUS.pill,
    paddingVertical: 8,
  },
  inputBox: { flexDirection: 'row', alignItems: 'center', gap: 8, borderRadius: 12 },
});
