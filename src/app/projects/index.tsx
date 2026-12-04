import { useRouter } from 'expo-router';
import { View } from 'react-native';

import { PhotoBadge, PhotoTile, ShareBar } from '@/components/more-ui';
import { PROJECT_ICON, projectSpent } from '@/components/icons-extra';
import { Sheet } from '@/components/Sheet';
import { AppText, EmptyState, PrimaryButton, Tap } from '@/components/ui';
import { useLabels } from '@/data/hooks';
import { atProperty, useStore } from '@/data/store';
import { useI18n } from '@/i18n';
import { useTheme } from '@/theme/ThemeProvider';

export default function ProjectsScreen() {
  const { t, money } = useI18n();
  const { colors } = useTheme();
  const router = useRouter();
  const labels = useLabels();
  const active = useStore((s) => s.activeProperty);
  const projects = useStore((s) => s.projects).filter((p) => atProperty(p, active));
  const expenses = useStore((s) => s.expenses);
  const order = { inProgress: 0, planning: 1, idea: 2, done: 3 } as const;
  return (
    <Sheet title={t('projects')} footer={<PrimaryButton label={t('addProject')} icon="plus" onPress={() => router.push('/projects/new')} />}>
      {projects.length === 0 ? <EmptyState icon="hammer" title={t('noProjects')} body="" /> : null}
      {[...projects]
        .sort((a, b) => order[a.status] - order[b.status])
        .map((p, i) => {
          const spent = projectSpent(expenses, p.id);
          return (
            <Tap key={p.id} onPress={() => router.push(`/projects/${p.id}`)} accessibilityLabel={p.name}>
              <PhotoTile icon={PROJECT_ICON[p.kind]} hue={i + 2} height={120}>
                <PhotoBadge label={t(`pstatus_${p.status}`)} tone={p.status === 'inProgress' ? 'warning' : p.status === 'done' ? 'success' : 'neutral'} />
              </PhotoTile>
              <View style={{ paddingTop: 8, gap: 6 }}>
                <AppText variant="bodyStrong">{p.name}</AppText>
                <AppText variant="sub" color="muted">
                  {[t(`pkind_${p.kind}`), labels.property(p.propertyId)].join(' · ')}
                </AppText>
                {p.budget ? (
                  <>
                    <ShareBar fraction={spent / p.budget} color={spent > p.budget ? colors.danger : colors.accent} />
                    <AppText variant="caption" color="muted" weight={500} tabular>
                      {t('ofBudget', { spent: money(spent), budget: money(p.budget) })}
                    </AppText>
                  </>
                ) : null}
              </View>
            </Tap>
          );
        })}
    </Sheet>
  );
}
