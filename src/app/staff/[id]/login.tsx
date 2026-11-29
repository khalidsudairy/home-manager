// Create, reset or remove a staff member's login (username + 6-digit PIN). Needs the connected account.
import { Redirect, useLocalSearchParams } from 'expo-router';
import { useState } from 'react';

import { KeyValue } from '@/components/more-ui';
import { Sheet } from '@/components/Sheet';
import { AppText, Note, PrimaryButton, SecondaryButton, TextField } from '@/components/ui';
import { useStore } from '@/data/store';
import { useI18n } from '@/i18n';
import { staffLogin } from '@/sync/auth';
import { isServerConfigured } from '@/sync/config';

const suggestUsername = (name: string) =>
  `${name.trim().toLowerCase().split(/\s+/)[0]?.replace(/[^a-z0-9]/g, '') || 'staff'}.${Math.floor(10 + Math.random() * 89)}`;
const randomPin = () => String(Math.floor(100000 + Math.random() * 900000));

export default function StaffLoginScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const { t } = useI18n();
  const staff = useStore((s) => s.staff.find((x) => x.id === id));
  const mode = useStore((s) => s.session.mode);
  const put = useStore((s) => s.put);
  const [username, setUsername] = useState(staff?.username ?? (staff ? suggestUsername(staff.name) : ''));
  const [pin, setPin] = useState(randomPin());
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState<string>();
  const [error, setError] = useState<string>();
  if (!staff) return <Redirect href="/staff" />;
  const connected = mode === 'cloud' && isServerConfigured();

  const run = async (action: 'create' | 'reset_pin' | 'remove') => {
    if (action !== 'remove' && !/^\d{6}$/.test(pin)) return setError(t('pinInvalid'));
    if (action === 'create' && !/^[a-z0-9][a-z0-9.]{2,29}$/.test(username)) return setError(t('usernameInvalid'));
    setBusy(true);
    setError(undefined);
    const res = await staffLogin({ action, staffId: staff.id, username, pin, propertyIds: staff.propertyIds, displayName: staff.name });
    setBusy(false);
    if (!res.ok) return setError(res.error);
    if (action === 'create') {
      put('staff', { ...staff, username, userId: res.data?.userId }, staff.name);
      setMessage(t('loginCreated', { name: staff.name }));
    } else if (action === 'remove') {
      put('staff', { ...staff, username: undefined, userId: undefined }, staff.name);
      setMessage(t('done'));
    } else {
      setMessage(t('loginCreated', { name: staff.name }));
    }
  };

  return (
    <Sheet
      title={`${t('staffLogin')} · ${staff.name}`}
      footer={connected && !staff.username ? <PrimaryButton label={t('createLogin')} icon="key" onPress={() => run('create')} disabled={busy} /> : undefined}
    >
      {!connected ? <Note tone="warning">{t('loginNeedsServer')}</Note> : null}
      {staff.username ? <AppText variant="bodyStrong">{t('hasLogin', { username: staff.username })}</AppText> : null}
      <TextField nativeID="login-user" label={t('username')} value={username} onChangeText={(v) => setUsername(v.toLowerCase())} autoCapitalize="none" editable={!staff.username} />
      <TextField nativeID="login-pin" label={t('pinLabel')} value={pin} onChangeText={setPin} keyboardType="numeric" error={error} />
      {message ? (
        <Note>
          {message}
        </Note>
      ) : null}
      {message && pin ? (
        <>
          <KeyValue label={t('username')} value={username} strong />
          <KeyValue label={t('pinLabel')} value={pin} strong />
        </>
      ) : null}
      {connected && staff.username ? (
        <>
          <SecondaryButton label={t('resetPin')} icon="refresh" onPress={() => run('reset_pin')} />
          <SecondaryButton label={t('removeLogin')} tone="danger" icon="trash" onPress={() => run('remove')} />
        </>
      ) : null}
    </Sheet>
  );
}
