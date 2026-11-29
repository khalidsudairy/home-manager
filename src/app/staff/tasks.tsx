import { StaffAvatar } from '@/components/StoredImage';
import { useRouter } from 'expo-router';
import { View } from 'react-native';

import { Sheet } from '@/components/Sheet';
import { TaskList } from '@/components/TaskList';
import { Avatar, ListRow, PrimaryButton } from '@/components/ui';
import { useStore } from '@/data/store';
import { useI18n } from '@/i18n';
import { todayISO } from '@/lib/dates';
import { isDone, tasksForDay } from '@/lib/staffExtras';

export default function StaffTasksScreen() {
  const { t } = useI18n();
  const router = useRouter();
  const staff = useStore((s) => s.staff).filter((s) => s.status === 'active');
  const tasks = useStore((s) => s.tasks);
  const completions = useStore((s) => s.taskCompletions);
  const today = todayISO();
  return (
    <Sheet title={t('staffTasks')} footer={<PrimaryButton label={t('addTask')} icon="plus" onPress={() => router.push('/staff/task')} />}>
      {staff.map((s) => {
        const todays = tasksForDay(tasks, today, s.id);
        const done = todays.filter((x) => isDone(completions, x.id, today)).length;
        const all = tasks.filter((x) => x.staffId === s.id && x.active);
        if (all.length === 0) return null;
        return (
          <View key={s.id}>
            <ListRow left={<StaffAvatar staff={s} size={40} />} title={s.name} subtitle={todays.length ? t('tasksDone', { done, total: todays.length }) : t('noTasksToday')} />
            <TaskList tasks={todays} />
            {all.filter((x) => !todays.includes(x)).map((x) => (
              <ListRow key={x.id} divider title={x.title} subtitle={t(`repeat_${x.repeat}`)} chevron onPress={() => router.push(`/staff/task?id=${x.id}`)} />
            ))}
            <View style={{ height: 20 }} />
          </View>
        );
      })}
    </Sheet>
  );
}
