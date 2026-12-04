import { useRouter } from 'expo-router';

import { Sheet } from '@/components/Sheet';
import { EmptyState, PrimaryButton, SecondaryButton } from '@/components/ui';
import { useStore } from '@/data/store';
import { useI18n } from '@/i18n';

export default function ResetScreen() {
  const { t } = useI18n();
  const router = useRouter();
  const reset = useStore((s) => s.resetSampleData);
  return (
    <Sheet
      title={t('resetSample')}
      footer={
        <>
          <PrimaryButton
            label={t('resetConfirm')}
            onPress={() => {
              reset();
              router.back();
            }}
          />
          <SecondaryButton label={t('cancel')} onPress={() => router.back()} />
        </>
      }
    >
      <EmptyState icon="refresh" title={t('resetSample')} body={t('resetSampleBody')} />
    </Sheet>
  );
}
