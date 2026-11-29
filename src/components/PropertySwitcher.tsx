import { propertyLabel } from '@/data/hooks';
import { useStore } from '@/data/store';
import type { PropertyKind } from '@/data/types';
import { useI18n } from '@/i18n';
import type { IconName } from './Icon';
import { UnderlineTabs } from './ui';

export const KIND_ICON: Record<PropertyKind, IconName> = {
  home: 'home',
  farm: 'leaf',
  apartment: 'building',
  restHouse: 'tent',
  other: 'flag',
};

export function PropertySwitcher() {
  const { t } = useI18n();
  const properties = useStore((s) => s.properties);
  const active = useStore((s) => s.activeProperty);
  const setActive = useStore((s) => s.setActiveProperty);
  const items = [
    { value: 'all', label: t('allProperties'), icon: 'grid' as IconName },
    ...properties.map((p) => ({ value: p.id, label: propertyLabel(p, t), icon: KIND_ICON[p.kind] })),
  ];
  return <UnderlineTabs items={items} value={active} onChange={setActive} />;
}
