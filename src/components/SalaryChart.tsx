// Step chart of monthly salary over time. Each step is a raise.
import { useState } from 'react';
import { Platform, View } from 'react-native';
import Svg, { Circle, Defs, Line, LinearGradient, Path, Stop, Text as SvgText } from 'react-native-svg';

import type { SalaryLevel } from '@/data/types';
import { monthsBetween, type MonthKey } from '@/lib/dates';
import { useI18n } from '@/i18n';
import { useTheme } from '@/theme/ThemeProvider';

const FONT = Platform.OS === 'web' ? '"Figtree", "IBM Plex Sans Arabic", system-ui, sans-serif' : undefined;

export function SalaryChart({ levels, from, to }: { levels: SalaryLevel[]; from: MonthKey; to: MonthKey }) {
  const { colors } = useTheme();
  const { number, isRTL } = useI18n();
  const [width, setWidth] = useState(0);
  const height = 170;
  const pad = { top: 22, bottom: 26, side: 10 };
  const sorted = [...levels].sort((a, b) => a.effectiveMonth.localeCompare(b.effectiveMonth));
  const total = Math.max(monthsBetween(from, to), 1);
  const amounts = sorted.map((l) => l.amount);
  const max = Math.max(...amounts, 1);
  const min = Math.min(...amounts, max);
  const lo = min * 0.85;
  const hi = max * 1.04;
  const plotW = Math.max(width - pad.side * 2, 1);
  const plotH = height - pad.top - pad.bottom;
  const xOf = (m: MonthKey) => {
    const f = Math.min(Math.max(monthsBetween(from, m) / total, 0), 1);
    return pad.side + (isRTL ? 1 - f : f) * plotW;
  };
  const yOf = (v: number) => pad.top + (1 - (v - lo) / (hi - lo || 1)) * plotH;

  // Build the step path.
  const pts: [number, number][] = [];
  sorted.forEach((l, i) => {
    const x = xOf(l.effectiveMonth < from ? from : l.effectiveMonth);
    const y = yOf(l.amount);
    if (i > 0) pts.push([x, pts[pts.length - 1][1]]);
    pts.push([x, y]);
  });
  if (pts.length) pts.push([xOf(to), pts[pts.length - 1][1]]);
  const line = pts.map(([x, y], i) => `${i ? 'L' : 'M'}${x.toFixed(1)} ${y.toFixed(1)}`).join(' ');
  const base = pad.top + plotH;
  const area = pts.length ? `${line} L${pts[pts.length - 1][0].toFixed(1)} ${base} L${pts[0][0].toFixed(1)} ${base} Z` : '';
  const end = pts[pts.length - 1];

  // Year ticks: January of each year in range, thinned to fit.
  const startYear = Number(from.slice(0, 4));
  const endYear = Number(to.slice(0, 4));
  const years: number[] = [];
  for (let y = startYear + 1; y <= endYear; y++) years.push(y);
  const step = Math.max(1, Math.ceil(years.length / Math.max(Math.floor(plotW / 56), 1)));
  const shownYears = years.filter((_, i) => i % step === 0);

  return (
    <View onLayout={(e) => setWidth(e.nativeEvent.layout.width)} style={{ height }}>
      {width > 0 && pts.length ? (
        <Svg width={width} height={height}>
          <Defs>
            <LinearGradient id="salaryFill" x1="0" y1="0" x2="0" y2="1">
              <Stop offset="0" stopColor={colors.accent} stopOpacity={0.22} />
              <Stop offset="1" stopColor={colors.accent} stopOpacity={0.02} />
            </LinearGradient>
          </Defs>
          {[0, 0.5, 1].map((f) => (
            <Line key={f} x1={pad.side} x2={pad.side + plotW} y1={pad.top + f * plotH} y2={pad.top + f * plotH} stroke={colors.line} strokeWidth={1} />
          ))}
          <Path d={area} fill="url(#salaryFill)" />
          <Path d={line} stroke={colors.accent} strokeWidth={2.5} fill="none" strokeLinejoin="round" />
          {sorted.map((l) => {
            const x = xOf(l.effectiveMonth < from ? from : l.effectiveMonth);
            return <Circle key={l.id} cx={x} cy={yOf(l.amount)} r={3.5} fill={colors.bg} stroke={colors.accent} strokeWidth={2} />;
          })}
          {end ? <Circle cx={end[0]} cy={end[1]} r={5} fill={colors.accent} /> : null}
          {end ? (
            <SvgText
              x={end[0] + (isRTL ? 6 : -6)}
              y={end[1] - 10}
              fill={colors.ink}
              fontSize={12}
              fontWeight="700"
              fontFamily={FONT}
              textAnchor={isRTL ? 'start' : 'end'}
            >
              {number(max === amounts[amounts.length - 1] ? max : amounts[amounts.length - 1])}
            </SvgText>
          ) : null}
          <SvgText x={isRTL ? pad.side + plotW : pad.side} y={yOf(min) - 8} fill={colors.muted} fontSize={11} fontFamily={FONT} textAnchor={isRTL ? 'end' : 'start'}>
            {number(min)}
          </SvgText>
          {shownYears.map((y) => (
            <SvgText key={y} x={xOf(`${y}-01`)} y={height - 6} fill={colors.muted} fontSize={11} fontFamily={FONT} textAnchor="middle">
              {String(y)}
            </SvgText>
          ))}
        </Svg>
      ) : null}
    </View>
  );
}
