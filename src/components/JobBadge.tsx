import { Badge } from './ui';
import type { MaintenanceJob } from '@/data/types';
import { useI18n } from '@/i18n';
import { jobLevel } from '@/lib/assets';
import { daysBetween, todayISO } from '@/lib/dates';

export function JobBadge({ job }: { job: MaintenanceJob }) {
  const { t, plural } = useI18n();
  if (!job.nextDue || job.status === 'done') return <Badge label={t(`jobStatus_${job.status}`)} tone={job.status === 'done' ? 'success' : 'neutral'} />;
  const days = daysBetween(todayISO(), job.nextDue);
  const level = jobLevel(job, todayISO());
  return <Badge label={days < 0 ? plural('overdueDays', -days) : days === 0 ? t('dueToday') : plural('dueInDays', days)} tone={level === 'overdue' ? 'danger' : level === 'soon' ? 'warning' : 'neutral'} />;
}

