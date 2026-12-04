// Extra building blocks: cards, store tiles, charts, steppers, search, two-step delete.

import { LinearGradient } from 'expo-linear-gradient';
import { useState, type ReactNode } from 'react';
import { Platform, View, type StyleProp, type ViewStyle } from 'react-native';
import Svg, { Circle, Path, Rect, Text as SvgText } from 'react-native-svg';

import { useI18n } from '@/i18n';
import { useTheme } from '@/theme/ThemeProvider';
import { PHOTO_GRADIENTS, RADIUS } from '@/theme/tokens';
import { Icon, type IconName } from './Icon';
import { AppText, Row, SecondaryButton, Tap, TextField } from './ui';

const SVG_FONT = Platform.OS === 'web' ? '"Figtree", "IBM Plex Sans Arabic", system-ui, sans-serif' : undefined;

export function Card({ children, style, onPress, soft }: { children: ReactNode; style?: StyleProp<ViewStyle>; onPress?: () => void; soft?: boolean }) {
  const { colors } = useTheme();
  const body = (
    <View style={[{ borderRadius: RADIUS.card, padding: 16, gap: 10 }, soft ? { backgroundColor: colors.soft } : { borderWidth: 1, borderColor: colors.lineStrong }, style]}>
      {children}
    </View>
  );
  return onPress ? <Tap onPress={onPress}>{body}</Tap> : body;
}

/** Colored square with an icon: stores, categories, asset types. */
export function ColorTile({ icon, color, size = 46 }: { icon: IconName | string; color: string; size?: number }) {
  return (
    <View style={{ width: size, height: size, borderRadius: RADIUS.tile, backgroundColor: color, alignItems: 'center', justifyContent: 'center' }}>
      <Icon name={icon} size={size * 0.48} color="#FFFFFF" strokeWidth={1.9} />
    </View>
  );
}

/** A "photo" stand-in: soft gradient with a big icon, used on asset cards and project cards. */
export function PhotoTile({ icon, hue, height = 140, children, style }: { icon: IconName | string; hue: number; height?: number; children?: ReactNode; style?: StyleProp<ViewStyle> }) {
  const [a, b] = PHOTO_GRADIENTS[Math.abs(hue) % PHOTO_GRADIENTS.length];
  return (
    <LinearGradient colors={[a, b]} start={{ x: 0.15, y: 0 }} end={{ x: 0.85, y: 1 }} style={[{ height, borderRadius: RADIUS.photo, alignItems: 'center', justifyContent: 'center', overflow: 'hidden' }, style]}>
      <Icon name={icon} size={Math.min(56, height * 0.38)} color="rgba(255,255,255,0.92)" strokeWidth={1.3} />
      {children}
    </LinearGradient>
  );
}

/** White pill on top of a photo tile (top-start corner). */
export function PhotoBadge({ label, tone = 'neutral' }: { label: string; tone?: 'neutral' | 'danger' | 'warning' | 'success' }) {
  const { colors } = useTheme();
  const color = tone === 'danger' ? '#C62F2F' : tone === 'warning' ? '#9A5800' : tone === 'success' ? '#1E7B45' : colors.badgeInk;
  return (
    <View style={{ position: 'absolute', top: 10, start: 10, maxWidth: '85%', backgroundColor: colors.badge, borderRadius: 999, paddingHorizontal: 10, paddingVertical: 4 }}>
      <AppText variant="caption" weight={700} style={{ color }} numberOfLines={1}>
        {label}
      </AppText>
    </View>
  );
}

/** Donut chart. Slices use a fixed qualitative palette so categories keep their color. */
export const CHART_COLORS = ['#E8505B', '#2F7CEB', '#2C9A5A', '#F2A33A', '#8A55D6', '#13A89E', '#D9488F', '#7A8794', '#B9851C', '#4C5BD4', '#5FA83C', '#A0522D'];

export function Donut({ slices, size = 150, centerTop, centerBottom }: { slices: { value: number; color: string }[]; size?: number; centerTop?: string; centerBottom?: string }) {
  const { colors } = useTheme();
  const total = slices.reduce((s, x) => s + x.value, 0);
  const r = size / 2 - 12;
  const c = size / 2;
  let angle = -Math.PI / 2;
  const arcs = total > 0
    ? slices.filter((s) => s.value > 0).map((s) => {
        const sweep = (s.value / total) * Math.PI * 2;
        const start = angle;
        const end = angle + sweep - (slices.length > 1 ? 0.03 : 0);
        angle += sweep;
        const large = end - start > Math.PI ? 1 : 0;
        const x1 = c + r * Math.cos(start);
        const y1 = c + r * Math.sin(start);
        const x2 = c + r * Math.cos(end);
        const y2 = c + r * Math.sin(end);
        if (sweep >= Math.PI * 2 - 0.001) return { d: '', color: s.color, full: true };
        return { d: `M${x1} ${y1} A${r} ${r} 0 ${large} 1 ${x2} ${y2}`, color: s.color, full: false };
      })
    : [];
  return (
    <Svg width={size} height={size}>
      <Circle cx={c} cy={c} r={r} stroke={colors.soft} strokeWidth={18} fill="none" />
      {arcs.map((a, i) => (a.full ? <Circle key={i} cx={c} cy={c} r={r} stroke={a.color} strokeWidth={18} fill="none" /> : <Path key={i} d={a.d} stroke={a.color} strokeWidth={18} fill="none" />))}
      {centerTop ? (
        <SvgText x={c} y={c - 2} textAnchor="middle" fontSize={15} fontWeight="800" fill={colors.ink} fontFamily={SVG_FONT}>
          {centerTop}
        </SvgText>
      ) : null}
      {centerBottom ? (
        <SvgText x={c} y={c + 16} textAnchor="middle" fontSize={11} fill={colors.muted} fontFamily={SVG_FONT}>
          {centerBottom}
        </SvgText>
      ) : null}
    </Svg>
  );
}

/** Simple vertical bars with labels under each bar; the last bar is highlighted. */
export function Bars({ data, height = 150, highlight, flagged }: { data: { label: string; value: number }[]; height?: number; highlight?: number; flagged?: number[] }) {
  const { colors } = useTheme();
  const { isRTL, number } = useI18n();
  const [width, setWidth] = useState(0);
  const max = Math.max(...data.map((d) => d.value), 1);
  const labelH = 18;
  const topH = 16;
  const plotH = height - labelH - topH;
  const n = data.length || 1;
  const slot = width / n;
  const barW = Math.min(28, slot * 0.6);
  const hi = highlight ?? data.length - 1;
  return (
    <View style={{ height }} onLayout={(e) => setWidth(e.nativeEvent.layout.width)}>
      {width > 0 ? (
        <Svg width={width} height={height}>
          {data.map((d, i) => {
            const idx = isRTL ? n - 1 - i : i;
            const x = idx * slot + (slot - barW) / 2;
            const h = Math.max((d.value / max) * plotH, d.value > 0 ? 3 : 0);
            const y = topH + plotH - h;
            const isHi = i === hi;
            const isFlag = flagged?.includes(i);
            return (
              <Rect key={i} x={x} y={y} width={barW} height={h} rx={6} fill={isFlag ? colors.danger : isHi ? colors.accent : colors.lineStrong} />
            );
          })}
          {data.map((d, i) => {
            const idx = isRTL ? n - 1 - i : i;
            const cx = idx * slot + slot / 2;
            return (
              <SvgText key={`l${i}`} x={cx} y={height - 4} fontSize={10.5} fill={i === hi ? colors.ink : colors.muted} textAnchor="middle" fontFamily={SVG_FONT} fontWeight={i === hi ? '700' : '400'}>
                {d.label}
              </SvgText>
            );
          })}
          {data[hi] ? (
            <SvgText
              x={(isRTL ? n - 1 - hi : hi) * slot + slot / 2}
              y={Math.max(topH + plotH - (data[hi].value / max) * plotH - 4, 11)}
              fontSize={11}
              fontWeight="700"
              fill={colors.ink}
              textAnchor="middle"
              fontFamily={SVG_FONT}
            >
              {number(data[hi].value)}
            </SvgText>
          ) : null}
        </Svg>
      ) : null}
    </View>
  );
}

/** Horizontal share bar used in breakdown lists. */
export function ShareBar({ fraction, color }: { fraction: number; color: string }) {
  const { colors } = useTheme();
  return (
    <View style={{ height: 6, borderRadius: 3, backgroundColor: colors.soft, overflow: 'hidden' }}>
      <View style={{ width: `${Math.max(0, Math.min(1, fraction)) * 100}%`, height: '100%', backgroundColor: color, borderRadius: 3 }} />
    </View>
  );
}

export function Stars({ value, onChange, size = 18 }: { value: number; onChange?: (v: number) => void; size?: number }) {
  const { colors } = useTheme();
  return (
    <Row gap={2}>
      {[1, 2, 3, 4, 5].map((n) => (
        <Tap key={n} onPress={onChange ? () => onChange(n) : undefined} accessibilityLabel={`${n}`}>
          <Svg width={size} height={size} viewBox="0 0 24 24">
            <Path
              d="M12 3.8l2.5 5.2 5.6.8-4 3.9 1 5.6-5.1-2.7-5.1 2.7 1-5.6-4-3.9 5.6-.8z"
              fill={n <= value ? colors.ink : 'none'}
              stroke={n <= value ? colors.ink : colors.lineStrong}
              strokeWidth={1.6}
              strokeLinejoin="round"
            />
          </Svg>
        </Tap>
      ))}
    </Row>
  );
}

export function Stepper({ value, onChange, min = 0 }: { value: number; onChange: (v: number) => void; min?: number }) {
  const { colors } = useTheme();
  const btn = (icon: IconName, next: number, label: string) => (
    <Tap onPress={() => onChange(Math.max(min, next))} accessibilityLabel={label}>
      <View style={{ width: 32, height: 32, borderRadius: 16, borderWidth: 1, borderColor: colors.lineStrong, alignItems: 'center', justifyContent: 'center' }}>
        <Icon name={icon} size={16} color={colors.ink} strokeWidth={2.2} />
      </View>
    </Tap>
  );
  return (
    <Row gap={10}>
      {btn('minus', value - 1, '−')}
      <AppText variant="bodyStrong" tabular align="center" style={{ minWidth: 22 }}>
        {String(value)}
      </AppText>
      {btn('plus', value + 1, '+')}
    </Row>
  );
}

export function SearchField({ value, onChange, placeholder, nativeID }: { value: string; onChange: (v: string) => void; placeholder: string; nativeID?: string }) {
  return <TextField nativeID={nativeID} label={placeholder} value={value} onChangeText={onChange} autoCapitalize="none" />;
}

/** A delete button that asks once before deleting. */
export function DeleteButton({ onDelete }: { onDelete: () => void }) {
  const { t } = useI18n();
  const [armed, setArmed] = useState(false);
  return armed ? (
    <Row gap={10}>
      <SecondaryButton label={t('cancel')} onPress={() => setArmed(false)} style={{ flex: 1 }} />
      <SecondaryButton label={t('deleteConfirm')} tone="danger" icon="trash" onPress={onDelete} style={{ flex: 1 }} />
    </Row>
  ) : (
    <SecondaryButton label={t('delete')} tone="danger" icon="trash" onPress={() => setArmed(true)} />
  );
}

/** Label + value line, used in summaries and breakdowns. */
export function KeyValue({ label, value, strong, tone }: { label: string; value: string; strong?: boolean; tone?: 'danger' | 'success' }) {
  const { colors } = useTheme();
  return (
    <Row style={{ justifyContent: 'space-between', paddingVertical: 6 }} gap={12}>
      <AppText variant={strong ? 'bodyStrong' : 'body'} color={strong ? 'ink' : 'muted'} style={{ flexShrink: 1 }}>
        {label}
      </AppText>
      <AppText variant={strong ? 'bodyStrong' : 'body'} tabular style={tone ? { color: colors[tone] } : undefined}>
        {value}
      </AppText>
    </Row>
  );
}

/** Small "Corrected from: …" line under auto-corrected text. */
export function CorrectedFrom({ original }: { original?: string }) {
  const { t } = useI18n();
  if (!original) return null;
  return (
    <AppText variant="caption" color="muted" weight={400}>
      {t('corrected', { text: original })}
    </AppText>
  );
}
