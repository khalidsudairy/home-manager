// Staff calendar: month grid of who is off, overlap warnings, upcoming leave.
import { StaffAvatar } from '@/components/StoredImage';
import { useRouter } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';

import { Sheet } from '@/components/Sheet';
import { AppText, Avatar, Badge, ListRow, Note, PrimaryButton, Row, RoundButton, SectionHeader, Tap } from '@/components/ui';
import { useStore } from '@/data/store';
import { useI18n } from '@/i18n';
import { addMonths, currentMonthKey, parseISODate, todayISO, type MonthKey } from '@/lib/dates';
import { leaveDays, leaveOverlaps, onLeave } from '@/lib/staffExtras';
import { useTheme } from '@/theme/ThemeProvider';
import { PHOTO_GRADIENTS } from '@/theme/tokens';

export default function StaffCalendar() {
  const { t, month: monthName, date, plural, lang } = useI18n();
  const { colors } = useTheme();
  const router = useRouter();
  const staff = useStore((s) => s.staff).filter((s) => s.status === 'active');
  const leaves = useStore((s) => s.leaves);
  const [month, setMonth] = useState<MonthKey>(currentMonthKey());
  const [picked, setPicked] = useState<string>(todayISO());
  const today = todayISO();

  const [y, m] = month.split('-').map(Number);
  const first = new Date(y, m - 1, 1);
  const daysInMonth = new Date(y, m, 0).getDate();
  const lead = first.getDay(); // Sunday first, as in Saudi Arabia
  const cells: (string | null)[] = [...Array(lead).fill(null), ...Array.from({ length: daysInMonth }, (_, i) => `${month}-${String(i + 1).padStart(2, '0')}`)];
  while (cells.length % 7) cells.push(null);
  const weekNames = Array.from({ length: 7 }, (_, d) => {
    try {
      return new Intl.DateTimeFormat(lang === 'ar' ? 'ar-SA-u-ca-gregory' : 'en-GB', { weekday: 'narrow' }).format(parseISODate(`2026-11-${String(1 + d).padStart(2, '0')}`));
    } catch {
      return '';
    }
  });
  const colorOf = (staffId: string) => PHOTO_GRADIENTS[(staff.find((s) => s.id === staffId)?.hue ?? 0) % PHOTO_GRADIENTS.length][1];
  const offOn = (d: string) => staff.filter((s) => onLeave(leaves, s.id, d));
  const overlaps = leaveOverlaps(leaves, today);
  const upcoming = leaves.filter((l) => l.end >= today).sort((a, b) => a.start.localeCompare(b.start));
  const nameOf = (id: string) => staff.find((s) => s.id === id)?.name ?? '';
  const pickedOff = offOn(picked);

  return (
    <Sheet title={t('staffCalendar')} footer={<PrimaryButton label={t('addLeave')} icon="plus" onPress={() => router.push('/staff/leave')} />}>
      {overlaps.map((o) => (
        <Note key={`${o.a.id}-${o.b.id}`} tone="warning">
          {t('overlapWarning', { a: nameOf(o.a.staffId), b: nameOf(o.b.staffId), start: date(o.start), end: date(o.end) })}
        </Note>
      ))}
      <Row style={{ justifyContent: 'space-between' }}>
        <RoundButton icon="chevronLeft" label="‹" variant="outline" size={34} onPress={() => setMonth(addMonths(month, -1))} />
        <AppText variant="bodyStrong">{monthName(month)}</AppText>
        <RoundButton icon="chevronRight" label="›" variant="outline" size={34} onPress={() => setMonth(addMonths(month, 1))} />
      </Row>
      <View>
        <View style={{ flexDirection: 'row' }}>
          {weekNames.map((w, i) => (
            <View key={i} style={{ flex: 1, alignItems: 'center', paddingBottom: 6 }}>
              <AppText variant="caption" color="muted">
                {w}
              </AppText>
            </View>
          ))}
        </View>
        {Array.from({ length: cells.length / 7 }, (_, row) => (
          <View key={row} style={{ flexDirection: 'row' }}>
            {cells.slice(row * 7, row * 7 + 7).map((d, i) => {
              if (!d) return <View key={i} style={{ flex: 1, height: 54 }} />;
              const off = offOn(d);
              const clash = off.length > 1;
              const isToday = d === today;
              const isPicked = d === picked;
              return (
                <Tap key={i} onPress={() => setPicked(d)} style={{ flex: 1 }} accessibilityLabel={date(d)}>
                  <View style={{ height: 54, margin: 2, borderRadius: 10, alignItems: 'center', paddingTop: 5, gap: 3, backgroundColor: clash ? colors.warningSoft : isPicked ? colors.soft : 'transparent', borderWidth: isToday ? 1.5 : 0, borderColor: colors.ink }}>
                    <AppText variant="caption" weight={isToday ? 800 : 500} tabular>
                      {String(Number(d.slice(8)))}
                    </AppText>
                    <View style={{ flexDirection: 'row', gap: 2 }}>
                      {off.slice(0, 3).map((s) => (
                        <View key={s.id} style={{ width: 6, height: 6, borderRadius: 3, backgroundColor: colorOf(s.id) }} />
                      ))}
                    </View>
                  </View>
                </Tap>
              );
            })}
          </View>
        ))}
      </View>
      <View>
        <AppText variant="subStrong">{date(picked)}</AppText>
        {pickedOff.length === 0 ? (
          <AppText variant="sub" color="muted">
            {t('noLeave')}
          </AppText>
        ) : (
          pickedOff.map((s) => {
            const l = onLeave(leaves, s.id, picked)!;
            return <ListRow key={s.id} left={<StaffAvatar staff={s} size={36} />} title={s.name} subtitle={`${t(`leave_${l.type}`)} · ${date(l.start)} – ${date(l.end)}`} />;
          })
        )}
      </View>
      <SectionHeader title={t('upcomingLeave')} />
      {upcoming.length === 0 ? (
        <AppText variant="sub" color="muted">
          {t('noLeave')}
        </AppText>
      ) : (
        upcoming.map((l, i) => {
          const s = staff.find((x) => x.id === l.staffId);
          if (!s) return null;
          const current = l.start <= today && today <= l.end;
          return (
            <ListRow
              key={l.id}
              divider={i > 0}
              left={<StaffAvatar staff={s} size={40} />}
              title={s.name}
              subtitle={`${t(`leave_${l.type}`)} · ${date(l.start)} – ${date(l.end)}`}
              right={<Badge label={current ? t('onLeaveToday') : plural('days', leaveDays(l))} tone={current ? 'warning' : 'neutral'} />}
            />
          );
        })
      )}
    </Sheet>
  );
}
