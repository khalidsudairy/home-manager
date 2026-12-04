import { Redirect, useLocalSearchParams, useRouter } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';

import { AttachFile } from '@/components/AttachFile';
import { DateField } from '@/components/DateField';
import { Sheet } from '@/components/Sheet';
import { DOCUMENT_ICON } from '@/components/status';
import { ChoiceChips, FieldLabel, Note, PrimaryButton, TextField } from '@/components/ui';
import { useStaffMember } from '@/data/hooks';
import { newId, useStore } from '@/data/store';
import { STAFF_DOCUMENT_TYPES, type DocumentType } from '@/data/types';
import { useI18n } from '@/i18n';
import { isValidISODate, todayISO } from '@/lib/dates';
import type { PickedFile } from '@/lib/pickFiles';
import { saveFile } from '@/sync/files';

export default function DocumentSheet() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const staff = useStaffMember(id);
  const { t } = useI18n();
  const router = useRouter();
  const put = useStore((s) => s.put);
  const [type, setType] = useState<DocumentType>('passport');
  const [name, setName] = useState('');
  const [expiry, setExpiry] = useState('');
  const [file, setFile] = useState<PickedFile>();
  const [error, setError] = useState<string>();
  const [busy, setBusy] = useState(false);

  if (!staff) return <Redirect href="/staff" />;

  const save = async () => {
    if (expiry && !isValidISODate(expiry)) return setError(t('invalidDate'));
    const docId = newId('doc');
    setBusy(true);
    let stored = {};
    if (file) {
      const res = await saveFile(file, `staff/${staff.id}`, `${docId}-${file.name}`);
      if (!res.ok) {
        setBusy(false);
        return setError(res.error === 'tooLarge' ? t('fileTooLarge') : t('uploadFailed', { message: res.message ?? '' }));
      }
      stored = { ...res.file, fileName: file.name };
    }
    const finalName = name.trim() || t(`doc_${type}`);
    put('documents', { id: docId, ownerType: 'staff', ownerId: staff.id, name: finalName, type, addedOn: todayISO(), expiry: expiry || undefined, ...stored }, finalName);
    setBusy(false);
    router.back();
  };

  return (
    <Sheet title={t('addDocument')} footer={<PrimaryButton label={t('saveDocument')} onPress={save} disabled={busy} />}>
      <View>
        <FieldLabel label={t('documentType')} />
        <ChoiceChips options={STAFF_DOCUMENT_TYPES.map((d) => ({ value: d, label: t(`doc_${d}`), icon: DOCUMENT_ICON[d] }))} value={type} onChange={setType} />
      </View>
      <TextField nativeID="doc-name" label={t('documentName')} hint={t('optional')} value={name} onChangeText={setName} placeholder={t(`doc_${type}`)} />
      <DateField nativeID="doc-expiry" label={t('expiry')} hint={t('optional')} value={expiry} onChange={setExpiry} />
      <AttachFile value={file} onChange={setFile} />
      {error ? <Note tone="warning">{error}</Note> : null}
      <Note>{t('fileNote')}</Note>
    </Sheet>
  );
}
