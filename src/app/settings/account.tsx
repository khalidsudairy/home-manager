// Account and sync: sample-data vs connected account, sync status, invite another Admin, household name.
import { useRouter } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';

import { Card, KeyValue } from '@/components/more-ui';
import { Sheet } from '@/components/Sheet';
import { AppText, IconTile, ListRow, Note, PrimaryButton, SecondaryButton, TextField } from '@/components/ui';
import { useHouseholdName } from '@/data/hooks';
import { useStore } from '@/data/store';
import { useI18n } from '@/i18n';
import { createInvite, signOutEverywhere } from '@/sync/auth';
import { isServerConfigured } from '@/sync/config';
import { syncNow } from '@/sync/sync';

export default function AccountScreen() {
  const { t, plural, date } = useI18n();
  const router = useRouter();
  const session = useStore((s) => s.session);
  const sync = useStore((s) => s.sync);
  const pending = useStore((s) => Object.values(s.dirty).reduce((n, ops) => n + Object.keys(ops ?? {}).length, 0));
  const setHouseholdName = useStore((s) => s.setHouseholdName);
  const householdName = useHouseholdName();
  const [name, setName] = useState(householdName);
  const [code, setCode] = useState<string>();
  const [error, setError] = useState<string>();
  const configured = isServerConfigured();

  if (session.mode === 'local') {
    return (
      <Sheet title={t('account')}>
        <Card soft>
          <IconTile icon="cloudOff" />
          <AppText variant="bodyStrong">{t('localModeTitle')}</AppText>
          <AppText variant="sub" color="muted">
            {t('localModeBody')}
          </AppText>
        </Card>
        {configured ? (
          <PrimaryButton
            label={t('connectAccount')}
            icon="cloud"
            onPress={async () => {
              await signOutEverywhere();
              router.replace('/sign-in');
            }}
          />
        ) : (
          <Note tone="warning">{t('serverNotConfigured')}</Note>
        )}
        <TextField nativeID="hh-name" label={t('householdNameLabel')} value={name} onChangeText={setName} />
        <SecondaryButton label={t('save')} onPress={() => setHouseholdName(name)} />
      </Sheet>
    );
  }

  const time = sync.lastSyncedAt ? `${date(sync.lastSyncedAt.slice(0, 10))} ${new Date(sync.lastSyncedAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}` : '—';
  return (
    <Sheet title={t('account')}>
      <Card soft>
        <IconTile icon="cloud" tone="success" />
        <AppText variant="bodyStrong">{t('cloudModeTitle')}</AppText>
        <KeyValue label={t('email')} value={session.email ?? ''} />
        <KeyValue label={t('household')} value={householdName} />
      </Card>
      <View>
        <ListRow
          left={<IconTile icon="refresh" tone={sync.status === 'error' ? 'danger' : 'neutral'} />}
          title={sync.status === 'syncing' ? t('syncing') : t('lastSynced', { time })}
          subtitle={sync.status === 'error' ? t('syncError', { message: sync.message ?? '' }) : pending > 0 ? plural('pendingChanges', pending) : undefined}
        />
        <SecondaryButton label={t('syncNow')} icon="refresh" onPress={() => syncNow()} />
      </View>
      {session.role === 'admin' ? (
        <>
          <AppText variant="h3">{t('inviteAdmin')}</AppText>
          <AppText variant="sub" color="muted">
            {t('inviteBody')}
          </AppText>
          {code ? <Note>{t('inviteCode', { code })}</Note> : null}
          {error ? <Note tone="warning">{error}</Note> : null}
          <PrimaryButton
            label={t('inviteAdmin')}
            icon="mail"
            onPress={async () => {
              const res = await createInvite();
              if (res.ok) setCode(res.code);
              else setError(res.error);
            }}
          />
        </>
      ) : null}
    </Sheet>
  );
}
