import { useLocalSearchParams, useRouter } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';

import { JobBadge } from '@/components/JobBadge';
import { Sheet } from '@/components/Sheet';
import { AppText, Badge, IconTile, ListRow, PrimaryButton, Row, SecondaryButton, Tap, UnderlineTabs } from '@/components/ui';
import { CorrectedFrom } from '@/components/more-ui';
import { useLabels } from '@/data/hooks';
import { atProperty, newId, useStore } from '@/data/store';
import type { MaintenanceJob, ProblemReport } from '@/data/types';
import { StoredImage } from '@/components/StoredImage';
import { openStoredFile } from '@/lib/openFile';

import { useI18n } from '@/i18n';
import { daysBetween, todayISO } from '@/lib/dates';
import { jobLevel } from '@/lib/assets';

type Segment = 'due' | 'repairs' | 'reports' | 'history';

export default function MaintenanceScreen() {
  const params = useLocalSearchParams<{ tab?: string }>();
  const { t, date, money } = useI18n();
  const router = useRouter();
  const labels = useLabels();
  const active = useStore((s) => s.activeProperty);
  const jobs = useStore((s) => s.jobs).filter((j) => atProperty(j, active));
  const logs = useStore((s) => s.jobLogs);
  const reports = useStore((s) => s.reports).filter((r) => atProperty(r, active));
  const put = useStore((s) => s.put);
  const [segment, setSegment] = useState<Segment>((params.tab as Segment) ?? 'due');

  const due = jobs.filter((j) => j.kind === 'recurring' && j.status !== 'done').sort((a, b) => (a.nextDue ?? '9999').localeCompare(b.nextDue ?? '9999'));
  const repairs = jobs.filter((j) => j.kind === 'repair' && j.status !== 'done');
  const history = logs.filter((l) => jobs.some((j) => j.id === l.jobId)).sort((a, b) => b.date.localeCompare(a.date));
  const go = (p: string) => router.push(p as never);

  const convert = (r: ProblemReport) => {
    const job: MaintenanceJob = { id: newId('job'), propertyId: r.propertyId, assetId: r.assetId, title: r.description, kind: 'repair', status: 'open', reportId: r.id };
    put('jobs', job, job.title);
    put('reports', { ...r, status: 'converted', jobId: job.id }, r.description);
    if (r.assetId) {
      const asset = useStore.getState().assets.find((a) => a.id === r.assetId);
      if (asset && asset.status === 'working') put('assets', { ...asset, status: 'needsRepair' }, asset.name);
    }
    go(`/maintenance/${job.id}`);
  };

  const jobRow = (j: MaintenanceJob, i: number) => {
    const asset = labels.asset(j.assetId);
    const provider = labels.provider(j.providerId);
    return (
      <ListRow
        key={j.id}
        divider={i > 0}
        left={<IconTile icon={j.kind === 'repair' ? 'alert' : 'wrench'} />}
        title={j.title}
        subtitle={[asset?.name, labels.property(j.propertyId), provider?.name].filter(Boolean).join(' · ')}
        right={<JobBadge job={j} />}
        chevron
        onPress={() => go(`/maintenance/${j.id}`)}
      />
    );
  };

  return (
    <Sheet title={t('maintenance')} footer={<PrimaryButton label={t('addJob')} icon="plus" onPress={() => go('/maintenance/new')} />}>
      <View style={{ marginHorizontal: -20 }}>
        <UnderlineTabs<Segment>
          value={segment}
          onChange={setSegment}
          items={[
            { value: 'due', label: t('segDue'), icon: 'calendar' },
            { value: 'repairs', label: t('segRepairs'), icon: 'wrench' },
            { value: 'reports', label: t('segReports'), icon: 'alert' },
            { value: 'history', label: t('segHistory'), icon: 'history' },
          ]}
        />
      </View>
      <View>
        {segment === 'due' ? (due.length ? due.map(jobRow) : <AppText variant="sub" color="muted">{t('noJobs')}</AppText>) : null}
        {segment === 'repairs' ? (repairs.length ? repairs.map(jobRow) : <AppText variant="sub" color="muted">{t('noJobs')}</AppText>) : null}
        {segment === 'reports'
          ? reports.length
            ? [...reports].sort((a, b) => b.date.localeCompare(a.date)).map((r, i) => (
                <ListRow
                  key={r.id}
                  divider={i > 0}
                  left={<IconTile icon="alert" tone={r.status === 'new' ? 'warning' : 'neutral'} />}
                  title={r.description}
                  subtitle={[labels.asset(r.assetId)?.name, t('reportedBy', { name: r.reportedByName }), date(r.date)].filter(Boolean).join(' · ')}
                  below={
                    <View style={{ gap: 8, marginTop: 6 }}>
                      <CorrectedFrom original={r.descriptionOriginal} />
                      {r.photo ? (
                        <Tap onPress={() => r.photo && openStoredFile(r.photo)} accessibilityLabel={t('openFile')}>
                          <StoredImage file={r.photo} style={{ width: 160, height: 120, borderRadius: 12 }} />
                        </Tap>
                      ) : null}
                      {r.status === 'new' ? (
                        <Row gap={8}>
                          <SecondaryButton label={t('convertToJob')} icon="wrench" onPress={() => convert(r)} />
                          <SecondaryButton label={t('dismiss')} onPress={() => put('reports', { ...r, status: 'dismissed' }, r.description)} />
                        </Row>
                      ) : (
                        <Badge label={t(`report_${r.status}`)} tone={r.status === 'converted' ? 'success' : 'neutral'} />
                      )}
                    </View>
                  }
                />
              ))
            : <AppText variant="sub" color="muted">{t('noReports')}</AppText>
          : null}
        {segment === 'history'
          ? history.length
            ? history.map((l, i) => {
                const job = jobs.find((j) => j.id === l.jobId);
                return (
                  <ListRow
                    key={l.id}
                    divider={i > 0}
                    left={<IconTile icon="history" />}
                    title={job?.title ?? ''}
                    subtitle={[date(l.date), labels.provider(l.providerId)?.name, l.note].filter(Boolean).join(' · ')}
                    right={l.cost ? <AppText variant="bodyStrong" tabular>{money(l.cost)}</AppText> : undefined}
                  />
                );
              })
            : <AppText variant="sub" color="muted">{t('noHistory')}</AppText>
          : null}
      </View>
    </Sheet>
  );
}
