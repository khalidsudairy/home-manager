import { useRouter } from 'expo-router';

import { Stars } from '@/components/more-ui';
import { TRADE_ICON } from '@/components/icons-extra';
import { Sheet } from '@/components/Sheet';
import { AppText, EmptyState, IconTile, ListRow, PrimaryButton } from '@/components/ui';
import { useStore } from '@/data/store';
import { useI18n } from '@/i18n';

export default function ProvidersScreen() {
  const { t } = useI18n();
  const router = useRouter();
  const providers = useStore((s) => s.providers);
  const jobs = useStore((s) => s.jobs);
  return (
    <Sheet title={t('providers')} footer={<PrimaryButton label={t('addProvider')} icon="plus" onPress={() => router.push('/providers/new')} />}>
      {providers.length === 0 ? <EmptyState icon="phone" title={t('noProviders')} body="" /> : null}
      {[...providers]
        .sort((a, b) => (b.rating ?? 0) - (a.rating ?? 0))
        .map((p, i) => (
          <ListRow
            key={p.id}
            divider={i > 0}
            left={<IconTile icon={TRADE_ICON[p.trade]} />}
            title={p.name}
            subtitle={[t(`trade_${p.trade}`), p.phone, `${jobs.filter((j) => j.providerId === p.id).length} ${t('jobsCount')}`].filter(Boolean).join(' · ')}
            below={p.rating ? <Stars value={p.rating} size={14} /> : undefined}
            chevron
            onPress={() => router.push(`/providers/${p.id}`)}
          />
        ))}
      <AppText variant="caption" color="muted" weight={400}>
        {' '}
      </AppText>
    </Sheet>
  );
}
