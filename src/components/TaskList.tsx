// Today's tasks with tick boxes. Stock-check tasks open the quick count instead of ticking directly.
import { useRouter } from 'expo-router';
import { View } from 'react-native';

import { useMyName } from '@/data/hooks';
import { newId, useStore } from '@/data/store';
import type { StaffTask } from '@/data/types';
import { useI18n } from '@/i18n';
import { todayISO } from '@/lib/dates';
import { isDone } from '@/lib/staffExtras';
import { useTheme } from '@/theme/ThemeProvider';
import { Icon } from './Icon';
import { AppText, ListRow, Tap } from './ui';

export function TaskList({ tasks, showWho, editable }: { tasks: StaffTask[]; showWho?: boolean; editable?: boolean }) {
  const { t } = useI18n();
  const { colors } = useTheme();
  const router = useRouter();
  const myName = useMyName();
  const completions = useStore((s) => s.taskCompletions);
  const staff = useStore((s) => s.staff);
  const put = useStore((s) => s.put);
  const remove = useStore((s) => s.remove);
  const today = todayISO();
  if (tasks.length === 0) {
    return (
      <AppText variant="sub" color="muted">
        {t('noTasksToday')}
      </AppText>
    );
  }
  return (
    <View>
      {tasks.map((task, i) => {
        const done = isDone(completions, task.id, today);
        const toggle = () => {
          if (done) return remove('taskCompletions', done.id, task.title);
          if (task.kind === 'stockCheck') return router.push(`/inventory/count?propertyId=${task.propertyId}&taskId=${task.id}`);
          put('taskCompletions', { id: newId('tc'), taskId: task.id, date: today, doneBy: myName }, task.title);
        };
        return (
          <ListRow
            key={task.id}
            divider={i > 0}
            left={
              <Tap onPress={toggle} accessibilityLabel={task.title}>
                <View style={{ width: 30, height: 30, borderRadius: 15, borderWidth: 2, borderColor: done ? colors.success : colors.lineStrong, backgroundColor: done ? colors.success : 'transparent', alignItems: 'center', justifyContent: 'center' }}>
                  {done ? <Icon name="check" size={16} color="#FFFFFF" strokeWidth={3} /> : task.kind === 'stockCheck' ? <Icon name="clipboard" size={14} color={colors.muted} /> : null}
                </View>
              </Tap>
            }
            title={task.title}
            subtitle={[showWho ? staff.find((s) => s.id === task.staffId)?.name : null, done ? t('doneBy', { name: done.doneBy }) : t('notDoneYet')].filter(Boolean).join(' · ')}
            onPress={editable ? () => router.push(`/staff/task?id=${task.id}`) : toggle}
          />
        );
      })}
    </View>
  );
}
