// Location switcher: a small button in the screen header that opens a dropdown of properties.
// The choice is global, so every screen follows it.
import { useRouter } from 'expo-router';
import { useRef, useState } from 'react';
import { Dimensions, Modal, Pressable, View } from 'react-native';

import { propertyLabel, useRole } from '@/data/hooks';
import { useStore } from '@/data/store';
import type { PropertyKind } from '@/data/types';
import { useI18n } from '@/i18n';
import { useInsets } from '@/lib/insets';
import { useTheme } from '@/theme/ThemeProvider';
import { RADIUS } from '@/theme/tokens';
import { Icon, type IconName } from './Icon';
import { AppText, Divider, Tap } from './ui';

export const KIND_ICON: Record<PropertyKind, IconName> = {
  home: 'home',
  farm: 'leaf',
  apartment: 'building',
  restHouse: 'tent',
  other: 'flag',
};

/** Header button showing the current location; tap to pick another. Hidden with only one property. */
export function PropertyButton() {
  const { t } = useI18n();
  const { colors } = useTheme();
  const router = useRouter();
  const insets = useInsets();
  const { isAdmin, me } = useRole();
  const all = useStore((s) => s.properties);
  const active = useStore((s) => s.activeProperty);
  const setActive = useStore((s) => s.setActiveProperty);
  const [open, setOpen] = useState(false);
  const button = useRef<{ measureInWindow?: (cb: (x: number, y: number, w: number, h: number) => void) => void } | null>(null);
  const [anchor, setAnchor] = useState<{ top: number; left?: number; right?: number } | null>(null);
  const { isRTL } = useI18n();

  // Staff only switch between the properties they work at.
  const properties = isAdmin || !me ? all : all.filter((p) => me.propertyIds.includes(p.id));
  if (properties.length < 2) return null;

  const current = properties.find((p) => p.id === active);
  const label = current ? propertyLabel(current, t) : t('allProperties');
  const icon: IconName = current ? KIND_ICON[current.kind] : 'grid';
  const choose = (id: string) => {
    setActive(id);
    setOpen(false);
  };

  const item = (id: string, text: string, itemIcon: IconName) => {
    const on = id === active;
    return (
      <Tap key={id} onPress={() => choose(id)} accessibilityLabel={text}>
        <View style={{ flexDirection: 'row', alignItems: 'center', gap: 12, paddingVertical: 12, paddingHorizontal: 16 }}>
          <Icon name={itemIcon} size={20} color={colors.ink} />
          <AppText variant={on ? 'bodyStrong' : 'body'} style={{ flex: 1 }}>
            {text}
          </AppText>
          {on ? <Icon name="check" size={18} color={colors.accentText} strokeWidth={2.4} /> : <View style={{ width: 18 }} />}
        </View>
      </Tap>
    );
  };

  return (
    <>
      <Tap
        onPress={() => {
          // Open the menu right under the button, aligned to its outer edge.
          const node = button.current;
          if (node && typeof node.measureInWindow === 'function') {
            node.measureInWindow((x: number, y: number, w: number, h: number) => {
              const width = Dimensions.get('window').width;
              setAnchor(isRTL ? { top: y + h + 6, left: Math.max(8, x) } : { top: y + h + 6, right: Math.max(8, width - (x + w)) });
              setOpen(true);
            });
          } else {
            setAnchor(null);
            setOpen(true);
          }
        }}
        accessibilityLabel={`${t('property')}: ${label}`}
      >
        <View ref={button as never} style={{ flexDirection: 'row', alignItems: 'center', gap: 6, height: 38, paddingHorizontal: 12, borderRadius: 999, borderWidth: 1, borderColor: colors.lineStrong, backgroundColor: colors.bg }}>
          <Icon name="swap" size={16} color={colors.ink} strokeWidth={2} />
          <AppText variant="subStrong" numberOfLines={1} style={{ maxWidth: 120 }}>
            {label}
          </AppText>
          <Icon name="chevronDown" size={14} color={colors.muted} strokeWidth={2.2} />
        </View>
      </Tap>
      <Modal visible={open} transparent animationType="fade" onRequestClose={() => setOpen(false)}>
        <Pressable style={{ flex: 1, backgroundColor: 'rgba(0,0,0,0.18)' }} onPress={() => setOpen(false)} accessibilityLabel={t('close')}>
          <View
            style={{
              position: 'absolute',
              ...(anchor ? { top: anchor.top, left: anchor.left, right: anchor.right } : { top: insets.top + 64, end: 16 }),
              minWidth: 240,
              maxWidth: 320,
              borderRadius: RADIUS.card,
              backgroundColor: colors.bg,
              borderWidth: 1,
              borderColor: colors.line,
              paddingVertical: 6,
              shadowColor: '#000',
              shadowOpacity: 0.18,
              shadowRadius: 18,
              shadowOffset: { width: 0, height: 8 },
              elevation: 8,
            }}
          >
            <AppText variant="caption" color="muted" style={{ paddingHorizontal: 16, paddingTop: 8, paddingBottom: 4 }}>
              {t('propertiesTitle')}
            </AppText>
            {item('all', t('allProperties'), 'grid')}
            {properties.map((p) => item(p.id, propertyLabel(p, t), KIND_ICON[p.kind]))}
            {isAdmin ? (
              <>
                <Divider style={{ marginVertical: 4 }} />
                <Tap
                  onPress={() => {
                    setOpen(false);
                    router.push('/settings/property');
                  }}
                  accessibilityLabel={t('addProperty')}
                >
                  <View style={{ flexDirection: 'row', alignItems: 'center', gap: 12, paddingVertical: 12, paddingHorizontal: 16 }}>
                    <Icon name="plus" size={20} color={colors.muted} />
                    <AppText variant="body" color="muted">
                      {t('addProperty')}
                    </AppText>
                  </View>
                </Tap>
              </>
            ) : null}
          </View>
        </Pressable>
      </Modal>
    </>
  );
}
