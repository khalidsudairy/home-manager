// Sample-data mode only: see the app as a staff member would.
import { StaffAvatar } from '@/components/StoredImage';
import { useRouter } from 'expo-router';

import { Sheet } from '@/components/Sheet';
import { AppText, Avatar, ListRow } from '@/components/ui';
import { useStore } from '@/data/store';
import { useI18n } from '@/i18n';

export default function PreviewAsStaff() {
  const { t } = useI18n();
  const router = useRouter();
  const staff = useStore((s) => s.staff).filter((s) => s.status === 'active');
  const previewAsStaff = useStore((s) => s.previewAsStaff);
  return (
    <Sheet title={t('previewAsStaff')}>
      <AppText variant="sub" color="muted">
        {t('previewAsStaffSub')}
      </AppText>
      {staff.map((s, i) => (
        <ListRow
          key={s.id}
          divider={i > 0}
          left={<StaffAvatar staff={s} size={44} />}
          title={s.name}
          subtitle={t(`role_${s.role}`)}
          chevron
          onPress={() => {
            previewAsStaff(s.id);
            router.dismissAll?.();
            router.replace('/');
          }}
        />
      ))}
    </Sheet>
  );
}
