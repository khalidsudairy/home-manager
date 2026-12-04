import type { BottomTabBarProps } from 'expo-router/js-tabs';
import { View } from 'react-native';
import { useInsets as useSafeAreaInsets } from '@/lib/insets';

import type { StringKey } from '@/i18n';
import { useStore } from '@/data/store';
import { useI18n } from '@/i18n';
import { useTheme } from '@/theme/ThemeProvider';
import { Icon, type IconName } from './Icon';
import { AppText, MAX_CONTENT_WIDTH, Tap } from './ui';

const TABS: Record<string, { icon: IconName; label: StringKey }> = {
  index: { icon: 'home', label: 'tabHome' },
  staff: { icon: 'users', label: 'tabStaff' },
  expenses: { icon: 'receipt', label: 'tabExpenses' },
  assets: { icon: 'box', label: 'tabAssets' },
  shopping: { icon: 'cart', label: 'tabShopping' },
  more: { icon: 'dots', label: 'tabMore' },
};

// Admins manage everything; staff only see what they use day to day.
const VISIBLE: Record<'admin' | 'staff', string[]> = {
  admin: ['index', 'staff', 'expenses', 'assets', 'more'],
  staff: ['index', 'expenses', 'shopping', 'more'],
};

export function TabBar({ state, navigateToTab }: BottomTabBarProps) {
  const { colors } = useTheme();
  const { t } = useI18n();
  const insets = useSafeAreaInsets();
  const role = useStore((s) => s.session.role);
  const mode = useStore((s) => s.session.mode);
  const me = useStore((s) => s.staff.find((x) => x.id === s.session.staffId));
  const previewAsStaff = useStore((s) => s.previewAsStaff);
  const visible = VISIBLE[role];
  return (
    <View style={{ backgroundColor: colors.bg, borderTopWidth: 1, borderTopColor: colors.line, paddingBottom: Math.max(insets.bottom, 10) }}>
      {role === 'staff' && mode === 'local' ? (
        <Tap onPress={() => previewAsStaff(null)} accessibilityLabel={t('exitStaffPreview')}>
          <View style={{ flexDirection: 'row', alignItems: 'center', justifyContent: 'center', gap: 8, paddingVertical: 8, backgroundColor: colors.ink }}>
            <Icon name="eye" size={16} color={colors.bg} />
            <AppText variant="caption" style={{ color: colors.bg }}>
              {`${t('staffPreviewBanner', { name: me?.name ?? '' })} · ${t('exitStaffPreview')}`}
            </AppText>
          </View>
        </Tap>
      ) : null}
      <View style={{ flexDirection: 'row', paddingTop: 8, width: '100%', maxWidth: MAX_CONTENT_WIDTH, alignSelf: 'center' }}>
        {state.routes.map((route, index) => {
          const meta = TABS[route.name];
          if (!meta || !visible.includes(route.name)) return null;
          const focused = state.index === index;
          const color = focused ? colors.accentText : colors.muted;
          return (
            <Tap
              key={route.key}
              style={{ flex: 1 }}
              accessibilityLabel={t(meta.label)}
              onPress={() => {
                if (!focused) navigateToTab(route.key);
              }}
            >
              <View style={{ alignItems: 'center', gap: 3 }}>
                <Icon name={meta.icon} size={24} color={color} strokeWidth={1.7} />
                <AppText variant="tiny" style={{ color }} numberOfLines={1}>
                  {t(meta.label)}
                </AppText>
              </View>
            </Tap>
          );
        })}
      </View>
    </View>
  );
}
