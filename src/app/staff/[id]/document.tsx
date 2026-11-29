import { Redirect, useLocalSearchParams, useRouter } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';

import { DateField } from '@/components/DateField';
import { FilePicker } from '@/components/FilePicker';
import { Sheet } from '@/components/Sheet';
import { DOCUMENT_ICON } from '@/components/status';
import { ChoiceChips, FieldLabel, Note, PrimaryButton, TextField } from '@/components/ui';
import { useStaffMember } from '@/data/hooks';
import { useStore } from '@/data/store';
import { STAFF_DOCUMENT_TYPES, type DocumentType } from '@/data/types';
import { useI18n } from '@/i18n';
import { isValidISODate } from '@/lib/dates';

export default function DocumentSheet() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const staff = useStaffMember(id);
  const { t } = useI18n();
  const router = useRouter();
  const addDocument = useStore((s) => s.addDocument);
  const [type, setType] = useState<DocumentType>('passport');
  const [name, setName] = useState('');
  const [expiry, setExpiry] = useState('');
  const [fileName, setFileName] = useState<string>();
  const [error, setError] = useState<string>();

  if (!staff) return <Redirect href="/staff" />;

  const save = () => {
    const finalName = name.trim() || t(`doc_${type}`);
    if (expiry && !isValidISODate(expiry)) return setError(t('invalidDate'));
    addDocument({ ownerType: 'staff', ownerId: staff.id, name: finalName, type, expiry: expiry || undefined, fileName });
    router.back();
  };

  return (
    <Sheet title={t('addDocument')} footer={<PrimaryButton label={t('saveDocument')} onPress={save} />}>
      <View>
        <FieldLabel label={t('documentType')} />
        <ChoiceChips options={STAFF_DOCUMENT_TYPES.map((d) => ({ value: d, label: t(`doc_${d}`), icon: DOCUMENT_ICON[d] }))} value={type} onChange={setType} />
      </View>
      <TextField nativeID="doc-name" label={t('documentName')} hint={t('optional')} value={name} onChangeText={setName} placeholder={t(`doc_${type}`)} />
      <DateField nativeID="doc-expiry" label={t('expiry')} hint={t('optional')} value={expiry} onChange={setExpiry} error={error} />
      <View>
        <FieldLabel label={t('file')} />
        <FilePicker label={fileName ? t('fileChosen', { name: fileName }) : t('chooseFile')} onPick={setFileName} />
      </View>
      <Note>{t('fileNote')}</Note>
    </Sheet>
  );
}
