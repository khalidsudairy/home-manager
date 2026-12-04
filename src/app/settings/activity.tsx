import { Sheet } from '@/components/Sheet';
import { AppText, IconTile, ListRow } from '@/components/ui';
import { useStore } from '@/data/store';
import type { CollectionKey } from '@/data/types';
import { useI18n } from '@/i18n';

export default function ActivityScreen() {
  const { t, date } = useI18n();
  const activity = useStore((s) => s.activity);
  const time = (iso: string) => {
    try {
      return `${date(iso.slice(0, 10))} · ${new Date(iso).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}`;
    } catch {
      return iso;
    }
  };
  return (
    <Sheet title={t('activityLog')}>
      {activity.length === 0 ? (
        <AppText variant="sub" color="muted">
          {t('activityEmpty')}
        </AppText>
      ) : (
        activity.slice(0, 200).map((a, i) => (
          <ListRow
            key={a.id}
            divider={i > 0}
            left={<IconTile icon={a.action === 'delete' ? 'trash' : a.action === 'add' ? 'plus' : 'edit'} tone={a.action === 'delete' ? 'danger' : 'neutral'} />}
            title={`${a.who} ${t(`act_${a.action}`)} · ${t(`coll_${a.collection as CollectionKey}`)}`}
            subtitle={[a.label, time(a.at)].filter(Boolean).join(' · ')}
          />
        ))
      )}
    </Sheet>
  );
}
